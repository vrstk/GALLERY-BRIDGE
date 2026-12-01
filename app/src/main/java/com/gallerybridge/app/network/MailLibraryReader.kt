package com.gallerybridge.app.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/** Dedicated read-only HTTP client. Redirects (including same host) are rejected. */
internal class MailLibraryReader(rawRoot: String, email: String, password: String) {
    private val root = MailLibraryPolicy.root(rawRoot)
    private val auth = Credentials.basic(email.trim(), password)
    private val thumbnails = Semaphore(2)
    private val client = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(30, TimeUnit.SECONDS).build()

    suspend fun list(id: String?): LibraryListing.Snapshot = withContext(Dispatchers.IO) {
        val url = MailLibraryPolicy.checked(root, id ?: root.toString())
        val xml = """<?xml version="1.0" encoding="utf-8"?>
            <d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/><d:getcontenttype/>
            <d:getcontentlength/></d:prop></d:propfind>""".trimIndent()
        val request = Request.Builder().url(url).header("Authorization", auth)
            .header("Depth", "1").method("PROPFIND", xml.toRequestBody("application/xml".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            require(response.code == 207)
            val body = response.body ?: error("Пустой ответ Mail WebDAV.")
            MailLibraryPolicy.parse(root, url, response.code,
                bounded(body, 4 * 1024 * 1024).toString(Charsets.UTF_8))
        }
    }

    suspend fun thumbnail(entry: LibraryListing.Entry): Bitmap = thumbnails.withPermit {
        photo(entry, maxEdge = 256, limit = 4 * 1024 * 1024)
    }

    suspend fun photo(entry: LibraryListing.Entry, maxEdge: Int = 2048,
        limit: Int = 16 * 1024 * 1024): Bitmap = withContext(Dispatchers.IO) {
        require(entry.photo && !entry.folder)
        require(maxEdge in 1..2048 && limit in 1..16 * 1024 * 1024)
        require(entry.bytes == null || entry.bytes in 1..limit.toLong())
        val request = Request.Builder().url(MailLibraryPolicy.checked(root, entry.id))
            .header("Authorization", auth).get().build()
        val data = client.newCall(request).execute().use { response ->
            require(response.code == 200)
            val body = response.body ?: error("Пустая фотография.")
            require(body.contentType()?.type == "image")
            bounded(body, limit)
        }
        require(entry.bytes == null || entry.bytes == data.size.toLong())
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxEdge) sample *= 2
        coroutineContext.ensureActive()
        BitmapFactory.decodeByteArray(data, 0, data.size,
            BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("Не удалось декодировать фотографию.")
    }

    private suspend fun bounded(body: ResponseBody, limit: Int): ByteArray {
        require(body.contentLength() <= limit)
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        body.byteStream().use { input ->
            while (true) {
                coroutineContext.ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= limit) { "Превышен предел размера ответа." }
                output.write(buffer, 0, count)
            }
        }
        return output.toByteArray()
    }
}
