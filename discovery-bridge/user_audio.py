"""Progressive delivery of audio explicitly uploaded to a private Beta library."""

from dataclasses import dataclass
from hashlib import sha256
from hmac import new as hmac_new
from json import dumps, loads
from pathlib import Path
from threading import Condition, Lock
from time import time
import re
import secrets

from fastapi import HTTPException, Request
from fastapi.responses import FileResponse, Response, StreamingResponse
from starlette.requests import ClientDisconnect


MIME = {".mp3": "audio/mpeg", ".m4a": "audio/mp4", ".ogg": "audio/ogg",
        ".opus": "audio/ogg", ".webm": "audio/webm", ".wav": "audio/wav",
        ".flac": "audio/flac"}
MAX_SIZE = 64 * 1024 * 1024
CHUNK = 64 * 1024
ID = re.compile(r"[a-f0-9]{32}")


@dataclass
class Pending:
    path: Path
    size: int
    name: str
    received: int = 0
    done: bool = False
    failed: bool = False


class UserAudio:
    def __init__(self, root: str | Path, token: str):
        if len(token) < 32:
            raise ValueError("PULSE_LIBRARY_TOKEN must have at least 32 characters")
        self.root = Path(root)
        self.root.mkdir(parents=True, exist_ok=True)
        self.token = token
        self.pending: dict[str, Pending] = {}
        self.condition = Condition(Lock())

    def authorize(self, request: Request):
        bearer = request.headers.get("authorization", "").removeprefix("Bearer ")
        cookie = request.cookies.get("beta_library", "")
        if not (secrets.compare_digest(bearer, self.token) or self.valid_session(cookie)):
            raise HTTPException(401, "Library access required")

    def session(self, supplied: str):
        if not secrets.compare_digest(supplied, self.token):
            raise HTTPException(401, "Invalid library key")
        expires = int(time()) + 24 * 60 * 60
        signature = hmac_new(self.token.encode(), str(expires).encode(), "sha256").hexdigest()
        return f"{expires}.{signature}"

    def valid_session(self, cookie: str):
        expires, dot, signature = cookie.partition(".")
        if not dot or not expires.isdigit() or int(expires) <= time():
            return False
        expected = hmac_new(self.token.encode(), expires.encode(), "sha256").hexdigest()
        return secrets.compare_digest(signature, expected)

    def create(self, name: str, size: int):
        suffix = Path(name).suffix.lower()
        if suffix not in MIME or size <= 0 or size > MAX_SIZE:
            raise HTTPException(400, "Unsupported audio file or size")
        identifier = secrets.token_hex(16)
        entry = Pending(self.root / f"{identifier}{suffix}.part", size, Path(name).name)
        entry.path.touch(exist_ok=False)
        with self.condition:
            self.pending[identifier] = entry
        return {"id": identifier, "size": size}

    def _path(self, identifier: str):
        if not ID.fullmatch(identifier):
            raise HTTPException(404, "File unavailable")
        matches = [path for path in self.root.glob(f"{identifier}.*")
                   if path.suffix in MIME and path.is_file()]
        if len(matches) != 1:
            raise HTTPException(404, "File unavailable")
        return matches[0]

    async def upload(self, identifier: str, request: Request):
        with self.condition:
            entry = self.pending.get(identifier)
            if entry is None or entry.received or entry.done:
                raise HTTPException(404, "Upload unavailable")
            entry.received = -1  # Reserve this upload before awaiting a body chunk.
        received = 0
        metadata = self.root / f"{identifier}.json"
        try:
            digest = sha256()
            with entry.path.open("wb") as output:
                async for chunk in request.stream():
                    if received + len(chunk) > entry.size:
                        raise HTTPException(413, "Audio exceeds declared size")
                    output.write(chunk)
                    output.flush()
                    digest.update(chunk)
                    received += len(chunk)
                    with self.condition:
                        entry.received = received
                        self.condition.notify_all()
            if received != entry.size:
                raise HTTPException(400, "Incomplete audio upload")
            destination = entry.path.with_suffix("")
            metadata.write_text(dumps({"name": entry.name, "size": received}))
            with self.condition:
                entry.path.replace(destination)
                entry.done = True
                self.pending.pop(identifier)
                self.condition.notify_all()
            return {"id": identifier, "size": received, "sha256": digest.hexdigest()}
        except BaseException as error:
            with self.condition:
                entry.failed = True
                self.condition.notify_all()
                self.pending.pop(identifier, None)
            entry.path.unlink(missing_ok=True)
            metadata.unlink(missing_ok=True)
            if isinstance(error, ClientDisconnect):
                raise HTTPException(400, "Upload interrupted") from error
            raise

    def stream(self, identifier: str, request: Request):
        with self.condition:
            entry = self.pending.get(identifier)
        if entry is None:
            path = self._path(identifier)
            return FileResponse(path, media_type=MIME[path.suffix], headers={"Cache-Control": "private, no-store"})

        range_header = request.headers.get("range")
        first, last = 0, entry.size - 1
        if range_header:
            match = re.fullmatch(r"bytes=(\d*)-(\d*)", range_header)
            if not match or not any(match.groups()):
                raise HTTPException(416, "Unsupported byte range")
            start, end = match.groups()
            if start:
                first = int(start)
                last = min(int(end), last) if end else last
            else:
                first = max(0, entry.size - int(end))
            if first > last or first >= entry.size:
                raise HTTPException(416, "Byte range outside audio file")

        def chunks():
            offset = first
            # The response may start iterating after the upload has been renamed.
            with self.condition:
                if entry.failed:
                    return
                path = entry.path.with_suffix("") if entry.done else entry.path
                source = path.open("rb")
            with source:
                source.seek(first)
                while offset <= last:
                    with self.condition:
                        self.condition.wait_for(
                            lambda: entry.received > offset or entry.failed or entry.done,
                            timeout=120,
                        )
                        available, failed = entry.received, entry.failed
                    if failed or available <= offset:
                        break
                    data = source.read(min(CHUNK, available - offset, last + 1 - offset))
                    if not data:
                        break
                    offset += len(data)
                    yield data

        headers = {"Cache-Control": "private, no-store", "Accept-Ranges": "bytes",
                   "Content-Length": str(last + 1 - first)}
        if range_header:
            headers["Content-Range"] = f"bytes {first}-{last}/{entry.size}"
        media_type = MIME[entry.path.with_suffix("").suffix]
        status = 206 if range_header else 200
        if request.method == "HEAD":
            return Response(media_type=media_type, status_code=status, headers=headers)
        return StreamingResponse(chunks(), media_type=media_type, status_code=status, headers=headers)

    def tracks(self):
        found = []
        for metadata in self.root.glob("*.json"):
            if not ID.fullmatch(metadata.stem):
                continue
            try:
                path = self._path(metadata.stem)
                details = loads(metadata.read_text())
                found.append({"id": metadata.stem, "name": details["name"], "size": path.stat().st_size})
            except (HTTPException, OSError, ValueError, KeyError):
                continue
        return sorted(found, key=lambda item: item["name"].casefold())
