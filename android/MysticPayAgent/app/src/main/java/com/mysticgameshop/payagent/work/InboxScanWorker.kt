package com.mysticgameshop.payagent.work

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.mysticgameshop.payagent.AgentConfig
import com.mysticgameshop.payagent.PaymentSmsParser
import com.mysticgameshop.payagent.ReceiptUploader

class InboxScanWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        if (ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) {
            return Result.failure()
        }
        // Backfill only recent inbox items; never bulk-upload an old message history.
        val since = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        val uri = Telephony.Sms.Inbox.CONTENT_URI.buildUpon().appendQueryParameter("limit", "500").build()
        val projection = arrayOf(Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
        try {
            applicationContext.contentResolver.query(
                uri, projection, "${Telephony.Sms.DATE} >= ?", arrayOf(since.toString()), "date DESC"
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndex(Telephony.Sms._ID)
                val addressIndex = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIndex = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIndex = cursor.getColumnIndex(Telephony.Sms.DATE)
                var processed = 0
                while (cursor.moveToNext() && processed < 500) {
                    val id = if (idIndex >= 0) cursor.getString(idIndex) else ""
                    val sender = if (addressIndex >= 0) cursor.getString(addressIndex).orEmpty() else ""
                    val body = if (bodyIndex >= 0) cursor.getString(bodyIndex).orEmpty() else ""
                    val date = if (dateIndex >= 0) cursor.getLong(dateIndex) else 0L
                    val receipt = PaymentSmsParser.parse(sender, body, date) ?: continue
                    if (AgentConfig.isSeen(applicationContext, receipt.dedupeKey())) continue
                    val response = ReceiptUploader.upload(applicationContext, receipt)
                    if (!response.ok) {
                        if (response.retryable) return Result.retry()
                        return Result.failure()
                    }
                    AgentConfig.markSeen(applicationContext, receipt.dedupeKey())
                    processed++
                }
            }
            return Result.success()
        } catch (_: SecurityException) {
            return Result.failure()
        } catch (_: Exception) {
            return Result.retry()
        }
    }
}
