import unittest
from unittest.mock import MagicMock, patch

import spotify_playlist


class SpotifyPlaylistTest(unittest.TestCase):
    identifier = "37i9dQZF1DXcBWIGoYBM5M"

    def test_recognizes_playlist_urls_and_rejects_other_links(self):
        for link in (
            f"spotify:playlist:{self.identifier}",
            f"https://open.spotify.com/playlist/{self.identifier}?si=test",
            f"https://open.spotify.com/intl-de/playlist/{self.identifier}",
            f"https://open.spotify.com/user/spotify/playlist/{self.identifier}",
        ):
            self.assertEqual(spotify_playlist.playlist_id(link), self.identifier)
        for link in (
            f"https://open.spotify.com/track/{self.identifier}",
            f"https://open.spotify.com.invalid/playlist/{self.identifier}",
            f"https://open.spotify.com:123/playlist/{self.identifier}",
        ):
            with self.assertRaises(spotify_playlist.InvalidPlaylistLink):
                spotify_playlist.playlist_id(link)

    def test_short_link_only_follows_spotify_redirects(self):
        with patch.object(spotify_playlist, "PlaylistSession") as session_class:
            session = session_class.return_value.__enter__.return_value
            response = MagicMock(is_redirect=True)
            session.get.return_value.__enter__.return_value = response
            response.headers = {"Location": f"https://open.spotify.com/playlist/{self.identifier}?si=abc"}
            self.assertEqual(spotify_playlist.playlist_id("https://spotify.link/abc"), self.identifier)

            response.headers = {"Location": "https://example.com/playlist"}
            session.get.reset_mock()
            with self.assertRaises(spotify_playlist.InvalidPlaylistLink):
                spotify_playlist.playlist_id("https://spotify.link/abc")
            session.get.assert_called_once_with("https://spotify.link/abc", stream=True)

    def test_reads_visible_tracks_and_reports_unexposed_items(self):
        uri = f"spotify:playlist:{self.identifier}"
        song = {"uri": f"spotify:track:{self.identifier}", "title": "A song", "subtitle": "An artist", "duration": 210_000}
        episode = {"uri": "spotify:episode:test", "title": "An episode", "subtitle": "A show"}
        state = {"props": {"pageProps": {"state": {"data": {"entity": {
            "type": "playlist", "uri": uri, "name": "My mixes", "trackList": [song] * 97 + [episode, None, {"uri": None}],
        }}}}}}
        with patch.object(spotify_playlist, "script_data", return_value=state), patch.object(
            spotify_playlist, "public_total", return_value=121,
        ):
            result = spotify_playlist.public_playlist(self.identifier)
        self.assertEqual(result["name"], "My mixes")
        self.assertEqual(result["visible_items"], 100)
        self.assertEqual(result["total_items"], 121)
        self.assertEqual(len(result["tracks"]), 97)
        self.assertEqual(result["tracks"][0], {"title": "A song", "artist": "An artist", "duration_ms": 210_000})

    def test_matches_remasters_and_rejects_wrong_recordings(self):
        studio = {"videoId": "abc123DEF45", "title": "Coeur d’Or", "artists": [{"name": "Beyoncé"}], "duration_seconds": 210}
        cover = {**studio, "videoId": "abc123DEF46", "artists": [{"name": "Tribute Band"}]}
        live = {**studio, "videoId": "abc123DEF47", "title": "Coeur d’Or (Live)"}
        long = {**studio, "videoId": "abc123DEF48", "duration_seconds": 260}
        candidate = spotify_playlist.best_match("Coeur d'Or - 2011 Remaster", "Beyonce", 211_000, [cover, live, long, studio])
        self.assertEqual(candidate["id"], studio["videoId"])
        self.assertIsNone(spotify_playlist.best_match("Coeur d'Or", "Beyonce", 211_000, [cover, live, long]))
        self.assertIsNone(spotify_playlist.best_match("Coeur d'Or", "Beyonce", 211_000, [{**studio, "isAvailable": False}]))
        self.assertIsNone(spotify_playlist.best_match("Coeur d'Or (feat. An Artist) (Live)", "Beyonce", 211_000, [studio]))
