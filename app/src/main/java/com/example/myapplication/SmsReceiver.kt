package com.example.myapplication

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)

            for (message in messages) {
                val sender = message.originatingAddress ?: "Unknown"
                val body = message.messageBody ?: continue

                Log.d("SmsReceiver", "Received SMS from $sender: $body")

                // Send to Azure API in background coroutine
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val result = FraudShieldApi.classify(body, "sms", sender)
                        Log.d("SmsReceiver", "Classification result: isScam=${result.isScam}, confidence=${result.confidence}")

                        // Requirement: If is_scam is true and confidence > 0.7, show notification
                        if (result.isScam && result.confidence > 0.7) {
                            NotificationHelper.showScamAlert(
                                context,
                                sender,
                                result.category,
                                result.confidence,
                                result.explanationHindi
                            )
                        }
                    } catch (e: Exception) {
                        Log.e("SmsReceiver", "Error during classification", e)
                    }
                }
            }
        }
    }
}