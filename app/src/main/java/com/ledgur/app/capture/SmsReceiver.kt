package com.ledgur.app.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.ledgur.app.LedgurApp
import kotlinx.coroutines.launch

/**
 * Incoming SMS. Only texts whose sender or wording matches one of your cards' keywords
 * (e.g. "HSBC", "BofA", "汇丰") are kept; personal messages are ignored and never stored.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (parts.isEmpty()) return

        val first = parts[0]
        val sender = first.displayOriginatingAddress ?: first.originatingAddress ?: ""
        val body = parts.joinToString("") { it.displayMessageBody ?: it.messageBody ?: "" }
        val ts = if (first.timestampMillis > 0) first.timestampMillis else System.currentTimeMillis()

        val app = context.applicationContext as LedgurApp
        val pending = goAsync()
        app.appScope.launch {
            try {
                app.ingest.onSms(sender, body, ts)
            } finally {
                pending.finish()
            }
        }
    }
}
