# Pulse catalog bridge

The bridge serves the Pulse web player and the Android catalog API on the same port. Both players use the bridge for music search, streams and Spotify playlist imports. Web playlists, likes and history live in browser storage. Android keeps its own library on the device. The libraries do not sync.

## Run with Docker

From the repository root, run the following with Docker Engine and Docker Compose installed.

```sh
docker compose up -d --build
```

Open [Pulse Web](http://127.0.0.1:8767/). The image includes Python, Node.js, FFmpeg, and Playwright's Chromium. Audio files are stored in the `audio-cache` Docker volume and survive container replacement. If port 8767 is in use, set `PULSE_HTTP_PORT` to a free host port when starting Compose.

### HTTPS on EC2

Allow inbound TCP port 8002 for Pulse and port 80 for Let's Encrypt's HTTP validation in the EC2 security group. Set `PULSE_DOMAIN` to the instance's public IP or to a domain that points to it. Leave out the scheme and port. You can save the setting in a local `.env` file at the repository root.

```dotenv
PULSE_DOMAIN=pulse.example.com
```

```sh
docker compose --profile https up -d
docker compose --profile https ps
docker compose --profile https logs --tail=50 caddy
```

Open `https://pulse.example.com:8002/`, substituting your configured address. Caddy requests and renews a [short-lived Let's Encrypt certificate](https://letsencrypt.org/2026/01/15/6day-and-ip-general-availability/) for the address. Keep port 80 open for renewals. The bridge's port remains bound to localhost on the host. Keep personal Spotify credentials off a shared deployment. If you already have a reverse proxy on EC2, start Compose without the `https` profile and forward requests to `127.0.0.1:8767`.

The [hosted Android preview](https://github.com/Hydra-Official/Project-Beta/releases/download/v1.0.1-preview.1/Pulse-Android.apk) uses the Pulse EC2 server. For a different deployment, build the APK with that deployment's HTTPS URL on a machine with the Android SDK.

```sh
./gradlew :app:assembleDebug -PPULSE_CATALOG_URL=https://pulse.example.com:8002/
```

### Optional audio authentication

If the audio upstream asks you to sign in, Pulse can pass a valid Netscape-format cookie file for your own session to yt-dlp. Use this on a personal deployment with access limited to trusted clients. The bridge uses the session only for tracks the extractor identifies as public. Session expiry or upstream restrictions can still cause playback to fail. [yt-dlp cookie documentation](https://github.com/yt-dlp/yt-dlp/wiki/FAQ#how-do-i-pass-cookies-to-yt-dlp)

Transfer the file to EC2 over SSH. Keep it out of the repository, the Docker build context, and chat. From the repository root on EC2, install it with read access for the container's service user and enable the Compose override.

```sh
sudo install -D -o 10001 -g root -m 0400 ~/youtube-cookies.txt /etc/pulse/youtube-cookies.txt
PULSE_DOMAIN=pulse.example.com docker compose -f compose.yaml -f compose.audio-auth.yaml --profile https up -d --build
```

Substitute your configured host for `PULSE_DOMAIN`. Recreate the Pulse container when replacing the cookie file so the mount picks up the new file. To disable audio authentication, start Compose using only the original `compose.yaml`.

## Run locally

Run from the repository root with Python 3.11 or later and a current Node.js release on your PATH.

```sh
python -m venv .venv
.venv/bin/python -m pip install -r discovery-bridge/requirements.txt
.venv/bin/python -m playwright install chromium
.venv/bin/python -m uvicorn main:app --app-dir discovery-bridge --host 127.0.0.1 --port 8767
```

Open [Pulse in your browser](http://127.0.0.1:8767/). The web player is served directly from `discovery-bridge/web` and needs no frontend build. On Linux systems missing browser libraries, use `python -m playwright install --with-deps chromium` in the virtual environment.

To use the local bridge from Android, connect the phone with USB debugging and install a debug build from source.

```sh
adb reverse tcp:8767 tcp:8767
./gradlew :app:installDebug  # Only when building from source
```

Debug builds use the local bridge by default. If the phone disconnects, run the reverse command again after reconnecting. For access away from the laptop, host the bridge over HTTPS and set `PULSE_CATALOG_URL` to its base URL when building.

## Spotify playlist import

Choose **Import playlist** on the website or **Your Library → + → Import from Spotify** on Android. Paste a public playlist link. The bridge reads metadata over HTTPS. If the preview is incomplete, Playwright opens the public playlist in headless Chromium and reads the numbered rows in order. Only one browser import runs at a time per bridge process. Allow a few minutes for large playlists. If the browser cannot finish, Android can retry using System WebView. The website reports an incomplete list and leaves saved playlists unchanged. Importing the same playlist again on the website updates its saved copy.

### Optional private playlists on Android

Connect the owner’s Spotify account on the personal bridge.

1. Register a Web API app in the [Spotify dashboard](https://developer.spotify.com/dashboard) with the exact redirect URI `http://127.0.0.1:8768/callback`.
2. From the repository root, run `.venv/bin/python discovery-bridge/spotify_account.py YOUR_CLIENT_ID` using the bridge environment. Approve read access in the browser.
3. Paste the link in Pulse. The bridge reads successive pages for playlists Spotify allows the account to access. Public links remain available when the account lacks access.

The account connection is for a personal loopback bridge. Keep it off shared reverse proxies. Credentials are stored under `~/.config/pulse-bridge/`. To disconnect, revoke the app in Spotify and remove the local `spotify-client-id` file. Pulse keeps repeated songs in order and labels unmatched songs as unavailable. Playback skips unavailable entries.

## Cache

- The bridge retains up to 512 MiB of audio across restarts. It expires tracks after seven days without access and evicts the least recently used files when it needs space. Set `PULSE_AUDIO_CACHE_DIR` to choose a different cache directory.
- Pulse retains up to 256 MiB of audio and 16 MiB of catalog metadata on Android. Fully cached tracks can replay without the bridge while the cache entry is available. Android may reclaim app cache space.
