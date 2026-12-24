package com.mysticgameshop.payagent.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.mysticgameshop.payagent.PaymentSmsParser
import com.mysticgameshop.payagent.work.ReceiptUploadWorker

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return
        val sender = messages.firstOrNull()?.originatingAddress.orEmpty()
        val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
        val timestamp = messages.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
        val receipt = PaymentSmsParser.parse(sender, body, timestamp) ?: return
        val data = Data.Builder()
            .putString("provider", receipt.provider)
            .putString("transactionId", receipt.transactionId)
            .putString("amount", receipt.amount)
            .putString("sender", receipt.sender)
            .putLong("receivedAt", receipt.receivedAt)
            .build()
        val request = OneTimeWorkRequestBuilder<ReceiptUploadWorker>().setInputData(data).build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "sms-${receipt.dedupeKey()}", ExistingWorkPolicy.KEEP, request
        )
    }
}
