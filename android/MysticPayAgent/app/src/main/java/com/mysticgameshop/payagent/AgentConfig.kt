package com.mysticgameshop.payagent

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object AgentConfig {
    private const val PREFS = "mystic_pay_agent_secure"
    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        PREFS,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun backendUrl(context: Context): String = prefs(context).getString("backend_url", "") ?: ""
    fun token(context: Context): String = prefs(context).getString("agent_token", "") ?: ""
    fun deviceId(context: Context): String {
        val p = prefs(context)
        var id = p.getString("device_id", null)
        if (id.isNullOrBlank()) {
            id = java.util.UUID.randomUUID().toString()
            p.edit().putString("device_id", id).apply()
        }
        return id
    }
    fun save(context: Context, backendUrl: String, token: String) {
        prefs(context).edit()
            .putString("backend_url", backendUrl.trim().trimEnd('/'))
            .putString("agent_token", token.trim())
            .apply()
    }

    fun isSeen(context: Context, key: String): Boolean {
        return prefs(context).getStringSet("seen_receipts", emptySet())?.contains(key) == true
    }

    fun markSeen(context: Context, key: String) {
        val p = prefs(context)
        val seen = p.getStringSet("seen_receipts", emptySet())?.toMutableSet() ?: mutableSetOf()
        seen.add(key)
        while (seen.size > 300) seen.remove(seen.first())
        p.edit().putStringSet("seen_receipts", seen).apply()
    }
}
