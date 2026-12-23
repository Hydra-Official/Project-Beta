"""Prepare seekable audio with yt-dlp and reuse it across requests and restarts."""

from concurrent.futures import Future
from contextlib import nullcontext
from dataclasses import dataclass
import os
from pathlib import Path
from shutil import copyfile
import subprocess
import sys
from tempfile import TemporaryDirectory
from threading import BoundedSemaphore, Lock
from time import time_ns
from typing import Callable

from fastapi.responses import FileResponse

from catalog import VIDEO_ID

DOWNLOAD_TIMEOUT_SECONDS = 30
CACHE_TTL_NS = 7 * 24 * 60 * 60 * 1_000_000_000
MAX_CACHE_BYTES = 512 * 1024 * 1024
MAX_TRACK_BYTES = 64 * 1024 * 1024
AUDIO_TYPES = {".webm": "audio/webm", ".m4a": "audio/mp4"}


class AudioUnavailable(Exception):
    """The extractor did not produce a supported audio file."""


class AudioCacheBusy(Exception):
    """The bridge cannot prepare another track at the moment."""


@dataclass
class CacheEntry:
    path: Path
    size: int
    last_used: int
    users: int = 0


@dataclass
class AudioLease:
    path: Path
    close: Callable[[], None]


class LeasedFileResponse(FileResponse):
    def __init__(self, lease: AudioLease):
        super().__init__(
            lease.path, media_type=AUDIO_TYPES[lease.path.suffix],
            headers={"cache-control": "private, max-age=3600"},
        )
        self._lease = lease

    async def __call__(self, scope, receive, send):
        try:
            await super().__call__(scope, receive, send)
        finally:
            self._lease.close()


class AudioCache:
    def __init__(self, root=None, max_bytes=MAX_CACHE_BYTES, ttl_ns=CACHE_TTL_NS):
        default = Path(os.environ.get("XDG_CACHE_HOME", str(Path.home() / ".cache"))) / "pulse-bridge" / "audio-v1"
        self._root = Path(root or os.environ.get("PULSE_AUDIO_CACHE_DIR") or default)
        self._root.mkdir(parents=True, exist_ok=True)
        self._max_bytes = max_bytes
        self._ttl_ns = ttl_ns
        self._entries = {}
        self._pending: dict[str, Future[CacheEntry]] = {}
        self._lock = Lock()
        self._downloads = BoundedSemaphore(2)
        for path in self._root.iterdir():
            if path.suffix in AUDIO_TYPES and VIDEO_ID.fullmatch(path.stem) and path.is_file():
                stat = path.stat()
                if stat.st_size:
                    self._entries[path.stem] = CacheEntry(path, stat.st_size, stat.st_atime_ns)
        self._prune()

    def acquire(self, video_id: str) -> AudioLease:
        with self._lock:
            entry = self._entries.get(video_id)
            if entry is not None:
                if entry.path.is_file() and (entry.users or time_ns() - entry.last_used < self._ttl_ns):
                    return self._lease(entry)
                entry.path.unlink(missing_ok=True)
                self._entries.pop(video_id)
            future = self._pending.get(video_id)
            owner = future is None
            if owner:
                if not self._downloads.acquire(blocking=False):
                    raise AudioCacheBusy()
                future = self._pending[video_id] = Future()
        if not owner:
            entry = future.result(timeout=DOWNLOAD_TIMEOUT_SECONDS + 2)
            with self._lock:
                if self._entries.get(video_id) is entry:
                    return self._lease(entry)
            return self.acquire(video_id)

        try:
            with TemporaryDirectory(dir=self._root) as staging:
                candidate = self._download(video_id, Path(staging))
                size = candidate.stat().st_size
                with self._lock:
                    self._prune(reserve=size)
                    path = self._root / f"{video_id}{candidate.suffix}"
                    candidate.replace(path)
                    entry = self._entries[video_id] = CacheEntry(path, size, time_ns())
                    lease = self._lease(entry)
            future.set_result(entry)
            return lease
        except Exception as error:
            future.set_exception(error)
            raise
        finally:
            with self._lock:
                self._pending.pop(video_id)
            self._downloads.release()

    def _lease(self, entry):
        accessed = time_ns()
        os.utime(entry.path, ns=(accessed, entry.path.stat().st_mtime_ns))
        entry.last_used = accessed
        entry.users += 1

        def release():
            with self._lock:
                entry.users -= 1

        return AudioLease(entry.path, release)

    def _prune(self, reserve=0):
        used = sum(entry.size for entry in self._entries.values())
        cutoff = time_ns() - self._ttl_ns
        for key, entry in sorted(self._entries.items(), key=lambda item: item[1].last_used):
            if not entry.users and (entry.last_used <= cutoff or used + reserve > self._max_bytes):
                entry.path.unlink(missing_ok=True)
                self._entries.pop(key)
                used -= entry.size
        if used + reserve > self._max_bytes:
            raise AudioCacheBusy()

    @staticmethod
    def _download(video_id, staging):
        command = [
            sys.executable, "-m", "yt_dlp", "--ignore-config", "--js-runtimes", "node",
            "--no-playlist", "--socket-timeout", "8", "--retries", "0", "--no-progress",
            "--max-filesize", str(MAX_TRACK_BYTES),
            "--format", "bestaudio[protocol=https][ext=webm]/bestaudio[protocol=https][ext=m4a]",
            "--output", str(staging / "audio.%(ext)s"),
        ]
        cookie_source = os.environ.get("PULSE_AUDIO_COOKIE_FILE")
        cookie_workspace = TemporaryDirectory(prefix="pulse-cookies-") if cookie_source else nullcontext()
        with cookie_workspace as cookie_dir:
            if cookie_dir is not None:
                # The downloader writes its cookie jar on exit. Keep the mounted
                # original read-only and discard the per-request copy.
                cookie_file = Path(cookie_dir) / "cookies.txt"
                copyfile(cookie_source, cookie_file)
                cookie_file.chmod(0o600)
                command.extend(["--cookies", str(cookie_file), "--match-filters", "availability = public"])
            command.append(f"https://music.youtube.com/watch?v={video_id}")
            subprocess.run(
                command, check=True, timeout=DOWNLOAD_TIMEOUT_SECONDS,
                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
            )
        for extension in AUDIO_TYPES:
            candidate = staging / f"audio{extension}"
            if candidate.is_file() and 0 < candidate.stat().st_size <= MAX_TRACK_BYTES:
                return candidate
        raise AudioUnavailable()
