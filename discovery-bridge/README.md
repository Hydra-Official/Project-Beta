# Beta catalog bridge

The bridge serves the Beta web player and the Android catalog API on the same port. Both players use the bridge for music search, streams and Spotify playlist imports. Web playlists, likes and history live in browser storage. Android keeps its own library on the device. The libraries do not sync.

## Web player

- Use **Your Library** to create a playlist, import a public Spotify playlist or add audio files. Imports continue while you browse the site. Keep the tab open until the progress bar finishes.
- Open a playlist and choose **Add songs** to search without leaving it. Select the unmatched count to review and fix missing songs. The song menu also lets you move or remove entries.
- Open the three-dot menu on a song to save it, play it next, queue it or add it to a playlist. On a phone, swipe a search result left to save it or right to queue it.
- Select the current song to expand the player. The queue, repeat mode and volume survive reloads. Settings includes shortcuts and history controls.
- Choose **Lyrics** in the player to attach an LRC or plain text file to a song. Timed lines follow playback and can be selected to seek.
- Device files and lyrics use IndexedDB. File names in the form `Artist - Title` provide artist and title labels. Removing a file from Beta leaves the original file alone. Clearing site data removes the browser library.

## Run with Docker

### Private uploaded library

To enable progressive playback for audio you upload yourself, create a private directory on the Docker host and a random key of at least 32 characters. Set `PULSE_LIBRARY_PATH` to the directory and `PULSE_LIBRARY_TOKEN_PATH` to a file containing the key, then start Compose with `-f compose.yaml -f compose.private-library.yaml`. Open **Your Library → Private library** on the website and enter the key. Files begin playing as the upload reaches the server. Once an upload finishes, seeking uses HTTP byte ranges. If using Nginx, add the [upload location](../deploy/nginx-private-upload.conf) to the site's HTTPS server block so it forwards upload chunks immediately. The regular online catalog has its own playback path and is unaffected.

The private library is disabled when those settings are absent. Keep the key and directory private. Uploaded files remain on the server until you remove them from the host directory.

From the repository root, run the following with Docker Engine and Docker Compose installed.

```sh
docker compose up -d --build
```

Open [Beta Web](http://127.0.0.1:8002/). The image includes Python, Node.js, FFmpeg, and Playwright's Chromium. The `audio-cache` Docker volume survives container replacement. Set `PULSE_HTTP_PORT` to override the host port.

### HTTP on EC2

To serve the website directly over HTTP, allow inbound TCP port 8002 from the clients you want to reach Beta. Start Compose with an external bind address.

```sh
PULSE_BIND_ADDRESS=0.0.0.0 docker compose up -d --build
```

Open `http://YOUR_EC2_PUBLIC_IP:8002/`. The Android app requires HTTPS for a remote backend. When you have an HTTPS URL for your domain, set it at build time.

```sh
./gradlew :app:assembleDebug -PPULSE_CATALOG_URL=https://beta.example.com/
```

### Optional audio authentication

If the audio upstream asks you to sign in, Beta can pass a valid Netscape-format cookie file for your own session to yt-dlp. Use this on a personal deployment with access limited to trusted clients. The bridge uses the session only for tracks the extractor identifies as public. Session expiry or upstream restrictions can still cause playback to fail. [yt-dlp cookie documentation](https://github.com/yt-dlp/yt-dlp/wiki/FAQ#how-do-i-pass-cookies-to-yt-dlp)

Transfer the file to EC2 over SSH. Keep it out of the repository, the Docker build context, and chat. From the repository root on EC2, install it with read access for the container's service user and enable the Compose override.

```sh
sudo install -D -o 10001 -g root -m 0400 ~/youtube-cookies.txt /etc/pulse/youtube-cookies.txt
docker compose -f compose.yaml -f compose.audio-auth.yaml up -d --build
```

Recreate the Beta container when replacing the cookie file so the mount picks up the new file. To disable audio authentication, start Compose using only the original `compose.yaml`.

## Run locally

Run from the repository root with Python 3.11 or later and a current Node.js release on your PATH.

```sh
python -m venv .venv
.venv/bin/python -m pip install -r discovery-bridge/requirements.txt
.venv/bin/python -m playwright install chromium
.venv/bin/python -m uvicorn main:app --app-dir discovery-bridge --host 127.0.0.1 --port 8767
```

Open [Beta in your browser](http://127.0.0.1:8767/). The web player is served directly from `discovery-bridge/web` and needs no frontend build. On Linux systems missing browser libraries, use `python -m playwright install --with-deps chromium` in the virtual environment.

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
3. Paste the link in Beta. The bridge reads successive pages for playlists Spotify allows the account to access. Public links remain available when the account lacks access.

The account connection is for a personal loopback bridge. Keep it off shared reverse proxies. Credentials are stored under `~/.config/pulse-bridge/`. To disconnect, revoke the app in Spotify and remove the local `spotify-client-id` file. Beta keeps repeated songs in order and labels unmatched songs as unavailable. Playback skips unavailable entries.

## Cache

- The bridge retains up to 512 MiB of audio across restarts. It expires tracks after seven days without access and evicts the least recently used files when it needs space. Set `PULSE_AUDIO_CACHE_DIR` to choose a different cache directory.
- Beta retains up to 256 MiB of audio and 16 MiB of catalog metadata on Android. Fully cached tracks can replay without the bridge while the cache entry is available. Android may reclaim app cache space.
