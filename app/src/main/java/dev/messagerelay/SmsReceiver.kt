package dev.messagerelay

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) return
        val settings = RelayStore.settings(context)
        if (!settings.enabled) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (parts.isEmpty()) return
        val original = parts.joinToString("") { it.messageBody.orEmpty() }
        if (!TransactionFilter.accepts(original)) return
        try {
            Endpoint.parse(settings.endpoint, settings.allowHttp)
            val first = parts.first()
            RelayStore.add(context, RelayStore.smsItem(settings, original, first.originatingAddress.orEmpty(), first.timestampMillis))
            if (!Scheduler.schedule(context)) RelayStore.status(context, "پیام ذخیره شد؛ زمان‌بندی ناموفق بود.")
        } catch (_: Exception) {
            RelayStore.status(context, "ذخیره یا زمان‌بندی پیام تراکنشی ناموفق بود.")
        }
    }
}
