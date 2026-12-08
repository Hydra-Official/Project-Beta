"""Read public playlist metadata and match recordings to Pulse's catalog."""

import base64
from html.parser import HTMLParser
import json
import re
import unicodedata
from urllib.parse import urljoin, urlsplit, urlunsplit

from requests import Session

import catalog

PLAYLIST_ID = r"[A-Za-z0-9]{22}"
PLAYLIST_PATH = re.compile(
    rf"/(?:intl-[a-zA-Z-]+/)?(?:embed/|user/[^/]+/)?playlist/({PLAYLIST_ID})/?"
)
SHORT_LINK_HOSTS = {"spotify.link", "spoti.fi", "spotify.app.link"}
PUBLIC_TRACK_LIMIT = 100
MAX_PAGE_BYTES = 3_000_000
FEATURING = re.compile(r"\s*[\[(]\s*(?:feat\.?|ft\.?)\s+[^\])]+[\])]|\s+(?:feat\.?|ft\.?)\s+.*$", re.IGNORECASE)
REMASTER = re.compile(
    r"\s+(?:-\s*|[\[(])(?:\d{4}\s+)?remaster(?:ed)?(?:\s+\d{4})?[\])]?$",
    re.IGNORECASE,
)


class InvalidPlaylistLink(ValueError):
    pass


class PlaylistUnavailable(ValueError):
    pass


class PlaylistSession(Session):
    def request(self, method, url, **kwargs):
        kwargs.setdefault("timeout", (2, 4))
        kwargs.setdefault("allow_redirects", False)
        return super().request(method, url, **kwargs)


def playlist_id(link):
    link = link.strip()
    uri = re.fullmatch(rf"spotify:playlist:({PLAYLIST_ID})", link)
    if uri:
        return uri.group(1)
    with PlaylistSession() as session:
        for _ in range(5):
            try:
                parts = urlsplit(link)
                valid_url = parts.scheme == "https" and parts.username is None and parts.password is None
                valid_url = valid_url and parts.port in (None, 443)
                host = parts.hostname
            except ValueError as error:
                raise InvalidPlaylistLink from error
            if not valid_url:
                break
            if host == "open.spotify.com":
                match = PLAYLIST_PATH.fullmatch(parts.path)
                if match:
                    return match.group(1)
                break
            if host not in SHORT_LINK_HOSTS:
                break
            short_url = urlunsplit(("https", host, parts.path, parts.query, ""))
            with session.get(short_url, stream=True) as response:
                if not response.is_redirect:
                    break
                link = urljoin(link, response.headers["Location"])
    raise InvalidPlaylistLink


class ScriptData(HTMLParser):
    def __init__(self, script_id):
        super().__init__()
        self.script_id = script_id
        self.reading = False
        self.chunks = []

    def handle_starttag(self, tag, attrs):
        if tag == "script" and dict(attrs).get("id") == self.script_id:
            self.reading = True

    def handle_data(self, data):
        if self.reading:
            self.chunks.append(data)

    def handle_endtag(self, tag):
        if tag == "script":
            self.reading = False


def script_data(session, path, script_id, encoded=False):
    with session.get(f"https://open.spotify.com/{path}", stream=True) as response:
        if response.status_code in (401, 403, 404):
            raise PlaylistUnavailable
        response.raise_for_status()
        if response.is_redirect:
            raise PlaylistUnavailable
        page = bytearray()
        for chunk in response.iter_content(chunk_size=32_768):
            page.extend(chunk)
            if len(page) > MAX_PAGE_BYTES:
                raise ValueError("Spotify playlist page is too large")
    parser = ScriptData(script_id)
    parser.feed(page.decode("utf-8"))
    source = "".join(parser.chunks)
    return json.loads(base64.b64decode(source) if encoded else source)


def public_total(session, identifier, uri):
    try:
        state = script_data(session, f"playlist/{identifier}", "initialState", encoded=True)
        count = state["entities"]["items"][uri]["content"]["totalCount"]
        return count if isinstance(count, int) else None
    except (KeyError, ValueError, OSError):
        return None


def public_playlist(identifier):
    uri = f"spotify:playlist:{identifier}"
    with PlaylistSession() as session:
        state = script_data(session, f"embed/playlist/{identifier}", "__NEXT_DATA__")
        entity = state.get("props", {}).get("pageProps", {}).get("state", {}).get("data", {}).get("entity")
        if not entity or entity.get("type") != "playlist" or entity.get("uri") != uri:
            raise PlaylistUnavailable
        rows = entity.get("trackList")
        if not isinstance(rows, list):
            raise ValueError("Spotify returned a playlist without its track list")
        visible = min(len(rows), PUBLIC_TRACK_LIMIT)
        total = len(rows)
        if total == PUBLIC_TRACK_LIMIT:
            total = public_total(session, identifier, uri)
            if total is not None:
                total = max(visible, total)
    tracks = []
    for row in rows[:visible]:
        if not isinstance(row, dict) or not (row.get("uri") or "").startswith("spotify:track:"):
            continue
        title = (row.get("title") or "").strip()
        artist = (row.get("subtitle") or "").strip()
        if not title or not artist:
            continue
        duration = row.get("duration")
        tracks.append({
            "title": title[:512],
            "artist": artist[:512],
            "duration_ms": duration if isinstance(duration, int) and 0 < duration <= 86_400_000 else None,
        })
    return {
        "name": (entity.get("name") or "Imported playlist").strip()[:255] or "Imported playlist",
        "tracks": tracks,
        "visible_items": visible,
        "total_items": total,
    }


def base_title(title):
    return FEATURING.sub("", REMASTER.sub("", title)).strip()


def normalized(text):
    text = unicodedata.normalize("NFKD", text.casefold())
    text = "".join(c for c in text if not unicodedata.combining(c) and c not in "'’")
    return " ".join(re.findall(r"[^\W_]+", text))


def best_match(title, artist, duration_ms, candidates):
    expected_title = normalized(base_title(title))
    supplied_title = normalized(title)
    artist_prefixes = {normalized(artist)}
    artist_prefixes.update(normalized(artist[:match.start()]) for match in re.finditer(r",\s+", artist))
    artist_prefixes.discard("")
    if not expected_title or not artist_prefixes:
        return None
    matches = []
    for candidate in candidates:
        song = catalog.track(candidate)
        if song is None or normalized(base_title(song["title"])) != expected_title:
            continue
        if not any(normalized(credit.get("name", "")) in artist_prefixes for credit in candidate.get("artists") or []):
            continue
        seconds = song["duration_seconds"]
        difference = abs(seconds * 1000 - duration_ms) if duration_ms and seconds else None
        if difference is not None and difference > min(15_000, max(6_000, duration_ms * 0.05)):
            continue
        matches.append(((difference is None, normalized(song["title"]) != supplied_title, difference or 0), song))
    return min(matches, key=lambda entry: entry[0], default=(None, None))[1]


def match_track(title, artist, duration_ms):
    query = f"{base_title(title)} {artist}"[:160].strip()
    candidates = catalog.with_catalog(lambda client: client.search(query, filter="songs", limit=12))
    return {"track": best_match(title, artist, duration_ms, candidates)}
