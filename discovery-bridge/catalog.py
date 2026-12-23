"""Fetch and normalize the online catalog for the Android client."""

from collections import OrderedDict
from concurrent.futures import Future
from contextlib import closing
import re
from threading import Lock
from time import monotonic

from requests import Session
from ytmusicapi import YTMusic

VIDEO_ID = re.compile(r"[A-Za-z0-9_-]{11}")
BROWSE_ID = re.compile(r"[A-Za-z0-9_-]{10,128}")
MAX_ENTRIES = 256
STALE_SECONDS = 24 * 60 * 60


class CatalogCache:
    """Bound metadata storage and share concurrent lookups for the same key."""

    def __init__(self):
        self._entries = OrderedDict()
        self._pending = {}
        self._lock = Lock()

    def get(self, key, ttl, load, *, wait_timeout=12):
        with self._lock:
            now = monotonic()
            cached = self._entries.get(key)
            if cached is not None:
                loaded_at, value = cached
                self._entries.move_to_end(key)
                if now - loaded_at < ttl:
                    return value, False
                if now - loaded_at >= STALE_SECONDS:
                    self._entries.pop(key)
                    cached = None
            pending = self._pending.get(key)
            owner = pending is None
            if owner:
                pending = self._pending[key] = Future()
        if not owner:
            return pending.result(timeout=wait_timeout)
        try:
            value = load()
            with self._lock:
                self._entries[key] = (monotonic(), value)
                self._entries.move_to_end(key)
                while len(self._entries) > MAX_ENTRIES:
                    self._entries.popitem(last=False)
            pending.set_result((value, False))
            return value, False
        except Exception as error:
            if cached is not None:
                pending.set_result((cached[1], True))
                return cached[1], True
            pending.set_exception(error)
            raise
        finally:
            with self._lock:
                self._pending.pop(key, None)


class MusicSession(Session):
    def request(self, method, url, **kwargs):
        kwargs.setdefault("timeout", (2, 5))
        return super().request(method, url, **kwargs)


def with_catalog(load):
    with closing(MusicSession()) as session:
        return load(YTMusic(requests_session=session))


def image(item):
    thumbnails = sorted(item.get("thumbnails") or [], key=lambda t: t.get("width") or 0)
    return next((t["url"] for t in reversed(thumbnails) if (t.get("url") or "").startswith("https://")), None)


def credits(item):
    artists = item.get("artists") or []
    if not artists:
        author = item.get("author") or item.get("artist")
        if isinstance(author, dict):
            artists = [author]
        elif isinstance(author, str) and author.casefold().strip() != "youtube music":
            artists = [{"name": author}]
    artists = [
        a for a in artists
        if isinstance(a, dict) and a.get("name") and a["name"].strip().casefold() != "youtube music"
    ]
    name = ", ".join(a["name"] for a in artists)
    return (name or None, artists[0].get("id") if artists else None)


def track(item, parent=None):
    identifier, title = item.get("videoId"), item.get("title")
    if not identifier or not VIDEO_ID.fullmatch(identifier) or not title or item.get("isAvailable") is False:
        return None
    album = item.get("album")
    album_title = album.get("name") if isinstance(album, dict) else album
    album_id = album.get("id") if isinstance(album, dict) else None
    artist, artist_id = credits(item)
    parent = parent or {}
    return {
        "id": identifier, "title": title, "artist": artist or parent.get("artist") or "Unknown artist",
        "artist_id": artist_id or parent.get("artist_id"), "album": album_title or parent.get("title"),
        "album_id": album_id or parent.get("id"), "duration_seconds": item.get("duration_seconds"),
        "artwork_url": image(item) or parent.get("artwork_url"),
    }


def collection(item, identifier=None, is_album=None):
    identifier = identifier or item.get("browseId") or item.get("playlistId")
    title = item.get("title")
    if not identifier or not BROWSE_ID.fullmatch(identifier) or not title:
        return None
    artist, artist_id = credits(item)
    return {
        "id": identifier, "title": title, "artist": artist, "artist_id": artist_id,
        "artwork_url": image(item), "description": item.get("description"),
        "track_count": item.get("trackCount") or 0,
        "is_album": identifier.startswith("MPRE") if is_album is None else is_album,
    }


def artist(item, identifier=None):
    artist_name, artist_id = credits(item)
    identifier = identifier or item.get("browseId") or artist_id
    name = item.get("name") or item.get("artist") or item.get("title") or artist_name
    if not identifier or not BROWSE_ID.fullmatch(identifier) or not isinstance(name, str) or not name.strip():
        return None
    return {
        "id": identifier, "name": name, "artwork_url": image(item),
        "description": item.get("description"),
    }


def unique(items, limit):
    results = {}
    for item in items:
        if item is not None:
            results.setdefault(item["id"], item)
            if len(results) >= limit:
                break
    return list(results.values())


def search(query):
    page = with_catalog(lambda client: client.search(query, limit=24))
    return {
        "tracks": unique((track(item) for item in page if item.get("resultType") == "song"), 24),
        "artists": unique((artist(item) for item in page if item.get("resultType") == "artist"), 12),
        "collections": unique((collection(item) for item in page if item.get("resultType") in ("album", "playlist")), 16),
    }


def home(genre):
    if genre:
        results = search(genre)
        return {
            "tracks": results["tracks"],
            "albums": [item for item in results["collections"] if item["is_album"]],
            "playlists": [item for item in results["collections"] if not item["is_album"]],
        }
    sections = with_catalog(lambda client: client.get_home(limit=3))
    items = [item for section in sections for item in section.get("contents", [])]
    collections = unique((collection(item) for item in items), 30)
    return {
        "tracks": unique((track(item) for item in items), 20),
        "albums": [item for item in collections if item["is_album"]][:12],
        "playlists": [item for item in collections if not item["is_album"]][:12],
    }


def collection_details(identifier):
    is_album = identifier.startswith("MPRE")
    response = with_catalog(
        lambda client: client.get_album(identifier) if is_album else client.get_playlist(identifier.removeprefix("VL"), limit=100)
    )
    details = collection(response, identifier, is_album)
    if details is None:
        raise ValueError("Collection metadata is unavailable")
    tracks = [mapped for item in response.get("tracks", []) if (mapped := track(item, details if is_album else None))]
    return {"collection": details, "tracks": tracks}


def artist_details(identifier):
    response = with_catalog(lambda client: client.get_artist(identifier))
    details = artist(response, identifier)
    if details is None:
        raise ValueError("Artist metadata is unavailable")
    releases = [
        item for group in ("albums", "singles") for item in (response.get(group) or {}).get("results", [])
    ]
    return {
        "artist": details,
        "tracks": unique((track(item) for item in (response.get("songs") or {}).get("results", [])), 30),
        "collections": unique((collection(item) for item in releases), 24),
    }
