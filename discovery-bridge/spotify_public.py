"""Read the remaining numbered rows of a public playlist when the embed stops early."""

import logging
from threading import BoundedSemaphore
from time import monotonic

from playwright.sync_api import Error, sync_playwright

from spotify_playlist import public_playlist

logger = logging.getLogger(__name__)
_slots = BoundedSemaphore(1)

# The grid is virtualized. Advance from the last consecutive position, preserving repeats.
_READ_ROWS = r"""
first => {
    const grid = document.querySelector('[role="row"] a[href*="/track/"]')?.closest('[role="grid"][aria-rowcount]');
    if (!grid) return null;
    const count = Number(grid.getAttribute('aria-rowcount')) - 1;
    const rows = [];
    let last;
    for (const row of grid.querySelectorAll('[role="row"][aria-rowindex]')) {
        const position = Number(row.getAttribute('aria-rowindex')) - 1;
        if (position !== first + rows.length) continue;
        const title = row.querySelector('a[href*="/track/"]')?.innerText.trim();
        const artist = Array.from(row.querySelectorAll('a[href*="/artist/"]'),
            link => link.innerText.trim()).join(', ');
        if (!title || !artist) break;
        const time = row.innerText.match(/(\d+):(\d{2})\s*$/);
        const duration_ms = time ? (Number(time[1]) * 60 + Number(time[2])) * 1000 : null;
        rows.push({title, artist, duration_ms});
        last = row;
    }
    if (last) last.scrollIntoView({block: 'start'});
    return {count, rows};
}
"""


def _collect(page, preview, deadline):
    tracks = []
    total = preview["total_items"]
    while monotonic() < deadline:
        chunk = page.evaluate(_READ_ROWS, len(tracks) + 1)
        if chunk and chunk["rows"]:
            if total is None:
                total = chunk["count"]
            if total != chunk["count"] or total < preview["visible_items"]:
                raise ValueError("Playlist changed size")
            for row in chunk["rows"]:
                if len(tracks) < preview["visible_items"]:
                    original = preview["tracks"][len(tracks)]
                    if original["title"] != row["title"]:
                        raise ValueError("Playlist changed order")
                    tracks.append(original)
                else:
                    tracks.append(row)
            if len(tracks) == total:
                return {**preview, "tracks": tracks, "visible_items": total, "total_items": total}
        page.wait_for_timeout(300)
    raise TimeoutError("Incomplete playlist")


def complete_public_playlist(identifier):
    preview = public_playlist(identifier)
    if preview["visible_items"] == preview["total_items"]:
        return preview
    if len(preview["tracks"]) != preview["visible_items"] or not _slots.acquire(timeout=5):
        return preview
    try:
        deadline = monotonic() + 120
        with sync_playwright() as runtime:
            browser = runtime.chromium.launch(timeout=15_000)
            try:
                page = browser.new_page(viewport={"width": 1440, "height": 1500})
                page.route("**/*", lambda route: route.abort() if route.request.resource_type in
                           ("image", "media", "font") else route.continue_())
                page.goto(f"https://open.spotify.com/playlist/{identifier}", wait_until="commit", timeout=45_000)
                return _collect(page, preview, deadline)
            finally:
                browser.close()
    except (Error, TimeoutError, ValueError) as error:
        # Android can still finish from a preview using its on-device reader.
        logger.warning("Public playlist rendering failed (%s)", type(error).__name__)
        return preview
    finally:
        _slots.release()
