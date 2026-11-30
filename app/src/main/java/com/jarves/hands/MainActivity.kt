package com.jarves.hands

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var treeOutput: TextView
    private var receiverRegistered = false

    private val treeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            treeOutput.text = intent.getStringExtra(HandsAccessibilityService.EXTRA_TREE)
                ?: "The service returned an empty tree."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.app_name)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        content.addView(
            TextView(this).apply {
                text = "Stage 1 test: enable Hands accessibility, then inspect this screen."
                textSize = 18f
            },
            matchWidth()
        )
        content.addView(
            Button(this).apply {
                text = "Open accessibility settings"
                setOnClickListener {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            },
            matchWidth()
        )
        content.addView(
            EditText(this).apply {
                hint = "Sample editable node"
                contentDescription = "Sample editable field"
            },
            matchWidth()
        )
        content.addView(
            Button(this).apply {
                text = "Sample clickable node"
                setOnClickListener { treeOutput.text = "Sample button tapped." }
            },
            matchWidth()
        )
        content.addView(
            Button(this).apply {
                text = "Dump accessibility tree"
                setOnClickListener { requestTreeDump() }
            },
            matchWidth()
        )
        treeOutput = TextView(this).apply {
            text = "Tree output will appear here."
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        content.addView(
            ScrollView(this).apply {
                addView(treeOutput)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        setContentView(content)
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(HandsAccessibilityService.ACTION_DUMP_RESULT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(treeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(treeReceiver, filter)
        }
        receiverRegistered = true
    }

    override fun onStop() {
        if (receiverRegistered) {
            unregisterReceiver(treeReceiver)
            receiverRegistered = false
        }
        super.onStop()
    }

    private fun requestTreeDump() {
        if (!isAccessibilityServiceEnabled()) {
            treeOutput.text = "Enable Hands accessibility above, then return and try again."
            return
        }
        treeOutput.text = "Reading active window…"
        sendBroadcast(
            Intent(HandsAccessibilityService.ACTION_DUMP_REQUEST).setPackage(packageName)
        )
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val serviceName = ComponentName(this, HandsAccessibilityService::class.java)
            .flattenToString()
        return enabledServices.split(':').any { it.equals(serviceName, ignoreCase = true) }
    }

    private fun matchWidth() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
