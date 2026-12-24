package com.mysticgameshop.payagent

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.mysticgameshop.payagent.work.AgentWork

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var backendField: EditText
    private lateinit var tokenField: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AgentWork.scheduleInboxScan(this)
        render()
        refreshStatus()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun render() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(7, 11, 21)) }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(28))
        }
        scroll.addView(column)
        setContentView(scroll)

        val title = TextView(this).apply {
            text = "MYSTIC PAY AGENT"
            textSize = 23f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        column.addView(title)
        val subtitle = TextView(this).apply {
            text = "Private Android payment SMS verifier"
            textSize = 13f
            setTextColor(Color.rgb(151, 169, 190))
            setPadding(0, dp(5), 0, dp(20))
        }
        column.addView(subtitle)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(Color.rgb(17, 27, 45))
        }
        column.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        status = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.rgb(128, 224, 244))
            setPadding(0, 0, 0, dp(14))
        }
        card.addView(status)
        addLabel(card, "Backend HTTPS URL")
        backendField = EditText(this).apply {
            hint = "https://your-public-backend.example"
            setSingleLine(true)
            textSize = 13f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(112, 130, 153))
            setBackgroundColor(Color.rgb(8, 15, 28))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setText(AgentConfig.backendUrl(this@MainActivity))
        }
        card.addView(backendField, fieldParams())

        addLabel(card, "Private Agent Token")
        tokenField = EditText(this).apply {
            hint = "Paste MYSTIC_PAY_AGENT_TOKEN"
            setSingleLine(true)
            textSize = 13f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(112, 130, 153))
            setBackgroundColor(Color.rgb(8, 15, 28))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(AgentConfig.token(this@MainActivity))
        }
        card.addView(tokenField, fieldParams())

        addButton(card, "SAVE & CONNECT") {
            val url = backendField.text.toString().trim().trimEnd('/')
            val token = tokenField.text.toString().trim()
            if (!url.startsWith("https://") || token.length < 32) {
                status.text = "Enter an HTTPS backend URL and a token of at least 32 characters."
                return@addButton
            }
            AgentConfig.save(this, url, token)
            AgentWork.scheduleInboxScan(this)
            status.text = "Configuration saved securely on this phone."
        }
        addButton(card, "GRANT SMS PERMISSIONS") {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS),
                SMS_PERMISSION_REQUEST
            )
        }
        addButton(card, "SCAN SMS INBOX NOW") {
            if (hasReadSms()) {
                AgentWork.scanNow(this)
                status.text = "Inbox scan queued. Only matching MFS payment messages are processed."
            } else {
                status.text = "READ_SMS permission is not granted. Tap Grant SMS Permissions."
            }
        }

        val note = TextView(this).apply {
            text = "Privacy: the app filters payment-received SMS locally. It uploads only provider, amount, transaction ID, sender label and timestamp. It never uploads the full SMS body or your entire inbox. Keep this app enabled and exempt it from battery restrictions for more reliable monitoring."
            textSize = 12f
            setTextColor(Color.rgb(146, 161, 181))
            setPadding(0, dp(18), 0, 0)
        }
        column.addView(note)
    }

    private fun addLabel(parent: LinearLayout, value: String) {
        parent.addView(TextView(this).apply {
            text = value
            textSize = 12f
            setTextColor(Color.rgb(190, 207, 226))
            setPadding(0, dp(10), 0, dp(6))
        })
    }

    private fun fieldParams() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply { bottomMargin = dp(8) }

    private fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val button = Button(this).apply {
            text = label
            textSize = 12f
            setTextColor(Color.rgb(4, 28, 39))
            setBackgroundColor(Color.rgb(75, 216, 240))
            setOnClickListener { action() }
        }
        parent.addView(button, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
            topMargin = dp(8)
        })
    }

    private fun hasReadSms() = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
    private fun refreshStatus() {
        val read = hasReadSms()
        val receive = ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        status.text = when {
            read && receive -> "SMS access ready • inbox scan + live SMS receiver enabled"
            !read -> "READ_SMS not granted • install source may restrict this permission"
            else -> "RECEIVE_SMS not granted • inbox scanning remains available"
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == SMS_PERMISSION_REQUEST) {
            refreshStatus()
            if (hasReadSms()) AgentWork.scanNow(this)
        }
    }

    companion object { private const val SMS_PERMISSION_REQUEST = 701 }
}
