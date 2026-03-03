package com.fraudshield.smsmonitor

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class FraudResult(
    val isScam: Boolean,
    val category: String,
    val confidence: Double,
    val explanationHindi: String,
    val redFlags: List<String>
)

object FraudShieldApi {

    private const val API_URL =
        "https://fraudshield-api.azurewebsites.net/api/classify"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val JSON_MEDIA_TYPE =
        "application/json; charset=utf-8".toMediaType()

    fun analyze(message: String, source: String, sender: String): FraudResult {
        val requestBody = JSONObject().apply {
            put("message", message)
            put("source", source)
            put("sender", sender)
        }.toString().toRequestBody(JSON_MEDIA_TYPE)

        val request = Request.Builder()
            .url(API_URL)
            .post(requestBody)
            .addHeader("Content-Type", "application/json")
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string()
            ?: throw Exception("Empty response from API")

        if (!response.isSuccessful) {
            throw Exception("API error ${response.code}: $responseBody")
        }

        val json = JSONObject(responseBody)

        val redFlags = mutableListOf<String>()
        val flagsArray = json.optJSONArray("red_flags")
        if (flagsArray != null) {
            for (i in 0 until flagsArray.length()) {
                redFlags.add(flagsArray.getString(i))
            }
        }

        return FraudResult(
            isScam = json.optBoolean("is_scam", false),
            category = json.optString("category", "unknown"),
            confidence = json.optDouble("confidence", 0.0),
            explanationHindi = json.optString("explanation_hindi", ""),
            redFlags = redFlags
        )
    }
}

