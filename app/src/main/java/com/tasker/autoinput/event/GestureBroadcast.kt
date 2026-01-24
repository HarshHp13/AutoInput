package com.tasker.autoinput.event

import android.content.Context
import android.util.Log

object GestureBroadcast {
    fun sendToTasker(context: Context, gesture: String) {
        Log.d("GestureTasker", "Broadcasting gesture to Tasker: $gesture")
        GestureEventRunner.sendGesture(context, gesture)
    }
}
