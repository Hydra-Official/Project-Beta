package com.pulse.music.data.local.mediastore

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import coil3.Uri as CoilUri

class LocalAudioThumbnailFetcher(
    private val context: Context,
    private val contentUri: Uri,
) : Fetcher {

    override suspend fun fetch(): FetchResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            error("loadThumbnail requires API 29+")
        }
        val bitmap = context.contentResolver.loadThumbnail(
            contentUri,
            Size(THUMBNAIL_SIZE_PX, THUMBNAIL_SIZE_PX),
            null,
        )
        ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    class Factory(
        private val context: Context,
    ) : Fetcher.Factory<CoilUri> {
        override fun create(
            data: CoilUri,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
            if (data.scheme != "content") return null
            val raw = data.toString()
            if (!raw.contains("/audio/media/")) return null
            return LocalAudioThumbnailFetcher(
                context = context,
                contentUri = Uri.parse(raw),
            )
        }
    }

    companion object {
        private const val THUMBNAIL_SIZE_PX = 512
    }
}
