package com.example.myapplication

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class ClassificationResult(
    val isScam: Boolean,
    val category: String,
    val confidence: Double,
    val explanationHindi: String,
    val redFlags: List<String>,
    val sender: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

object FraudShieldApi {

    private const val TAG = "FraudShieldApi"
    private const val AZURE_FUNCTION_URL = "https://fraudshield-api.azurewebsites.net/api/classify"
    
    // Mutex ensures only one request is sent to the API at a time,
    // solving the "UserConcurrentRequests" rate limit error.
    private val apiMutex = Mutex()

    suspend fun classify(message: String, source: String, sender: String): ClassificationResult {
        return withContext(Dispatchers.IO) {
            apiMutex.withLock {
                try {
                    val url = URL(AZURE_FUNCTION_URL)
                    val connection = url.openConnection() as HttpURLConnection

                    connection.requestMethod = "POST"
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.setRequestProperty("Accept", "application/json")
                    connection.doOutput = true
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 15_000

                    // Build JSON payload
                    val payload = JSONObject().apply {
                        put("message", message)
                        put("source", source)
                        put("sender", sender)
                    }

                    // Send request
                    OutputStreamWriter(connection.outputStream).use { writer ->
                        writer.write(payload.toString())
                        writer.flush()
                    }

                    // Read response
                    val responseCode = connection.responseCode
                    if (responseCode == HttpURLConnection.HTTP_OK) {
                        val response = connection.inputStream.bufferedReader().use { it.readText() }
                        parseResponse(response, sender, message)
                    } else {
                        val error = connection.errorStream?.bufferedReader()?.use { it.readText() } ?: "Unknown error"
                        Log.e(TAG, "API error $responseCode: $error")
                        // Return a safe "Not a Scam" result on server error
                        defaultResult(sender, message)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Network exception", e)
                    defaultResult(sender, message)
                }
            }
        }
    }

    private fun defaultResult(sender: String, message: String): ClassificationResult {
        return ClassificationResult(
            isScam = false,
            category = "unknown",
            confidence = 0.0,
            explanationHindi = "",
            redFlags = emptyList(),
            sender = sender,
            message = message
        )
    }

    private fun parseResponse(responseJson: String, sender: String, message: String): ClassificationResult {
        val json = JSONObject(responseJson)
        val redFlagsJson = json.optJSONArray("red_flags")
        val redFlags = mutableListOf<String>()
        if (redFlagsJson != null) {
            for (i in 0 until redFlagsJson.length()) {
                redFlags.add(redFlagsJson.getString(i))
            }
        }

        return ClassificationResult(
            isScam = json.optBoolean("is_scam", false),
            category = json.optString("category", "unknown"),
            confidence = json.optDouble("confidence", 0.0),
            explanationHindi = json.optString("explanation_hindi", ""),
            redFlags = redFlags,
            sender = sender,
            message = message
        )
    }
}
