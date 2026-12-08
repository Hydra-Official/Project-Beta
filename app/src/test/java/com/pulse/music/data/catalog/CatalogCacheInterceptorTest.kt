package com.pulse.music.data.catalog

import com.sun.net.httpserver.HttpServer
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

class CatalogCacheInterceptorTest {
    @get:Rule
    val directory = TemporaryFolder()

    @Test
    fun `uses the disk response after server failure or disconnection`() {
        val status = AtomicInteger(200)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/search") { exchange ->
            exchange.responseHeaders.set("Cache-Control", "private, max-age=0")
            val body = if (status.get() == 200) "catalog results" else "server unavailable"
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status.get(), bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val request = Request.Builder().url("http://127.0.0.1:${server.address.port}/search").build()
        Cache(directory.newFolder(), 64 * 1024L).use { cache ->
            val client = OkHttpClient.Builder().cache(cache).addInterceptor(CatalogCacheInterceptor()).build()
            try {
                client.newCall(request).execute().use { assertEquals("catalog results", it.body.string()) }
                status.set(503)
                client.newCall(request).execute().use {
                    assertNotNull(it.cacheResponse)
                    assertEquals("catalog results", it.body.string())
                }
            } finally {
                server.stop(0)
            }
            client.newCall(request).execute().use {
                assertNotNull(it.cacheResponse)
                assertEquals("catalog results", it.body.string())
            }
        }
    }
}
