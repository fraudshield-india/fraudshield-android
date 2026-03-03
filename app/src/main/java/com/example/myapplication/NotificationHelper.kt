package com.example.myapplication

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat

object NotificationHelper {

    private const val CHANNEL_ID = "fraudshield_alerts"
    private const val CHANNEL_NAME = "Scam Alerts"
    private const val CHANNEL_DESC = "Notifications for detected SMS scams"
    private var notificationId = 1000

    fun showScamAlert(
        context: Context,
        sender: String,
        category: String,
        confidence: Double,
        explanationHindi: String
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create notification channel (required for API 26+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val categoryLabel = category.replace("_", " ").uppercase()
        val confidencePct = (confidence * 100).toInt()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("⚠️ SCAM ALERT from $sender")
            .setContentText("$categoryLabel ($confidencePct% confidence)")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(
                        "$categoryLabel - $confidencePct% Confidence\n\n" +
                                "$explanationHindi\n\n" +
                                "DO NOT approve any payment.\n" +
                                "Report: cybercrime.gov.in | Call: 1930"
                    )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notificationId++, notification)
    }
}
