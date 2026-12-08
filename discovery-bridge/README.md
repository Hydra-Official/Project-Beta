# Pulse catalog bridge

The bridge supplies online search, albums, artists, and audio. The Android app streams through its native player and retains a bounded cache for replay.

## Run locally

Run from the repository root with Python 3.11 or later and a current Node.js release on your PATH.

```sh
python -m venv .venv
.venv/bin/python -m pip install -r discovery-bridge/requirements.txt
.venv/bin/python -m uvicorn main:app --app-dir discovery-bridge --host 127.0.0.1 --port 8767
```

Connect the phone with USB debugging and install the debug build.

```sh
adb reverse tcp:8767 tcp:8767
./gradlew :app:installDebug
```

Debug builds use the local bridge by default. If the phone disconnects, run the reverse command again after reconnecting. For access away from the laptop, host the bridge over HTTPS and set `PULSE_CATALOG_URL` to its base URL when building.

## Spotify playlist import

In Your Library, tap **+ → Import from Spotify** and paste a public playlist link. The bridge reads up to 100 items from the public playlist and matches songs to the Pulse catalog by title, artist, and duration. Pulse saves the matches in playlist order and reports how many items were skipped. Private playlists require account access.

## Cache

- The bridge retains up to 512 MiB of audio across restarts. It expires tracks after seven days without access and evicts the least recently used files when it needs space. Set `PULSE_AUDIO_CACHE_DIR` to choose a different cache directory.
- Pulse retains up to 256 MiB of audio and 16 MiB of catalog metadata on Android. Fully cached tracks can replay without the bridge while the cache entry is available. Android may reclaim app cache space.
