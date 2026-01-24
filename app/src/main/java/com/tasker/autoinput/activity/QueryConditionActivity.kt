package com.tasker.autoinput.activity

import android.annotation.SuppressLint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.util.Log
import com.tasker.autoinput.service.AutoInputAccessibilityService

@SuppressLint("UnprotectedBroadcastReceiver", "MissingReceiverExportedFlag", "NewApi")
class QueryConditionActivity : Activity() {
    private val TAG = "AutoInputQueryAct"

    private var isSatisfied = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AutoInputAccessibilityService.Companion.ACTION_QUERY_RESULT) {
                isSatisfied = intent.getBooleanExtra(AutoInputAccessibilityService.Companion.EXTRA_QUERY_RESULT, false)
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val filter = IntentFilter(AutoInputAccessibilityService.Companion.ACTION_QUERY_RESULT)
        // Use the 3-arg overload with RECEIVER_NOT_EXPORTED to satisfy modern Android lint and security requirements.
        registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)

        val queryIntent = Intent(AutoInputAccessibilityService.Companion.ACTION_QUERY)
        intent.getStringExtra("text")?.let { queryIntent.putExtra(AutoInputAccessibilityService.Companion.EXTRA_QUERY_TEXT, it) }
        intent.getStringExtra("resId")?.let { queryIntent.putExtra(AutoInputAccessibilityService.Companion.EXTRA_QUERY_RES_ID, it) }
        Log.d(TAG, "sending ACTION_QUERY with extras=${queryIntent.extras}")
        sendBroadcast(queryIntent)
    }

    override fun finish() {
        val result = if (isSatisfied) 16 else 17 // RESULT_CONDITION_SATISFIED or RESULT_CONDITION_UNSATISFIED
        setResult(result)
        super.finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(receiver)
    }
}
