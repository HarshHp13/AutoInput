package com.tasker.autoinput.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONObject
import kotlin.collections.iterator

@SuppressLint("UnprotectedBroadcastReceiver", "MissingReceiverExportedFlag", "NewApi")
class AutoInputAccessibilityService : AccessibilityService() {
    private val TAG = "AutoInputService"

    private var isCapturing = false
    private var autoDismissDialogs = false

    private val captureReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            Log.d(TAG, "captureReceiver.onReceive: action=${intent.action}")
            when (intent.action) {
                ACTION_START_CAPTURE -> isCapturing = true
                ACTION_STOP_CAPTURE -> isCapturing = false
            }
        }
    }

    private val actionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            Log.d(TAG, "actionReceiver.onReceive: action=${intent.action} extras=${intent.extras}")
            if (intent.action == ACTION_PERFORM_ACTION) {
                handlePerformActionIntent(intent)
            }
        }
    }

    // Centralized handler so we can call it from BroadcastReceiver or pending-queue processor
    private fun handlePerformActionIntent(intent: Intent) {
        val action = intent.getStringExtra(EXTRA_ACTION) ?: return
        val targetResId = intent.getStringExtra(EXTRA_TARGET_RES_ID)
        val targetText = intent.getStringExtra(EXTRA_TARGET_TEXT)

        when (action) {
            "Home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "Back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "Recents" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "Volume Up" -> performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            "Volume Down" -> performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            "Text Input" -> {
                val targetTextValue = intent.getStringExtra(EXTRA_TARGET_TEXT)
                val targetRes = intent.getStringExtra(EXTRA_TARGET_RES_ID)
                if (!targetRes.isNullOrEmpty()) {
                    val rootNode = rootInActiveWindow
                    val node = findNodeByResourceId(rootNode, targetRes)
                    if (node != null && node.isEditable) {
                        val arguments = Bundle()
                        arguments.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, targetTextValue)
                        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
                    }
                } else if (!targetTextValue.isNullOrEmpty()) {
                    performTextInput(targetTextValue)
                }
            }
            "Swipe" -> {
                val startX = intent.getStringExtra("startX")?.toFloatOrNull() ?: 0f
                val startY = intent.getStringExtra("startY")?.toFloatOrNull() ?: 0f
                val endX = intent.getStringExtra("endX")?.toFloatOrNull() ?: 0f
                val endY = intent.getStringExtra("endY")?.toFloatOrNull() ?: 0f
                performSwipe(startX, startY, endX, endY)
            }
            "Scroll" -> {
                val direction = intent.getStringExtra("direction")
                performScroll(direction)
            }
            else -> {
                val rootNode = rootInActiveWindow
                var targetNode: AccessibilityNodeInfo? = null
                if (!targetResId.isNullOrEmpty()) {
                    targetNode = findNodeByResourceId(rootNode, targetResId)
                } else if (!targetText.isNullOrEmpty()) {
                    targetNode = findNodeByText(rootNode, targetText)
                }

                if (targetNode != null) {
                    when (action) {
                        "Tap" -> performTap(targetNode)
                        "Long Tap" -> performLongTap(targetNode)
                        "Click by Text" -> performTap(targetNode)
                    }
                } else {
                    Log.d(TAG, "handlePerformActionIntent: target node not found for action=$action text=$targetText resId=$targetResId")
                }
            }
        }
    }

    private val queryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == ACTION_QUERY) {
                val text = intent.getStringExtra(EXTRA_QUERY_TEXT)
                val resId = intent.getStringExtra(EXTRA_QUERY_RES_ID)
                val rootNode = rootInActiveWindow
                val foundNode = when {
                    !resId.isNullOrEmpty() -> findNodeByResourceId(rootNode, resId)
                    !text.isNullOrEmpty() -> findNodeByText(rootNode, text)
                    else -> null
                }
                val resultIntent = Intent(ACTION_QUERY_RESULT)
                resultIntent.putExtra(EXTRA_QUERY_RESULT, foundNode != null)
                sendBroadcast(resultIntent)
            }
        }
    }

    private val settingsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == ACTION_UPDATE_SETTINGS) {
                autoDismissDialogs = intent.getBooleanExtra(EXTRA_AUTO_DISMISS_DIALOGS, false)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "onServiceConnected: accessibility service connected")

        val captureFilter = IntentFilter().apply {
            addAction(ACTION_START_CAPTURE)
            addAction(ACTION_STOP_CAPTURE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(captureReceiver, captureFilter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(captureReceiver, captureFilter)
        }

        val actionFilter = IntentFilter(ACTION_PERFORM_ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(actionReceiver, actionFilter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(actionReceiver, actionFilter)
        }

        val queryFilter = IntentFilter(ACTION_QUERY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(queryReceiver, queryFilter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(queryReceiver, queryFilter)
        }

        val settingsFilter = IntentFilter(ACTION_UPDATE_SETTINGS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(settingsReceiver, settingsFilter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(settingsReceiver, settingsFilter)
        }

        // After receivers are registered, drain any pending commands that arrived before the
        // accessibility service was connected.
        drainPendingCommands()
    }

    private fun drainPendingCommands() {
        try {
            val prefs = getSharedPreferences("autoinput_pending", MODE_PRIVATE)
            val all = prefs.all
            if (all.isEmpty()) return
            Log.d(TAG, "drainPendingCommands: found ${all.size} pending entries")
            val editor = prefs.edit()
            for ((key, value) in all) {
                val json = value as? String ?: continue
                try {
                    val obj = JSONObject(json)
                    val action = obj.optString("action", null) ?: continue
                    val intent = Intent(ACTION_PERFORM_ACTION)
                    intent.putExtra(EXTRA_ACTION, action)
                    obj.optString("target")?.let { intent.putExtra(EXTRA_TARGET_TEXT, it) }
                    obj.optString("resId")?.let { intent.putExtra(EXTRA_TARGET_RES_ID, it) }
                    obj.optString("startX")?.let { intent.putExtra("startX", it) }
                    obj.optString("startY")?.let { intent.putExtra("startY", it) }
                    obj.optString("endX")?.let { intent.putExtra("endX", it) }
                    obj.optString("endY")?.let { intent.putExtra("endY", it) }
                    obj.optString("direction")?.let { intent.putExtra("direction", it) }

                    Log.d(TAG, "drainPendingCommands: processing key=$key action=$action extras=${intent.extras}")
                    handlePerformActionIntent(intent)
                } catch (e: Exception) {
                    Log.w(TAG, "drainPendingCommands: failed to parse key=$key json=${e.message}")
                }
                editor.remove(key)
            }
            editor.apply()
        } catch (e: Exception) {
            Log.w(TAG, "drainPendingCommands: exception ${e.message}")
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (autoDismissDialogs && event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val source = event.source
            if (source != null && source.className == "android.app.AlertDialog") {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
        }

        if (isCapturing && event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            val source = event.source
            if (source != null) {
                val text = getTextFromNode(source)
                if (text.isNotEmpty()) {
                    sendTextBackToActivity(text)
                    isCapturing = false
                }
            }
        }
    }

    private fun findNodeByText(rootNode: AccessibilityNodeInfo?, text: String): AccessibilityNodeInfo? {
        if (rootNode == null) return null

        // Try direct API search first (exact text match / partial depending on platform).
        try {
            val nodes = rootNode.findAccessibilityNodeInfosByText(text)
            if (!nodes.isNullOrEmpty()) {
                Log.d(TAG, "findNodeByText: found via findAccessibilityNodeInfosByText for '$text'")
                return nodes.firstOrNull()
            }
        } catch (e: Exception) {
            Log.w(TAG, "findNodeByText: exception during direct text search: ${e.message}")
        }

        // Fallback DFS: check node.text, node.contentDescription, and viewIdResourceName for contains (case-insensitive).
        val needle = text.lowercase()

        fun dfs(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) return null

            try {
                val nodeText = node.text?.toString()?.lowercase()
                if (!nodeText.isNullOrEmpty() && nodeText.contains(needle)) return node

                val desc = node.contentDescription?.toString()?.lowercase()
                if (!desc.isNullOrEmpty() && desc.contains(needle)) return node

                val viewId = try { node.viewIdResourceName?.lowercase() } catch (t: Throwable) { null }
                if (!viewId.isNullOrEmpty() && viewId.contains(needle)) return node
            } catch (t: Throwable) {
                // ignore per-node exceptions
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val found = dfs(child)
                if (found != null) return found
            }

            return null
        }

        val found = try { dfs(rootNode) } catch (e: Exception) { Log.w(TAG, "findNodeByText: dfs exception: ${e.message}"); null }
        if (found != null) Log.d(TAG, "findNodeByText: found via DFS fallback for '$text'")
        else Log.d(TAG, "findNodeByText: no node found for '$text' (including fallback)")
        return found
    }

    private fun findNodeByResourceId(rootNode: AccessibilityNodeInfo?, resId: String): AccessibilityNodeInfo? {
        if (rootNode == null) return null
        return try {
            // findAccessibilityNodeInfosByViewId expects the full resource name: "com.package:id/view_id"
            val nodes = rootNode.findAccessibilityNodeInfosByViewId(resId)
            val node = nodes.firstOrNull()
            if (node == null) Log.d(TAG, "findNodeByResourceId: no node found for $resId")
            else Log.d(TAG, "findNodeByResourceId: found node for $resId, bounds=${Rect().also{node.getBoundsInScreen(it)}}")
            node
        } catch (e: Exception) {
            Log.w(TAG, "findNodeByResourceId: exception for $resId: ${e.message}")
            null
        }
    }

    private fun findScrollableNode(rootNode: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (rootNode == null) return null
        if (rootNode.isScrollable) return rootNode

        for (i in 0 until rootNode.childCount) {
            val child = rootNode.getChild(i) ?: continue
            val scrollableChild = findScrollableNode(child)
            if (scrollableChild != null) return scrollableChild
        }

        return null
    }

    // Find nearest clickable ancestor (including the node itself)
    private fun findClickableAncestor(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        var current = node
        while (current != null) {
            if (current.isClickable) return current
            current = current.parent
        }
        return null
    }

    // Fallback: perform a gesture click at the center of the node's bounds on screen
    private fun performClickViaGesture(node: AccessibilityNodeInfo): Boolean {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() <= 0 || rect.height() <= 0) return false

        val cx = rect.exactCenterX()
        val cy = rect.exactCenterY()
        Log.d(TAG, "performClickViaGesture: attempting gesture at ($cx,$cy) bounds=$rect")
        val path = Path().apply { moveTo(cx, cy) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 50))
            .build()
        dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                Log.d(TAG, "performClickViaGesture: gesture completed")
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                Log.d(TAG, "performClickViaGesture: gesture cancelled")
            }
        }, null)

        // We can't synchronously know success, but return true to indicate gesture was attempted
        return true
    }

    private fun performTap(node: AccessibilityNodeInfo) {
        // Prefer clicking the nearest clickable ancestor
        val clickable = findClickableAncestor(node) ?: node
        Log.d(TAG, "performTap: trying clickable ancestor? ${clickable == node} bounds=${Rect().also{node.getBoundsInScreen(it)}}")
        var clicked = false
        // try a few times in case the first click doesn't register
        for (i in 0..2) {
            try {
                clicked = clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Log.d(TAG, "performTap: try #$i clicked=$clicked")
                if (clicked) break
            } catch (e: Exception) {
                Log.w(TAG, "performTap: exception on try #$i: ${e.message}")
                // ignore and retry
            }
        }
        if (!clicked) {
            Log.d(TAG, "performTap: falling back to gesture click")
            // fallback to gesture at node bounds
            performClickViaGesture(node)
        }
    }

    private fun performLongTap(node: AccessibilityNodeInfo) {
        val clickable = findClickableAncestor(node) ?: node
        val longClicked = clickable.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
        if (!longClicked) {
            // Long press via gesture: longer duration
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.width() > 0 && rect.height() > 0) {
                val cx = rect.exactCenterX()
                val cy = rect.exactCenterY()
                val path = Path().apply { moveTo(cx, cy) }
                val gesture = GestureDescription.Builder()
                    .addStroke(GestureDescription.StrokeDescription(path, 0, 600))
                    .build()
                dispatchGesture(gesture, null, null)
            }
        }
    }

    private fun performTextInput(text: String) {
        val rootNode = rootInActiveWindow ?: return
        val focusedInput = rootNode.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)

        if (focusedInput != null && focusedInput.isEditable) {
            val arguments = Bundle()
            arguments.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            focusedInput.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
        }
    }

    private fun performSwipe(x1: Float, y1: Float, x2: Float, y2: Float) {
        Log.d(TAG, "performSwipe: from ($x1, $y1) to ($x2, $y2)")
        val path = Path()
        path.moveTo(x1, y1)
        path.lineTo(x2, y2)
        val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 100)).build()
        dispatchGesture(gesture, null, null)
    }

    private fun performScroll(direction: String?) {
        val rootNode = rootInActiveWindow ?: return
        val scrollableNode = findScrollableNode(rootNode)

        if (scrollableNode != null) {
            val scrollAction = if (direction == "Backward") {
                AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD
            } else {
                AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD
            }
            scrollableNode.performAction(scrollAction.id)
        }
    }

    private fun getTextFromNode(node: AccessibilityNodeInfo): String {
        return node.text?.toString() ?: ""
    }

    private fun sendTextBackToActivity(text: String) {
        val intent = Intent(ACTION_TEXT_CAPTURED)
        intent.putExtra(EXTRA_CAPTURED_TEXT, text)
        sendBroadcast(intent)
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        unregisterReceiver(captureReceiver)
        unregisterReceiver(actionReceiver)
        unregisterReceiver(queryReceiver)
        unregisterReceiver(settingsReceiver)
        return super.onUnbind(intent)
    }

    companion object {
        const val ACTION_START_CAPTURE = "com.tasker.autoinput.ACTION_START_CAPTURE"
        const val ACTION_STOP_CAPTURE = "com.tasker.autoinput.ACTION_STOP_CAPTURE"
        const val ACTION_TEXT_CAPTURED = "com.tasker.autoinput.ACTION_TEXT_CAPTURED"
        const val EXTRA_CAPTURED_TEXT = "com.tasker.autoinput.EXTRA_CAPTURED_TEXT"
        const val ACTION_PERFORM_ACTION = "com.tasker.autoinput.ACTION_PERFORM_ACTION"
        const val ACTION_QUERY = "com.tasker.autoinput.ACTION_QUERY"
        const val ACTION_QUERY_RESULT = "com.tasker.autoinput.ACTION_QUERY_RESULT"
        const val EXTRA_QUERY_TEXT = "com.tasker.autoinput.EXTRA_QUERY_TEXT"
        const val EXTRA_QUERY_RESULT = "com.tasker.autoinput.EXTRA_QUERY_RESULT"
        const val ACTION_UPDATE_SETTINGS = "com.tasker.autoinput.ACTION_UPDATE_SETTINGS"
        const val EXTRA_AUTO_DISMISS_DIALOGS = "com.tasker.autoinput.EXTRA_AUTO_DISMISS_DIALOGS"
        const val EXTRA_ACTION = "com.tasker.autoinput.EXTRA_ACTION"
        const val EXTRA_TARGET_TEXT = "com.tasker.autoinput.EXTRA_TARGET_TEXT"
        const val EXTRA_TARGET_RES_ID = "com.tasker.autoinput.EXTRA_TARGET_RES_ID"
        const val EXTRA_QUERY_RES_ID = "com.tasker.autoinput.EXTRA_QUERY_RES_ID"
    }
}
