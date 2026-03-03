package com.example.myapplication

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.ListenableWorker.Result

class SmsWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val sender = inputData.getString("sender") ?: return Result.failure()
        val message = inputData.getString("message") ?: return Result.failure()

        Log.d("SmsWorker", "Processing message from $sender")

        return try {
            val result = FraudShieldApi.classify(message, "sms", sender)
            
            Log.d("SmsWorker", "Classification for $sender: scam=${result.isScam}")

            if (result.isScam && result.confidence > 0.7) {
                NotificationHelper.showScamAlert(
                    context,
                    sender,
                    result.category,
                    result.confidence,
                    result.explanationHindi
                )
            }

            // Update UI via broadcast
            val updateIntent = Intent("com.fraudshield.SCAN_RESULT").apply {
                putExtra("sender", sender)
                putExtra("message", message)
                putExtra("isScam", result.isScam)
                putExtra("category", result.category)
                putExtra("confidence", result.confidence)
                putExtra("explanationHindi", result.explanationHindi)
                putExtra("timestamp", result.timestamp)
            }
            LocalBroadcastManager.getInstance(context).sendBroadcast(updateIntent)

            Result.success()
        } catch (e: Exception) {
            Log.e("SmsWorker", "Error classifying SMS", e)
            Result.retry()
        }
    }
}
