package com.jarves.hands

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.CompletableFuture

class HandsAccessibilityService : AccessibilityService() {
    private var receiverRegistered = false

    private val requestReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_DUMP_REQUEST -> {
                    sendBroadcast(
                        Intent(ACTION_DUMP_RESULT)
                            .setPackage(packageName)
                            .putExtra(EXTRA_TREE, dumpTree())
                    )
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter(ACTION_DUMP_REQUEST)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(requestReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(requestReceiver, filter)
        }
        receiverRegistered = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        unregisterRequestReceiver()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        unregisterRequestReceiver()
        super.onDestroy()
    }

    fun dumpTree(): String {
        val root = rootInActiveWindow
            ?: return "No active window is available."
        val rows = mutableListOf<String>()
        appendTreeRows(root, rows)
        return rows.takeIf { it.isNotEmpty() }?.joinToString("\n")
            ?: "No clickable, editable, or scrollable nodes found."
    }

    fun tap(nodeNumber: Int): Boolean = withNode(nodeNumber) { node ->
        var target: AccessibilityNodeInfo? = node
        while (target != null) {
            if (target.isClickable) {
                return@withNode target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            target = target.parent
        }
        false
    }

    fun longPress(nodeNumber: Int): Boolean = withNode(nodeNumber) { node ->
        node.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
    }

    fun type(nodeNumber: Int, text: String): Boolean = withNode(nodeNumber) { node ->
        if (!node.isEditable) {
            false
        } else {
            val arguments = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    text
                )
            }
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
        }
    }

    fun swipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long = 350L
    ): Boolean {
        if (durationMs !in 1L..10_000L) return false
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun back(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun home(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun recents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    fun captureScreenshot(): CompletableFuture<Bitmap> {
        val result = CompletableFuture<Bitmap>()
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    try {
                        val hardwareBitmap = Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer,
                            screenshot.colorSpace
                        )
                        val bitmap = hardwareBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                        if (bitmap == null) {
                            result.completeExceptionally(
                                IllegalStateException("Could not decode the screenshot.")
                            )
                        } else {
                            result.complete(bitmap)
                        }
                    } catch (error: Exception) {
                        result.completeExceptionally(error)
                    } finally {
                        screenshot.hardwareBuffer.close()
                    }
                }

                override fun onFailure(errorCode: Int) {
                    result.completeExceptionally(
                        IllegalStateException("Screenshot failed with code $errorCode.")
                    )
                }
            }
        )
        return result
    }

    private fun appendTreeRows(node: AccessibilityNodeInfo, rows: MutableList<String>) {
        if (node.isClickable || node.isEditable || node.isScrollable) {
            val number = rows.size + 1
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val flags = buildList {
                if (node.isClickable) add("clickable")
                if (node.isEditable) add("editable")
                if (node.isScrollable) add("scrollable")
            }.joinToString(",")
            rows.add(
                "[$number] id=${node.viewIdResourceName ?: "node-$number"} " +
                    "class=${node.className ?: "unknown"} " +
                    "text=${formatField(node.text)} " +
                    "content-desc=${formatField(node.contentDescription)} " +
                    "bounds=[${bounds.left},${bounds.top}][${bounds.right},${bounds.bottom}] " +
                    "flags=$flags"
            )
        }
        for (index in 0 until node.childCount) {
            node.getChild(index)?.let { appendTreeRows(it, rows) }
        }
    }

    private fun formatField(value: CharSequence?): String {
        val escaped = value?.toString()
            ?.replace("\\", "\\\\")
            ?.replace("\"", "\\\"")
            ?.replace("\n", " ")
            .orEmpty()
        return "\"$escaped\""
    }

    private fun withNode(nodeNumber: Int, action: (AccessibilityNodeInfo) -> Boolean): Boolean {
        if (nodeNumber < 1) return false
        val root = rootInActiveWindow ?: return false
        val count = intArrayOf(0)
        return findAndApply(root, nodeNumber, count, action)
    }

    private fun findAndApply(
        node: AccessibilityNodeInfo,
        nodeNumber: Int,
        count: IntArray,
        action: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        if (node.isClickable || node.isEditable || node.isScrollable) {
            count[0]++
            if (count[0] == nodeNumber) return action(node)
        }
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            if (findAndApply(child, nodeNumber, count, action)) return true
        }
        return false
    }

    private fun unregisterRequestReceiver() {
        if (receiverRegistered) {
            unregisterReceiver(requestReceiver)
            receiverRegistered = false
        }
    }

    companion object {
        const val ACTION_DUMP_REQUEST = "com.jarves.hands.action.DUMP_REQUEST"
        const val ACTION_DUMP_RESULT = "com.jarves.hands.action.DUMP_RESULT"
        const val EXTRA_TREE = "com.jarves.hands.extra.TREE"
    }
}
