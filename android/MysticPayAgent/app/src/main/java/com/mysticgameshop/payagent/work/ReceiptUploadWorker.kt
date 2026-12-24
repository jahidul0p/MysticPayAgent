package com.mysticgameshop.payagent.work

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.mysticgameshop.payagent.AgentConfig
import com.mysticgameshop.payagent.PaymentSms
import com.mysticgameshop.payagent.ReceiptUploader

class ReceiptUploadWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val receipt = PaymentSms(
            provider = inputData.getString("provider") ?: return Result.failure(),
            transactionId = inputData.getString("transactionId") ?: return Result.failure(),
            amount = inputData.getString("amount") ?: return Result.failure(),
            sender = inputData.getString("sender").orEmpty(),
            receivedAt = inputData.getLong("receivedAt", 0L)
        )
        val response = ReceiptUploader.upload(applicationContext, receipt)
        if (response.ok) {
            AgentConfig.markSeen(applicationContext, receipt.dedupeKey())
            return Result.success()
        }
        return if (response.retryable && runAttemptCount < 5) Result.retry() else Result.failure()
    }
}
