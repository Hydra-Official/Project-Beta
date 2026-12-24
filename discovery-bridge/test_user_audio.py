"""Check that authorized uploads can play before their final byte arrives."""

import asyncio
from pathlib import Path
from tempfile import TemporaryDirectory
from types import SimpleNamespace
import unittest

from fastapi import HTTPException
from fastapi.responses import FileResponse, StreamingResponse
from starlette.requests import ClientDisconnect
from unittest.mock import patch
from subprocess import Popen, DEVNULL
import os
import requests
import socket
from time import sleep

from user_audio import UserAudio


class UserAudioTest(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        self.folder = TemporaryDirectory()
        self.addCleanup(self.folder.cleanup)
        self.audio = UserAudio(self.folder.name, "a" * 40)

    async def test_first_chunk_arrives_while_upload_is_open(self):
        created = self.audio.create("My recording.wav", 8)
        first = asyncio.Event()
        second = asyncio.Event()

        async def body():
            yield b"RIFF"
            first.set()
            await second.wait()
            yield b"DATA"

        request = SimpleNamespace(method="GET", stream=body, headers={"range": "bytes=0-"})
        upload = asyncio.create_task(self.audio.upload(created["id"], request))
        await first.wait()
        response = self.audio.stream(created["id"], request)
        self.assertIsInstance(response, StreamingResponse)
        self.assertEqual(response.status_code, 206)
        self.assertEqual(response.headers["content-range"], "bytes 0-7/8")
        iterator = response.body_iterator
        initial = await asyncio.wait_for(anext(iterator), 1)
        self.assertEqual(initial, b"RIFF")
        self.assertFalse(upload.done())
        second.set()
        last = await asyncio.wait_for(anext(iterator), 1)
        self.assertEqual(last, b"DATA")
        result = await upload
        self.assertEqual(result["size"], 8)
        self.assertIsInstance(self.audio.stream(created["id"], request), FileResponse)

    async def test_upload_finishes_between_range_request_and_first_read(self):
        identifier = self.audio.create("recording.wav", 8)["id"]

        async def body():
            yield b"RIFFDATA"

        request = SimpleNamespace(method="GET", headers={"range": "bytes=2-5"})
        response = self.audio.stream(identifier, request)
        await self.audio.upload(identifier, SimpleNamespace(stream=body))
        self.assertEqual(response.status_code, 206)
        self.assertEqual(b"".join([chunk async for chunk in response.body_iterator]), b"FFDA")

    async def test_pending_head_returns_headers_without_waiting_for_upload(self):
        identifier = self.audio.create("recording.wav", 8)["id"]
        request = SimpleNamespace(method="HEAD", headers={"range": "bytes=4-"})
        response = self.audio.stream(identifier, request)
        self.assertEqual(response.status_code, 206)
        self.assertEqual(response.headers["content-range"], "bytes 4-7/8")
        self.assertEqual(response.headers["content-length"], "4")
        self.assertEqual(response.body, b"")

    async def test_pending_upload_can_seek_to_a_later_chunk(self):
        created = self.audio.create("recording.wav", 8)
        ready = asyncio.Event()

        async def body():
            yield b"RIFF"
            await ready.wait()
            yield b"DATA"

        upload = asyncio.create_task(self.audio.upload(created["id"], SimpleNamespace(stream=body)))
        await asyncio.sleep(0)
        response = self.audio.stream(created["id"], SimpleNamespace(method="GET", headers={"range": "bytes=4-7"}))
        self.assertEqual(response.headers["content-length"], "4")
        task = asyncio.create_task(anext(response.body_iterator))
        await asyncio.sleep(.02)
        self.assertFalse(task.done())
        ready.set()
        self.assertEqual(await asyncio.wait_for(task, 1), b"DATA")
        await upload

    async def test_bad_size_and_path_are_rejected(self):
        for filename, size in (("song.exe", 10), ("song.wav", 0), ("song.wav", 64 * 1024 * 1024 + 1)):
            with self.assertRaises(HTTPException):
                self.audio.create(filename, size)
        with self.assertRaises(HTTPException):
            self.audio.stream("../escape", SimpleNamespace(headers={}))

    async def test_client_disconnect_cancels_upload_without_a_server_error(self):
        identifier = self.audio.create("interrupted.wav", 8)["id"]

        async def interrupted():
            yield b"RIFF"
            raise ClientDisconnect()

        with self.assertRaises(HTTPException) as failure:
            await self.audio.upload(identifier, SimpleNamespace(stream=interrupted))
        self.assertEqual(failure.exception.status_code, 400)
        self.assertEqual(list(Path(self.folder.name).iterdir()), [])
        with self.assertRaises(HTTPException) as missing:
            self.audio.stream(identifier, SimpleNamespace(method="GET", headers={}))
        self.assertEqual(missing.exception.status_code, 404)

    async def test_failed_upload_cannot_leave_a_playable_file(self):
        created = self.audio.create("broken.wav", 8)

        async def short_body():
            yield b"RIFF"

        with self.assertRaises(HTTPException):
            await self.audio.upload(created["id"], SimpleNamespace(stream=short_body))
        self.assertEqual(list(Path(self.folder.name).iterdir()), [])


class LibraryRouteTest(unittest.TestCase):
    def test_private_upload_and_range_seek(self):
        with TemporaryDirectory() as folder, socket.socket() as port_holder:
            port_holder.bind(("127.0.0.1", 0))
            port = port_holder.getsockname()[1]
            port_holder.close()
            process = Popen([os.sys.executable, "-m", "uvicorn", "main:app", "--host", "127.0.0.1",
                             "--port", str(port)], cwd=Path(__file__).parent, stdout=DEVNULL, stderr=DEVNULL,
                            env={**os.environ, "PULSE_LIBRARY_DIR": folder, "PULSE_LIBRARY_TOKEN": "b" * 40})
            self.addCleanup(lambda: (process.terminate(), process.wait(timeout=5)) if process.poll() is None else None)
            base = f"http://127.0.0.1:{port}"
            for _ in range(50):
                try:
                    requests.get(base + "/", timeout=.2)
                    break
                except requests.ConnectionError:
                    sleep(.1)
            else:
                self.fail("Private library server did not start")
            client = requests.Session()
            self.assertEqual(client.get(base + "/v1/library/tracks").status_code, 401)
            self.assertEqual(client.post(base + "/v1/library/session", json={"token": "wrong"}).status_code, 401)
            session = client.post(base + "/v1/library/session", json={"token": "b" * 40})
            self.assertEqual(session.status_code, 200)
            self.assertTrue(session.cookies.get("beta_library"))
            self.assertTrue(UserAudio(folder, "b" * 40).valid_session(session.cookies["beta_library"]))

            headers = {"Authorization": "Bearer " + "b" * 40}
            created = client.post(base + "/v1/library/uploads", json={"name": "My recording.wav", "size": 8}, headers=headers)
            self.assertEqual(created.status_code, 200)
            identifier = created.json()["id"]
            uploaded = client.put(f"{base}/v1/library/uploads/{identifier}", data=b"RIFFDATA", headers=headers)
            self.assertEqual(uploaded.status_code, 200)
            playback = client.get(f"{base}/v1/library/tracks/{identifier}/stream", headers={**headers,"Range":"bytes=4-7"})
            self.assertEqual(playback.status_code, 206)
            self.assertEqual(playback.content, b"DATA")
            self.assertEqual(client.get(base + "/v1/library/tracks", headers=headers).json()["tracks"][0]["name"],
                             "My recording.wav")
