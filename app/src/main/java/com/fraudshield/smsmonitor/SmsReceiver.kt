package com.fraudshield.smsmonitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsMessage
import android.util.Log
import com.example.myapplication.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "android.provider.Telephony.SMS_RECEIVED") return

        val bundle = intent.extras ?: return
        val pdus = bundle["pdus"] as? Array<*> ?: return
        val format = bundle.getString("format") ?: "3gpp"

        val messages = pdus.mapNotNull { pdu ->
            SmsMessage.createFromPdu(pdu as ByteArray, format)
        }

        val sender = messages.firstOrNull()
            ?.originatingAddress ?: "unknown"
        val body = messages.joinToString("") { it.messageBody }

        if (body.isBlank()) return

        Log.d("FraudShield", "SMS from $sender: $body")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val result = FraudShieldApi.analyze(
                    message = body,
                    source = "sms",
                    sender = sender
                )
                if (result.isScam) {
                    NotificationHelper.showScamAlert(
                        context = context,
                        sender = sender,
                        category = result.category,
                        confidence = result.confidence,
                        explanationHindi = result.explanationHindi
                    )
                }
                Log.d(
                    "FraudShield",
                    "Result: ${result.category} (${result.confidence})"
                )
            } catch (e: Exception) {
                Log.e("FraudShield", "API error: ${e.message}")
            }
        }
    }
}
