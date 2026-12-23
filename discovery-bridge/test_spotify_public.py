import unittest
from unittest.mock import MagicMock, patch

import spotify_public


class PublicPlaylistTest(unittest.TestCase):
    first = {"title": "One", "artist": "Singer", "duration_ms": 123456}
    preview = {"visible_items": 1, "total_items": 3, "tracks": [first]}

    def test_complete_preview_never_starts_browser(self):
        complete = {**self.preview, "total_items": 1}
        with patch("spotify_public.public_playlist", return_value=complete), patch("spotify_public.sync_playwright") as start:
            self.assertEqual(spotify_public.complete_public_playlist("example"), complete)
            start.assert_not_called()

    def test_scrolling_preserves_order_duplicates_and_precise_duration(self):
        page = MagicMock()
        page.evaluate.side_effect = [
            None,
            {"count": 3, "rows": [{**self.first, "duration_ms": 123000}]},
            {"count": 3, "rows": [{**self.first, "title": "Two"}, self.first]},
        ]
        result = spotify_public._collect(page, self.preview, float("inf"))
        self.assertEqual(result["visible_items"], 3)
        self.assertEqual(result["tracks"], [self.first, {**self.first, "title": "Two"}, self.first])
        self.assertEqual([call.args[1] for call in page.evaluate.call_args_list], [1, 1, 2])

    def test_changed_playlist_is_not_combined(self):
        page = MagicMock()
        for count, title in [(2, "One"), (3, "Other")]:
            page.evaluate.return_value = {"count": count, "rows": [{"title": title}]}
            with self.assertRaises(ValueError):
                spotify_public._collect(page, self.preview, float("inf"))

    def test_failed_browser_leaves_preview_available_to_android(self):
        with patch("spotify_public.public_playlist", return_value=self.preview), patch("spotify_public.sync_playwright") as start:
            browser = start.return_value.__enter__.return_value.chromium.launch.return_value
            browser.new_page.return_value.goto.side_effect = TimeoutError
            with self.assertLogs("spotify_public", level="WARNING"):
                self.assertEqual(spotify_public.complete_public_playlist("example"), self.preview)
            browser.close.assert_called_once()
