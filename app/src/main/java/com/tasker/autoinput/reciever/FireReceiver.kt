package com.tasker.autoinput.reciever

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.tasker.autoinput.service.AutoInputAccessibilityService
import org.json.JSONObject

class FireReceiver : BroadcastReceiver() {
    private val TAG = "AutoInputFireRcvr"

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "onReceive: action=${intent.action} extras=${intent.extras}")
        val bundle = intent.getBundleExtra("com.twofortyfouram.locale.intent.extra.BUNDLE")

        if (bundle != null) {
            val action = bundle.getString("action")
            val target = bundle.getString("target")
            val resId = bundle.getString("resId")

            // Persist the command so the accessibility service can pick it up if it's not running yet.
            try {
                val prefs = context.getSharedPreferences("autoinput_pending", Context.MODE_PRIVATE)
                val key = "cmd_" + System.currentTimeMillis()
                val obj = JSONObject()
                action?.let { obj.put("action", it) }
                target?.let { obj.put("target", it) }
                resId?.let { obj.put("resId", it) }
                bundle.getString("startX")?.let { obj.put("startX", it) }
                bundle.getString("startY")?.let { obj.put("startY", it) }
                bundle.getString("endX")?.let { obj.put("endX", it) }
                bundle.getString("endY")?.let { obj.put("endY", it) }
                bundle.getString("direction")?.let { obj.put("direction", it) }
                prefs.edit().putString(key, obj.toString()).apply()
                Log.d(TAG, "persisted pending command key=$key json=${obj}")
            } catch (e: Exception) {
                Log.w(TAG, "failed to persist pending command: ${e.message}")
            }

            val serviceIntent = Intent(AutoInputAccessibilityService.Companion.ACTION_PERFORM_ACTION)
            serviceIntent.putExtra(AutoInputAccessibilityService.Companion.EXTRA_ACTION, action)
            serviceIntent.putExtra(AutoInputAccessibilityService.Companion.EXTRA_TARGET_TEXT, target)
            if (!resId.isNullOrEmpty()) {
                serviceIntent.putExtra(AutoInputAccessibilityService.Companion.EXTRA_TARGET_RES_ID, resId)
            }
            Log.d(TAG, "forwarding to service action=$action target=$target resId=$resId")
            // Send a package-restricted broadcast so the intent is delivered only to receivers
            // in this app: this reaches the dynamically-registered receiver in the accessibility
            // service (when running) and the manifest receiver in this package.
            try {
                serviceIntent.setPackage(context.packageName)
                context.sendBroadcast(serviceIntent)
                Log.d(TAG, "sent package-restricted broadcast ACTION_PERFORM_ACTION to package ${context.packageName}")
            } catch (e: Exception) {
                Log.w(TAG, "failed to send package-restricted broadcast: ${e.message}")
            }
        }
    }
}
