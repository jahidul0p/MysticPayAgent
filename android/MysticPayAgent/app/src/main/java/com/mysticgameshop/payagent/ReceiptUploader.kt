package com.mysticgameshop.payagent

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ReceiptUploader {
    data class Result(val ok: Boolean, val retryable: Boolean, val message: String)

    fun upload(context: Context, receipt: PaymentSms): Result {
        val base = AgentConfig.backendUrl(context).trimEnd('/')
        val token = AgentConfig.token(context)
        if (!base.startsWith("https://") || token.isBlank()) return Result(false, false, "Set HTTPS backend URL and agent token first")

        var connection: HttpURLConnection? = null
        return try {
            val payload = JSONObject().apply {
                put("provider", receipt.provider)
                put("transactionId", receipt.transactionId)
                put("amount", receipt.amount)
                put("sender", receipt.sender)
                put("receivedAt", receipt.receivedAt)
                put("deviceId", AgentConfig.deviceId(context))
            }
            connection = (URL("$base/api/payment/agent/sms-receipt").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("X-Mystic-Agent-Token", token)
            }
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            when {
                code in 200..299 -> Result(true, false, response.take(300))
                code == 401 || code == 400 || code == 409 -> Result(false, false, "Server rejected receipt ($code): ${response.take(180)}")
                code >= 500 || code == 429 -> Result(false, true, "Server temporarily unavailable ($code)")
                else -> Result(false, false, "Unexpected server response ($code)")
            }
        } catch (e: Exception) {
            Result(false, true, e.message ?: "Network error")
        } finally {
            connection?.disconnect()
        }
    }
}
