package com.zonepulse.app.data.sync

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ManifestFetchResponse {
    data object NotModified : ManifestFetchResponse
    data class Success(val body: String, val etag: String?) : ManifestFetchResponse
    data class HttpError(val code: Int) : ManifestFetchResponse
}

interface CatalogTransport {
    fun fetchManifest(url: String, etag: String?): ManifestFetchResponse
    fun fetchBytes(url: String): ByteArray
}

@Singleton
class HttpCatalogTransport @Inject constructor() : CatalogTransport {
    override fun fetchManifest(url: String, etag: String?): ManifestFetchResponse {
        require(url.startsWith("https://")) { "Catalog manifest URL must use HTTPS" }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            if (!etag.isNullOrBlank()) {
                setRequestProperty("If-None-Match", etag)
            }
        }
        return try {
            val code = conn.responseCode
            when (code) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> ManifestFetchResponse.NotModified
                in 200..299 -> {
                    val body = conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                    val newEtag = conn.getHeaderField("ETag")
                    ManifestFetchResponse.Success(body = body, etag = newEtag)
                }
                else -> ManifestFetchResponse.HttpError(code)
            }
        } finally {
            conn.disconnect()
        }
    }

    override fun fetchBytes(url: String): ByteArray {
        require(url.startsWith("https://")) { "Catalog payload URL must use HTTPS" }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code downloading catalog bytes")
            }
            conn.inputStream.use { input ->
                val bytes = input.readBytes()
                require(bytes.size <= MAX_CATALOG_BYTES) {
                    "Catalog payload exceeds safety limit (${bytes.size} bytes)"
                }
                bytes
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MAX_CATALOG_BYTES = 5 * 1024 * 1024
    }
}
