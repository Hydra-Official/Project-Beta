"""Serve Beta's online catalog and audio."""

from contextlib import asynccontextmanager
from pathlib import Path
from fastapi.staticfiles import StaticFiles
import logging
from subprocess import CalledProcessError, TimeoutExpired
from time import perf_counter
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
from user_audio import UserAudio
import os


@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.audio = AudioCache()
    app.state.catalog = catalog.CatalogCache()
    root = os.environ.get("PULSE_LIBRARY_DIR")
    token_file = os.environ.get("PULSE_LIBRARY_TOKEN_FILE")
    token = Path(token_file).read_text().strip() if token_file else os.environ.get("PULSE_LIBRARY_TOKEN")
    app.state.user_audio = UserAudio(root, token) if root and token else None
    yield


app = FastAPI(title="Beta catalog", lifespan=lifespan)
logger = logging.getLogger(__name__)


def private_library(request: Request) -> UserAudio:
    library = request.app.state.user_audio
    if library is None:
        raise HTTPException(404, "Private library is disabled")
    library.authorize(request)
    return library


class AudioUpload(BaseModel):
    name: str = Field(min_length=1, max_length=255)
    size: int = Field(gt=0, le=64 * 1024 * 1024)


class LibraryKey(BaseModel):
    token: str = Field(min_length=1)


@app.post("/v1/library/session")
def open_library(body: LibraryKey, request: Request, response: Response):
    library = request.app.state.user_audio
    if library is None:
        raise HTTPException(404, "Private library is disabled")
    session = library.session(body.token)
    response.set_cookie("beta_library", session, httponly=True, secure=True, samesite="strict",
                        max_age=24 * 60 * 60, path="/v1/library")
    response.headers["Cache-Control"] = "no-store"
    return {"ready": True}


@app.get("/v1/library/tracks")
def list_user_audio(request: Request):
    return {"tracks": private_library(request).tracks()}


@app.post("/v1/library/uploads")
def create_audio_upload(body: AudioUpload, request: Request):
    return private_library(request).create(body.name, body.size)


@app.put("/v1/library/uploads/{identifier}")
async def write_audio_upload(identifier: str, request: Request):
    return await private_library(request).upload(identifier, request)


@app.get("/v1/library/tracks/{identifier}/stream")
@app.head("/v1/library/tracks/{identifier}/stream", include_in_schema=False)
def stream_user_audio(identifier: str, request: Request):
    return private_library(request).stream(identifier, request)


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
    started = perf_counter()
    try:
        lease = request.app.state.audio.acquire(video_id)
    except AudioUnavailable as error:
        raise HTTPException(status_code=404, detail="Audio is unavailable") from error
    except AudioCacheBusy as error:
        raise HTTPException(status_code=503, detail="The audio bridge is busy") from error
    except (CalledProcessError, TimeoutExpired, TimeoutError, OSError) as error:
        logger.warning("Could not prepare audio (%s)", type(error).__name__)
        raise HTTPException(status_code=502, detail="Could not load audio") from error
    elapsed_ms = (perf_counter() - started) * 1000
    response = LeasedFileResponse(lease)
    response.headers["Server-Timing"] = f"audio-prepare;dur={elapsed_ms:.1f}"
    return response


# Register after the API so the player and mobile client use the same endpoints.
app.mount("/", StaticFiles(directory=Path(__file__).with_name("web"), html=True), name="player")
