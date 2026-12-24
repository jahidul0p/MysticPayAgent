package com.mysticgameshop.payagent

import java.math.BigDecimal
import java.util.Locale

data class PaymentSms(
    val provider: String,
    val transactionId: String,
    val amount: String,
    val sender: String,
    val receivedAt: Long
) {
    fun dedupeKey() = "$provider:$transactionId"
}

object PaymentSmsParser {
    private val trxRegex = Regex(
        "(?i)(?:trx\\s*id|trxid|txn\\s*id|txnid|transaction\\s*id|trans\\s*id)\\s*[:#\\-]?\\s*([A-Z0-9]{6,32})"
    )
    private val amountRegex = Regex("(?i)(?:tk\\.?|bdt|৳)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val incomingRegex = Regex("(?i)(received|cash\\s*in|payment\\s*received|credited|money\\s*received|you\\s*got|পেয়েছেন|পেয়েছেন|জমা হয়েছে|জমা হয়েছে)")
    private val outgoingRegex = Regex("(?i)(sent\\s*to|cash\\s*out|withdraw|payment\\s*to|send\\s*money|paid\\s*to|উত্তোলন|পাঠিয়েছেন|পাঠিয়েছেন)")

    fun parse(sender: String?, body: String?, receivedAt: Long): PaymentSms? {
        val text = body?.trim().orEmpty()
        if (text.isEmpty() || text.length > 5000) return null
        if (outgoingRegex.containsMatchIn(text)) return null
        if (!incomingRegex.containsMatchIn(text)) return null

        val trx = trxRegex.find(text)?.groupValues?.getOrNull(1)?.uppercase(Locale.US) ?: return null
        val amountRaw = amountRegex.find(text)?.groupValues?.getOrNull(1) ?: return null
        val amount = try { BigDecimal(amountRaw.replace(",", "")).setScale(2).toPlainString() } catch (_: Exception) { return null }
        val source = (sender.orEmpty() + " " + text.take(500)).lowercase(Locale.ROOT)
        val provider = when {
            "bkash" in source || "বিকাশ" in source -> "bkash"
            "nagad" in source || "নগদ" in source -> "nagad"
            "rocket" in source || "dutch-bangla" in source || "ডাচ বাংলা" in source -> "rocket"
            "upay" in source || "উপায়" in source || "উপায়" in source -> "upay"
            else -> return null
        }
        return PaymentSms(provider, trx, amount, sender.orEmpty().take(64), receivedAt)
    }
}
