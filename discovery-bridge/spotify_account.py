"""One-time Spotify PKCE login for a personal, loopback-only Pulse bridge."""

import argparse
from pathlib import Path
import re
import secrets
from threading import Lock

from spotipy import SpotifyPKCE
from spotipy.exceptions import SpotifyOauthError

CONFIG = Path.home() / ".config" / "pulse-bridge"
CLIENT = CONFIG / "spotify-client-id"
REDIRECT = "http://127.0.0.1:8768/callback"
LOCK = Lock()


def manager(client_id):
    return SpotifyPKCE(
        client_id=client_id,
        redirect_uri=REDIRECT,
        scope="playlist-read-private playlist-read-collaborative",
        state=secrets.token_urlsafe(32),
        cache_path=str(CONFIG / f"spotify-{client_id}.json"),
        requests_timeout=6,
    )


def access_token():
    if not CLIENT.is_file():
        return None
    with LOCK:
        auth = manager(CLIENT.read_text().strip())
        info = auth.validate_token(auth.cache_handler.get_cached_token())
        if not info:
            raise SpotifyOauthError("Reconnect Spotify on the bridge")
        return info["access_token"]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("client_id", help="Public client ID from the Spotify developer dashboard")
    args = parser.parse_args()
    if not re.fullmatch(r"[a-fA-F0-9]{32}", args.client_id):
        parser.error("Expected a 32-character Spotify client ID")
    CONFIG.mkdir(mode=0o700, parents=True, exist_ok=True)
    manager(args.client_id).get_access_token(check_cache=False)
    CLIENT.write_text(args.client_id)
    print("Spotify connected. Paste your playlist link into Pulse.")
