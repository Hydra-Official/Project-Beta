import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch

from audio import AudioCache, AudioCacheBusy
from catalog import CatalogCache


class AudioCacheTest(unittest.TestCase):
    def setUp(self):
        self.root = tempfile.TemporaryDirectory()
        self.addCleanup(self.root.cleanup)
        self.cache = AudioCache(self.root.name, max_bytes=12)

    @staticmethod
    def download(_video_id, staging):
        path = Path(staging) / "audio.webm"
        path.write_bytes(b"codec!")
        return path

    def test_reads_existing_audio_after_restart(self):
        with patch.object(self.cache, "_download", side_effect=self.download) as download:
            lease = self.cache.acquire("abc123DEF45")
            lease.close()
            download.assert_called_once()

        restarted = AudioCache(self.root.name, max_bytes=12)
        with patch.object(restarted, "_download") as download:
            lease = restarted.acquire("abc123DEF45")
            self.assertEqual(lease.path.read_bytes(), b"codec!")
            lease.close()
            download.assert_not_called()

    def test_server_timing_only_measures_preparation(self):
        from main import stream

        request = SimpleNamespace(app=SimpleNamespace(state=SimpleNamespace(audio=self.cache)))
        with patch.object(self.cache, "_download", side_effect=self.download), \
                patch("main.perf_counter", side_effect=[10, 11.25]):
            response = stream("abc123DEF45", request)
        self.assertEqual(response.headers["server-timing"], "audio-prepare;dur=1250.0")
        response._lease.close()

    def test_evicts_oldest_file_but_keeps_active_stream(self):
        with patch.object(self.cache, "_download", side_effect=self.download):
            active = self.cache.acquire("abc123DEF45")
            older = self.cache.acquire("abc123DEF46")
            older.close()
            newest = self.cache.acquire("abc123DEF47")
            self.assertTrue(active.path.is_file())
            self.assertFalse(older.path.exists())
            self.assertTrue(newest.path.is_file())
            with self.assertRaises(AudioCacheBusy):
                self.cache.acquire("abc123DEF48")
            active.close()
            newest.close()

    def test_authenticated_download_uses_and_cleans_up_a_private_copy(self):
        root = Path(self.root.name)
        original = root / "cookies.txt"
        header = "# Netscape HTTP Cookie File\n"
        original.write_text(header)
        cookie_paths = []

        def run(command, **_options):
            cookie = Path(command[command.index("--cookies") + 1])
            cookie_paths.append(cookie)
            self.assertEqual(cookie.read_text(), header)
            self.assertEqual(cookie.stat().st_mode & 0o777, 0o600)
            self.assertEqual(command[command.index("--match-filters") + 1], "availability = public")
            cookie.write_text("updated cookie jar")
            self.download("abc123DEF45", root)

        with patch.dict("os.environ", {"PULSE_AUDIO_COOKIE_FILE": str(original)}):
            with patch("audio.subprocess.run", side_effect=run):
                result = AudioCache._download("abc123DEF45", root)
        self.assertEqual(result, root / "audio.webm")
        self.assertEqual(original.read_text(), header)
        self.assertFalse(cookie_paths[0].exists())


class CatalogCacheTest(unittest.TestCase):
    def test_uses_fresh_metadata_and_falls_back_to_recent_stale_result(self):
        cache = CatalogCache()
        with patch("catalog.monotonic", return_value=1):
            self.assertEqual(cache.get("search", 60, lambda: ["song"]), (["song"], False))
            self.assertEqual(cache.get("search", 60, lambda: []), (["song"], False))
        with patch("catalog.monotonic", return_value=120):
            def offline():
                raise OSError("offline")

            self.assertEqual(cache.get("search", 60, offline), (["song"], True))


if __name__ == "__main__":
    unittest.main()
