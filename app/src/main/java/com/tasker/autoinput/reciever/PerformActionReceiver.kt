package com.tasker.autoinput.reciever

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.provider.Settings
import androidx.core.content.edit

import org.json.JSONObject
import android.os.Bundle
import com.tasker.autoinput.service.AutoInputAccessibilityService

private const val FORWARD_MARKER = "com.tasker.autoinput.EXTRA_FORWARDED"

// Only copy a whitelist of safe extras from incoming intents to avoid using an external sanitizer API.
private fun sanitizeIntentLocal(intent: Intent): Intent {
    val out = Intent(intent.action)
    val b = Bundle()
    intent.getStringExtra(AutoInputAccessibilityService.Companion.EXTRA_ACTION)?.let { b.putString(
        AutoInputAccessibilityService.Companion.EXTRA_ACTION, it) }
    intent.getStringExtra(AutoInputAccessibilityService.Companion.EXTRA_TARGET_TEXT)?.let { b.putString(
        AutoInputAccessibilityService.Companion.EXTRA_TARGET_TEXT, it) }
    intent.getStringExtra(AutoInputAccessibilityService.Companion.EXTRA_TARGET_RES_ID)?.let { b.putString(
        AutoInputAccessibilityService.Companion.EXTRA_TARGET_RES_ID, it) }
    intent.getStringExtra("startX")?.let { b.putString("startX", it) }
    intent.getStringExtra("startY")?.let { b.putString("startY", it) }
    intent.getStringExtra("endX")?.let { b.putString("endX", it) }
    intent.getStringExtra("endY")?.let { b.putString("endY", it) }
    intent.getStringExtra("direction")?.let { b.putString("direction", it) }
    if (intent.getBooleanExtra(FORWARD_MARKER, false)) b.putBoolean(FORWARD_MARKER, true)
    out.putExtras(b)
    return out
}

@SuppressLint("UnprotectedBroadcastReceiver")
class PerformActionReceiver : BroadcastReceiver() {
    private val TAG = "AutoInputPerformRcvr"
    companion object {
        @Volatile
        private var lastInMemoryFingerprint: String? = null
        @Volatile
        private var lastInMemoryTime: Long = 0L
    }

    override fun onReceive(context: Context, intent: Intent) {
        // Sanitize incoming intent (lint: untrusted input) before using it.
        val safeIntent = try {
            sanitizeIntentLocal(intent)
        } catch (_: Throwable) {
            intent
        }
        Log.d(TAG, "onReceive: action=${safeIntent.action} extras=${safeIntent.extras}")
        if (safeIntent.action != AutoInputAccessibilityService.Companion.ACTION_PERFORM_ACTION) return

        val action = safeIntent.getStringExtra(AutoInputAccessibilityService.Companion.EXTRA_ACTION)
        val target = safeIntent.getStringExtra(AutoInputAccessibilityService.Companion.EXTRA_TARGET_TEXT)
        val resId = safeIntent.getStringExtra(AutoInputAccessibilityService.Companion.EXTRA_TARGET_RES_ID)
        val startX = safeIntent.getStringExtra("startX")
        val startY = safeIntent.getStringExtra("startY")
        val endX = safeIntent.getStringExtra("endX")
        val endY = safeIntent.getStringExtra("endY")
        val direction = safeIntent.getStringExtra("direction")

        try {
            val prefs = context.getSharedPreferences("autoinput_pending", Context.MODE_PRIVATE)
            val fingerprint = listOf(action, target, resId, startX, startY, endX, endY, direction).joinToString("|")
            val now = System.currentTimeMillis()

            // Fast in-memory dedupe to avoid races when many broadcasts arrive in quick succession.
            val lastFp = lastInMemoryFingerprint
            val lastT = lastInMemoryTime
            if (fingerprint == lastFp && now - lastT < 1000L) {
                Log.d(TAG, "duplicate command ignored (in-memory, within 1s)")
            } else {
                // Persist the command (one write) and update both in-memory and prefs markers.
                val key = "cmd_" + now
                val obj = JSONObject()
                action?.let { obj.put("action", it) }
                target?.let { obj.put("target", it) }
                resId?.let { obj.put("resId", it) }
                startX?.let { obj.put("startX", it) }
                startY?.let { obj.put("startY", it) }
                endX?.let { obj.put("endX", it) }
                endY?.let { obj.put("endY", it) }
                direction?.let { obj.put("direction", it) }

                prefs.edit {
                    putString(key, obj.toString())
                    putString("last_persist_fingerprint", fingerprint)
                    putLong("last_persist_time", now)
                }
                lastInMemoryFingerprint = fingerprint
                lastInMemoryTime = now
                Log.d(TAG, "persisted pending command key=$key json=${obj}")
            }
        } catch (e: Exception) {
            Log.w(TAG, "failed to persist pending command: ${e.message}")
        }

        // Only forward to dynamic receivers if the accessibility service is enabled.
        // This prevents a feedback loop where incoming broadcasts persist and then get
        // forwarded repeatedly while the service is offline.
        val enabled = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        } catch (_: Throwable) { null }
        val isAccessibilityEnabled = enabled != null && enabled.contains(context.packageName)
        if (!isAccessibilityEnabled) {
            Log.d(TAG, "accessibility service not enabled; skipping forward to dynamic receivers")
        } else if (!safeIntent.getBooleanExtra(FORWARD_MARKER, false)) {
            val forwarded = Intent(safeIntent).apply { putExtra(FORWARD_MARKER, true) }
            Log.d(TAG, "forwarding ACTION_PERFORM_ACTION to app receivers extras=${forwarded.extras}")
            context.sendBroadcast(forwarded)
        } else {
            Log.d(TAG, "not forwarding ACTION_PERFORM_ACTION (marked forwarded)")
        }

        // If accessibility service isn't enabled, prompt the user to enable it so the service
        // can process the pending commands. Rate-limit opening the settings (10s).
        try {
            val prefs = context.getSharedPreferences("autoinput_pending", Context.MODE_PRIVATE)
            val lastSettingsOpen = prefs.getLong("last_settings_open_time", 0L)
            val now = System.currentTimeMillis()
            val enabledList = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            if (enabledList == null || !enabledList.contains(context.packageName)) {
                if (now - lastSettingsOpen > 10_000L) {
                    Log.d(TAG, "accessibility service not enabled; launching Accessibility Settings")
                    val settingsIntent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                    prefs.edit { putLong("last_settings_open_time", now) }
                } else {
                    Log.d(TAG, "accessibility settings already opened recently; skipping UI launch")
                }
            } else {
                Log.d(TAG, "accessibility service appears enabled: $enabledList")
            }
        } catch (e: Exception) {
            Log.w(TAG, "failed to check/launch accessibility settings: ${e.message}")
        }
    }
}
