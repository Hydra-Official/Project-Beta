package com.pulse.music.data.catalog

import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Serve a recent disk entry when the online catalog cannot be reached. */
internal class CatalogCacheInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val live = try {
            chain.proceed(chain.request())
        } catch (error: IOException) {
            if (chain.call().isCanceled()) throw error
            return cached(chain) ?: throw error
        }
        if (live.code < 500 || chain.call().isCanceled()) return live
        live.close()
        val fallback = live.newBuilder().body(ByteArray(0).toResponseBody()).build()
        return try {
            cached(chain) ?: fallback
        } catch (_: IOException) {
            fallback
        }
    }

    private fun cached(chain: Interceptor.Chain): Response? {
        val response = chain.proceed(chain.request().newBuilder().cacheControl(STALE_CACHE).build())
        if (response.isSuccessful) return response
        response.close()
        return null
    }

    private companion object {
        val STALE_CACHE = CacheControl.Builder().onlyIfCached().maxStale(7, TimeUnit.DAYS).build()
    }
}
