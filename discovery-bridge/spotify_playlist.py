"""Read public playlist metadata and match recordings to Beta's catalog."""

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
PUBLIC_PAGE_SIZE = 100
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
        visible = len(rows)
        total = len(rows)
        if total >= PUBLIC_PAGE_SIZE:
            total = public_total(session, identifier, uri)
            if total is not None:
                total = max(visible, total)
    tracks = []
    for row in rows:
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
        "playlist_id": identifier,
        "visible_items": visible,
        "total_items": total,
    }


def account_page(identifier, token, offset):
    url = f"https://api.spotify.com/v1/playlists/{identifier}"
    with PlaylistSession() as session:
        session.headers["Authorization"] = f"Bearer {token}"
        metadata = session.get(url, params={"fields": "name,snapshot_id"})
        metadata.raise_for_status()
        details = metadata.json()
        response = session.get(f"{url}/items", params={"limit": 50, "offset": offset})
        response.raise_for_status()
        page = response.json()
    rows = page["items"]
    end = offset + len(rows)
    total = page["total"]
    if page["offset"] != offset or end > total or (end < total and not rows):
        raise ValueError("Incomplete Spotify page")
    tracks = []
    for row in rows:
        if not row:
            continue
        song = row.get("item") or row.get("track")
        if not song or song.get("type") != "track" or not song.get("name"):
            continue
        artist = ", ".join(a["name"] for a in song.get("artists") or [] if a and a.get("name"))
        if artist:
            duration = song.get("duration_ms")
            tracks.append({
                "title": song["name"][:512],
                "artist": artist[:512],
                "duration_ms": duration if duration and 0 < duration <= 86_400_000 else None,
            })
    return {
        "name": details["name"] or "Imported playlist",
        "tracks": tracks,
        "visible_items": len(rows),
        "total_items": total,
        "next_offset": end if end < total else None,
        "snapshot": details["snapshot_id"],
        "playlist_id": identifier,
    }


def base_title(title):
    title = FEATURING.sub("", REMASTER.sub("", title))
    title = re.sub(r"\s*\(with [^)]+\)", "", title, flags=re.I)
    return re.sub(r"\s*(?:- |\()from the series .*$", "", title, flags=re.I).strip()


def normalized(text):
    text = unicodedata.normalize("NFKD", text.casefold())
    text = "".join(c for c in text if not unicodedata.combining(c) and c not in "'’")
    return " ".join(re.findall(r"[^\W_]+", text))


def _unique_best(matches):
    if not matches:
        return None
    best = min(rank for rank, _ in matches)
    tied = {song["id"]: song for rank, song in matches if rank == best}
    return next(iter(tied.values())) if len(tied) == 1 else None


def best_match(title, artist, duration_ms, candidates):
    return _unique_best(_rank_songs(title, artist, duration_ms, candidates))


def _rank_songs(title, artist, duration_ms, candidates):
    expected_title = normalized(base_title(title))
    supplied_title = normalized(title)
    artists = {normalized(name) for name in re.split(r",\s+", artist)}
    artist_prefixes = {normalized(artist)}
    artist_prefixes.update(normalized(artist[:match.start()]) for match in re.finditer(r",\s+", artist))
    artist_prefixes.discard("")
    if not expected_title or not artist_prefixes:
        return []
    matches = []
    for candidate in candidates:
        song = catalog.track(candidate)
        if song is None:
            continue
        label = base_title(song["title"])
        original, separator, romanized = label.partition(" - ")
        alternate = separator and not original.isascii() and normalized(romanized) == expected_title
        if normalized(label) != expected_title and not alternate:
            continue
        credits = {normalized(credit["name"]) for credit in candidate.get("artists") or [] if credit.get("name")}
        combined = {normalized(name) for name in song["artist"].split(" & ")}
        if not credits.intersection(artist_prefixes) and not (combined <= artists and duration_ms and song["duration_seconds"]):
            continue
        seconds = song["duration_seconds"]
        difference = abs(seconds * 1000 - duration_ms) if duration_ms and seconds else None
        if difference is not None and difference > min(15_000, max(6_000, duration_ms * 0.05)):
            continue
        matches.append(((difference is None, normalized(song["title"]) != supplied_title, difference or 0), song))
    return matches


def video_match(title, artist, duration_ms, candidates):
    if not duration_ms:
        return None
    primary = normalized(artist.split(", ")[0])
    expected = normalized(base_title(title))
    if not primary or not expected:
        return None
    matches = []
    for item in candidates:
        song = catalog.track(item)
        if not song or not song["duration_seconds"] or abs(song["duration_seconds"] * 1000 - duration_ms) > 3000:
            continue
        label = re.sub(r"\((?:lyrics?|official audio|official music video)\)", "", song["title"], flags=re.I)
        label = normalized(base_title(label))
        artist_in_title = label in {f"{primary} {expected}", f"{expected} {primary}"}
        if artist_in_title or (label == expected and normalized(song["artist"].split(", ")[0]) == primary):
            difference = abs(song["duration_seconds"] * 1000 - duration_ms)
            matches.append((difference, {**song, "title": title, "artist": artist, "artist_id": None}))
    return _unique_best(matches)


def match_track(title, artist, duration_ms):
    artist = " ".join(artist.split())
    def lookup(client):
        queries = [f"{base_title(title)} {artist}", f"{title} {artist.split(', ')[0]}"]
        for query in dict.fromkeys(q[:160].strip() for q in queries):
            candidates = client.search(query, filter="songs", limit=12)
            matches = _rank_songs(title, artist, duration_ms, candidates)
            if matches:
                # Ties need listener input. A less specific fallback cannot resolve them.
                return _unique_best(matches)
        videos = client.search(queries[-1][:160], filter="videos", limit=10)
        return video_match(title, artist, duration_ms, videos)

    return {"track": catalog.with_catalog(lookup)}
