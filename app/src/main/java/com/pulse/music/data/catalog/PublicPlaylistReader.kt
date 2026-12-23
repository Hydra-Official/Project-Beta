package com.pulse.music.data.catalog

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.pulse.music.data.repository.PlaylistImportException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import javax.inject.Inject
import kotlin.coroutines.resume

class PublicPlaylistReader @Inject constructor(@param:ApplicationContext private val context: Context) {
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun complete(preview: SpotifyPlaylist): SpotifyPlaylist = withContext(Dispatchers.Main) {
        val id = preview.playlistId
        if (id == null || !id.matches(Regex("[a-zA-Z0-9]{22}"))) incomplete()
        val view = WebView(context)
        try {
            view.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                blockNetworkImage = true
                userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36"
            }
            view.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.isForMainFrame && (request.url.scheme != "https" || request.url.host != "open.spotify.com")
            }
            // A desktop viewport exposes the numbered grid, including rows loaded during scrolling.
            val density = context.resources.displayMetrics.density
            val width = (1440 * density).toInt()
            val height = (1350 * density).toInt()
            view.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, width, height)
            view.loadUrl("https://open.spotify.com/playlist/$id")
            withTimeoutOrNull(120_000) { collect(view, preview) } ?: incomplete()
        } finally {
            view.stopLoading()
            view.destroy()
        }
    }

    private suspend fun collect(view: WebView, preview: SpotifyPlaylist): SpotifyPlaylist {
        val tracks = mutableListOf<ImportTrackMetadata>()
        var total = preview.totalItems
        while (total == null || tracks.size < total) {
            delay(400)
            val result = suspendCancellableCoroutine<String> { continuation ->
                view.evaluateJavascript("($READ_ROWS)(${tracks.size + 1})") { continuation.resume(it ?: "null") }
            }
            if (result == "null") continue
            val page = JSONObject(result)
            val count = page.getInt("count")
            val rows = page.getJSONArray("rows")
            if (count <= 0 || rows.length() == 0) continue
            if (total != null && total != count) incomplete()
            total = count
            for (index in 0 until rows.length()) {
                val row = rows.getJSONObject(index)
                if (row.getInt("position") != tracks.size + 1 || tracks.size >= count) incomplete()
                val title = row.getString("title")
                val existing = preview.tracks.getOrNull(tracks.size)
                if (existing != null && existing.title != title) incomplete()
                tracks += existing ?: ImportTrackMetadata(
                    title.take(512),
                    row.getString("artist").take(512),
                    row.optLong("duration").takeIf { it in 1..86_400_000L },
                )
            }
        }
        return preview.copy(tracks = tracks, visibleItems = tracks.size, totalItems = total)
    }

    private fun incomplete(): Nothing =
        throw PlaylistImportException("Couldn’t read the full Spotify playlist. Check your connection and try again.")

    private companion object {
        // Collect consecutive rows only. Spotify recycles older rows as the grid scrolls.
        const val READ_ROWS = """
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
                    const duration = time ? (Number(time[1]) * 60 + Number(time[2])) * 1000 : null;
                    rows.push({position, title, artist, duration});
                    last = row;
                }
                if (last) last.scrollIntoView({block: 'start'});
                return {count, rows};
            }
        """
    }
}
