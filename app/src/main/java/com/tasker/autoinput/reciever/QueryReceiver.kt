package com.tasker.autoinput.reciever

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.tasker.autoinput.activity.QueryConditionActivity

class QueryReceiver : BroadcastReceiver() {
    private val TAG = "AutoInputQueryRcvr"
    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "onReceive: action=${intent.action} extras=${intent.extras}")
        val bundle = intent.getBundleExtra("com.twofortyfouram.locale.intent.extra.BUNDLE") ?: return
        val text = bundle.getString("text")
        val resId = bundle.getString("resId")

        val queryIntent = Intent(context, QueryConditionActivity::class.java)
        queryIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (text != null) queryIntent.putExtra("text", text)
        if (resId != null) queryIntent.putExtra("resId", resId)
        Log.d(TAG, "starting QueryConditionActivity with text=$text resId=$resId")
        context.startActivity(queryIntent)
    }
}
