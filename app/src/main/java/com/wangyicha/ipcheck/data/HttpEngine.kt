package com.wangyicha.ipcheck.data

import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class HttpTextResult(
    val body: String?,
    val latencyMs: Long,
    val error: String?,
) {
    val ok: Boolean get() = error == null && !body.isNullOrBlank()
}

class HttpEngine(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build(),
) {
    fun get(url: String, userAgent: String = DEFAULT_UA): HttpTextResult {
        val started = System.nanoTime()
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "*/*")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val latency = (System.nanoTime() - started) / 1_000_000
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    HttpTextResult(body.ifBlank { null }, latency, "HTTP ${response.code}")
                } else {
                    HttpTextResult(body, latency, null)
                }
            }
        } catch (e: Exception) {
            val latency = (System.nanoTime() - started) / 1_000_000
            HttpTextResult(null, latency, e.message ?: e.javaClass.simpleName)
        }
    }

    fun measureLatency(url: String): HttpTextResult = get(url)

    companion object {
        const val DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 14; WangYiCha) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }
}
