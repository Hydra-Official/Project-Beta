"""Serve Pulse's online catalog and audio."""

from contextlib import asynccontextmanager
from pathlib import Path
from fastapi.staticfiles import StaticFiles
import logging
from subprocess import CalledProcessError, TimeoutExpired
from typing import Annotated

from fastapi import FastAPI, HTTPException, Query, Request, Response
from pydantic import BaseModel, Field
from requests import HTTPError
from spotipy.exceptions import SpotifyOauthError

import catalog
import spotify_playlist
import spotify_public
import spotify_account
from audio import AudioCache, AudioCacheBusy, AudioUnavailable, LeasedFileResponse


@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.audio = AudioCache()
    app.state.catalog = catalog.CatalogCache()
    yield


app = FastAPI(title="Pulse catalog", lifespan=lifespan)
logger = logging.getLogger(__name__)


def catalog_result(request, response, key, ttl, load):
    try:
        contents, stale = request.app.state.catalog.get(key, ttl, load)
    except Exception as error:
        logger.warning("Catalog lookup failed (%s)", type(error).__name__)
        raise HTTPException(status_code=502, detail="The online catalog is unavailable") from error
    response.headers["Cache-Control"] = f"private, max-age={30 if stale else ttl}"
    return contents


@app.get("/v1/catalog/search")
def search(request: Request, response: Response, q: Annotated[str, Query(min_length=2, max_length=160)]):
    query = " ".join(q.split())
    if len(query) < 2:
        raise HTTPException(status_code=422, detail="Enter at least two search characters")
    return catalog_result(request, response, ("search", query.casefold()), 300, lambda: catalog.search(query))


@app.get("/v1/catalog/home")
def home(request: Request, response: Response, genre: Annotated[str | None, Query(max_length=80)] = None):
    return catalog_result(request, response, ("home", genre), 900, lambda: catalog.home(genre))


@app.get("/v1/catalog/collections/{identifier}")
def collection(identifier: str, request: Request, response: Response):
    if not catalog.BROWSE_ID.fullmatch(identifier):
        raise HTTPException(status_code=404, detail="Collection unavailable")
    return catalog_result(request, response, ("collection", identifier), 1800, lambda: catalog.collection_details(identifier))


@app.get("/v1/catalog/artists/{identifier}")
def artist(identifier: str, request: Request, response: Response):
    if not catalog.BROWSE_ID.fullmatch(identifier):
        raise HTTPException(status_code=404, detail="Artist unavailable")
    return catalog_result(request, response, ("artist", identifier), 1800, lambda: catalog.artist_details(identifier))


class SpotifyLink(BaseModel):
    link: str = Field(min_length=1, max_length=2048)
    offset: int | None = Field(default=None, ge=0)


class TrackToMatch(BaseModel):
    title: str = Field(min_length=1, max_length=512)
    artist: str = Field(min_length=1, max_length=512)
    duration_ms: int | None = Field(default=None, gt=0, le=86_400_000)


@app.post("/v1/imports/spotify")
def spotify_import(body: SpotifyLink, request: Request, response: Response):
    try:
        identifier = spotify_playlist.playlist_id(body.link)
        if body.offset is not None:
            response.headers["Cache-Control"] = "no-store"
            local = request.client and request.client.host in ("127.0.0.1", "::1")
            token = spotify_account.access_token() if local else None
            if token:
                try:
                    return spotify_playlist.account_page(identifier, token, body.offset)
                except HTTPError as error:
                    if error.response.status_code == 401:
                        raise HTTPException(401, "Reconnect Spotify") from error
                    if error.response.status_code not in (403, 404) or body.offset:
                        raise
            if body.offset:
                raise HTTPException(401, "Reconnect Spotify")
        contents, _ = request.app.state.catalog.get(
            ("spotify-playlist", identifier), 180, lambda: spotify_public.complete_public_playlist(identifier), wait_timeout=135,
        )
        return contents
    except SpotifyOauthError as error:
        raise HTTPException(401, "Reconnect Spotify") from error
    except spotify_playlist.InvalidPlaylistLink as error:
        raise HTTPException(status_code=400, detail="Paste a Spotify playlist link") from error
    except spotify_playlist.PlaylistUnavailable as error:
        raise HTTPException(status_code=404, detail="This playlist is not publicly accessible") from error
    except HTTPError as error:
        if error.response is not None and error.response.status_code == 429:
            raise HTTPException(status_code=429, detail="Spotify is busy. Try again shortly") from error
        raise HTTPException(status_code=502, detail="Could not read the playlist") from error
    except (OSError, KeyError, ValueError) as error:
        logger.warning("Spotify playlist lookup failed (%s)", type(error).__name__)
        raise HTTPException(status_code=502, detail="Could not read the playlist") from error


@app.post("/v1/catalog/match")
def catalog_match(body: TrackToMatch, request: Request, response: Response):
    key = ("recording-match", body.title.casefold(), body.artist.casefold(), body.duration_ms)
    return catalog_result(
        request, response, key, 3600,
        lambda: spotify_playlist.match_track(body.title, body.artist, body.duration_ms),
    )


@app.get("/v1/catalog/tracks/{video_id}/stream")
@app.head("/v1/catalog/tracks/{video_id}/stream", include_in_schema=False)
def stream(video_id: str, request: Request):
    if not catalog.VIDEO_ID.fullmatch(video_id):
        raise HTTPException(status_code=404, detail="Track unavailable")
    try:
        lease = request.app.state.audio.acquire(video_id)
    except AudioUnavailable as error:
        raise HTTPException(status_code=404, detail="Audio is unavailable") from error
    except AudioCacheBusy as error:
        raise HTTPException(status_code=503, detail="The audio bridge is busy") from error
    except (CalledProcessError, TimeoutExpired, TimeoutError, OSError) as error:
        logger.warning("Could not prepare audio (%s)", type(error).__name__)
        raise HTTPException(status_code=502, detail="Could not load audio") from error
    return LeasedFileResponse(lease)


# Register after the API so the player and mobile client use the same endpoints.
app.mount("/", StaticFiles(directory=Path(__file__).with_name("web"), html=True), name="player")
