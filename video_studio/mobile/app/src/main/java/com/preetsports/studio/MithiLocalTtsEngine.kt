package com.preetsports.studio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Local-only bridge to the Mithi Python runtime running on the same Android phone
 * (for example inside Termux + Ubuntu proot). No remote endpoint or paid API is used.
 */
class MithiLocalTtsEngine(
    private val baseUrl: String = "http://127.0.0.1:8765"
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.MINUTES)
        .callTimeout(10, TimeUnit.MINUTES)
        .build()

    suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url("$baseUrl/health").get().build()
            client.newCall(request).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun synthesize(
        text: String,
        outputWav: File,
        voice: String = "satvik",
        language: String = "hi"
    ): File = withContext(Dispatchers.IO) {
        require(text.isNotBlank()) { "Narration text is empty." }
        require(voice in setOf("satvik", "anirban", "nakul", "vasant", "siddhant",
            "charvi", "ahana", "vaidehi", "malini", "jahnavi")) { "Unknown Mithi voice." }
        require(language in setOf("hi", "pa", "en")) { "Unsupported configured language." }

        val payload = JSONObject()
            .put("text", text)
            .put("voice", voice)
            .put("lang", language)
        val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url("$baseUrl/synthesize").post(body).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Mithi local runtime error: HTTP ${response.code}")
            val bytes = response.body?.bytes() ?: error("Mithi returned an empty audio response.")
            require(bytes.size > 44) { "Mithi returned an invalid WAV file." }
            outputWav.parentFile?.mkdirs()
            outputWav.writeBytes(bytes)
        }
        outputWav
    }
}
