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
        self.assertEqual(result["playlist_id"], self.identifier)
        self.assertEqual(result["visible_items"], 100)
        self.assertEqual(result["total_items"], 121)
        self.assertEqual(len(result["tracks"]), 97)
        self.assertEqual(result["tracks"][0], {"title": "A song", "artist": "An artist", "duration_ms": 210_000})

    def test_account_page_preserves_track_order_and_counts_unavailable_items(self):
        def song(name):
            return {"name": name, "type": "track", "artists": [{"name": "Artist"}], "duration_ms": 200000}

        with patch.object(spotify_playlist, "PlaylistSession") as factory:
            session = factory.return_value.__enter__.return_value
            metadata, page = MagicMock(), MagicMock()
            metadata.json.return_value = {"name": "Long mix", "snapshot_id": "v1"}
            page.json.return_value = {
                "offset": 100, "total": 205,
                "items": [{"item": song("First")}, {"item": None}, {"track": song("Second")}],
            }
            session.get.side_effect = [metadata, page]
            result = spotify_playlist.account_page(self.identifier, "test", 100)
            self.assertEqual(session.get.call_args.kwargs["params"], {"offset": 100, "limit": 50})
            self.assertEqual(result["next_offset"], 103)
            self.assertEqual(result["visible_items"], 3)
            self.assertEqual([track["title"] for track in result["tracks"]], ["First", "Second"])

    def test_ambiguous_matches_are_left_for_the_listener(self):
        a = {"videoId": "abc123DEF45", "title": "Song", "artists": [{"name": "Singer"}], "duration_seconds": 180}
        b = {**a, "videoId": "abc123DEF46"}
        client = MagicMock()
        client.search.return_value = [a, b]
        with patch("catalog.with_catalog", side_effect=lambda lookup: lookup(client)):
            self.assertEqual(spotify_playlist.match_track("Song", "Singer", 180000), {"track": None})
        client.search.assert_called_once()
        self.assertIsNone(spotify_playlist.video_match("Song", "Singer", 180000, [a, b]))
        self.assertEqual(spotify_playlist.best_match("Song", "Singer", 180000, [a, a])["id"], a["videoId"])

    def test_video_matching_requires_artist_title_and_duration(self):
        video = {"videoId": "abc123DEF45", "title": "Singer - Song (Lyrics)", "duration_seconds": 183}
        self.assertIsNotNone(spotify_playlist.video_match("Song", "Singer", 182000, [video]))
        self.assertIsNone(spotify_playlist.video_match("Song", "Someone else", 182000, [video]))
        self.assertIsNone(spotify_playlist.video_match("Song", "Singer", 205000, [video]))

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
