package com.tasker.autoinput.event.service.getEvent

import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.collections.iterator
import kotlin.math.abs


class GestureDetector(
    private val context: Context
) {
    private val fingers = mutableMapOf<Int, Finger>()
    private val startSnapshot = mutableMapOf<Int, Finger>()
    private var currentSlot = 0

    private var startSlide: Finger? = null
    private var fingerId: Int = -1

    var lastFingerUpdate: Finger? = null

    companion object {
        // Raw touch sensor range from getevent -p
        private const val RAW_X_MAX = 10799f
        private const val RAW_Y_MAX = 24239f

        // Actual screen resolution (adjust to your device)
        private const val SCREEN_WIDTH = 1080f
        private const val SCREEN_HEIGHT = 2400f

        private const val EDGE_THRESHOLD = 60
    }


    fun processLine(line: String): String? {
        if (!line.contains("EV_ABS")) return null

        // Split and clean multiple spaces
        val parts = line.trim().split(Regex("\\s+"))
        if (parts.size < 5) return null

        // Find where "EV_ABS" is to locate following fields safely
        val evIndex = parts.indexOf("EV_ABS")
        if (evIndex == -1 || evIndex + 2 >= parts.size) return null

        val code = parts[evIndex + 1].trim()
        val valueHex = parts[evIndex + 2].trim()
        val value = valueHex.toIntOrNull(16) ?: -1

        when (code) {
            "ABS_MT_SLOT" -> currentSlot = value
            "ABS_MT_TRACKING_ID" -> {
                if (valueHex.lowercase() == "ffffffff") {
                    val end = fingers[currentSlot]?.copy()
                    fingers[currentSlot]?.active = false
                    fingers[currentSlot]?.timestamp = System.currentTimeMillis()
                    if (startSlide != null && end != null) {
                        val startCopy = startSlide!!
                        val endCopy = end.copy()
                        CoroutineScope(Dispatchers.IO).launch {
                            detectSlide(startCopy, endCopy)
                        }
                    }
                    startSlide=null
                } else {
                    fingers[currentSlot] = Finger(active = true)
                    fingers[currentSlot]!!.timestamp = System.currentTimeMillis()
                    if (fingers.values.count { it.active } == 1) {
                        startSlide = fingers[currentSlot]?.copy()
                        fingerId = currentSlot
                    }
                }
            }

            "ABS_MT_POSITION_X" -> {
                fingers[currentSlot]?.x =
                    ((value / RAW_X_MAX) * SCREEN_WIDTH).toInt()
                lastFingerUpdate = fingers[currentSlot]?.copy()
                if (startSlide?.x==0 && fingerId == currentSlot) {
                    // First actual coordinate received for the primary finger
                    startSlide!!.x = fingers[currentSlot]!!.x
                }
            }

            "ABS_MT_POSITION_Y" -> {
                fingers[currentSlot]?.y =
                    ((value / RAW_Y_MAX) * SCREEN_HEIGHT).toInt()
                lastFingerUpdate = fingers[currentSlot]?.copy()
                if (startSlide?.y==0 && fingerId == currentSlot) {
                    // First actual coordinate received for the primary finger
                    startSlide!!.y = fingers[currentSlot]!!.y
                }
            }
        }

        val activeFingerCount = fingers.values.count { it.active && it.x != 0 && it.y != 0 }
        // Snapshot when at least 2 fingers down
        if (startSnapshot.size < activeFingerCount && activeFingerCount >= 2) {
            startSlide = null
            startSnapshot.putAll(fingers.mapValues { it.value.copy() })
        }

        // Detect gesture when all fingers lifted
        if (fingers.isNotEmpty() && fingers.none { it.value.active }) {
            startSlide = null
            val gesture = detectGesture(startSnapshot, fingers)
            startSnapshot.clear()
            fingers.clear()
            return gesture
        }

        return null
    }

    private fun detectGesture(start: Map<Int, Finger>, end: Map<Int, Finger>): String? {
        val fingerCount = start.count { it.value.active }
        if (fingerCount < 2 || start.size != end.size) return null

        var dx = 0.0
        var dy = 0.0
        var dt = 0L
        for (it in start) {
            if (!end.contains(it.key)) return null
            dx += ((end[it.key]?.x ?: 0) - it.value.x) / fingerCount
            dy += ((end[it.key]?.y ?: 0) - it.value.y) / fingerCount
            dt = end[it.key]?.timestamp!! - it.value.timestamp
        }

        return when {
            abs(dt) > 300 && abs(dt) < 2000 -> "${fingerCount}_FINGER_LONG_PRESS"
            abs(dx) > abs(dy) && dx > 150 -> "${fingerCount}_FINGER_SWIPE_RIGHT"
            abs(dx) > abs(dy) && dx < -150 -> "${fingerCount}_FINGER_SWIPE_LEFT"
            abs(dy) > abs(dx) && dy > 300 -> "${fingerCount}_FINGER_SWIPE_DOWN"
            abs(dy) > abs(dx) && dy < -300 -> "${fingerCount}_FINGER_SWIPE_UP"

            else -> null
        }
    }

    private fun detectSlide(start: Finger, end: Finger?) {
        if (end == null) return
        var isSlide = false
        var type = "UNKNOWN"
        var weight = 0
        val dx = end.x - start.x
        val dy = end.y - start.y
        val noise = 100
        // Right Edge
        if (start.x > SCREEN_WIDTH - EDGE_THRESHOLD
            && start.y > EDGE_THRESHOLD
            && start.y < SCREEN_HEIGHT - EDGE_THRESHOLD
        ){
            isSlide = true
            weight = abs(dy)
            if(dy<-noise) type = "SLIDE_UP_RIGHT"
            else if(dy>noise) type = "SLIDE_DOWN_RIGHT"
        }
        // Left Edge
        else if (start.x < EDGE_THRESHOLD
            && start.y > EDGE_THRESHOLD
            && start.y < SCREEN_HEIGHT - EDGE_THRESHOLD
        ){
            isSlide = true
            weight = abs(dy)
            if(dy<-noise) type = "SLIDE_UP_LEFT"
            else if(dy>noise) type = "SLIDE_DOWN_LEFT"
        }
        // Bottom Edge
        else if (start.x > EDGE_THRESHOLD
            && start.x < SCREEN_WIDTH - EDGE_THRESHOLD
            && start.y > SCREEN_HEIGHT - EDGE_THRESHOLD
        ){
            isSlide = true
            weight = abs(dx)
            if(dx<-noise/2) type = "SLIDE_LEFT_BOTTOM"
            else if(dx>noise/2) type = "SLIDE_RIGHT_BOTTOM"
        }
        // Top Edge
        else if (start.x > EDGE_THRESHOLD
            && start.x < SCREEN_WIDTH - EDGE_THRESHOLD
            && start.y < EDGE_THRESHOLD
        ){
            isSlide = true
            weight = abs(dx)
            if(dx<-noise/2) type = "SLIDE_LEFT_TOP"
            else if(dx>noise/2) type = "SLIDE_RIGHT_TOP"
        }

        if(isSlide && type!="UNKNOWN"){
            Log.e("Gesture", "com.tasker.autoinput.SLIDE_DETECTED $type")
            val intent = Intent("com.tasker.autoinput.SLIDE_DETECTED")
            intent.putExtra("type", type)
            intent.putExtra("weight", weight)
            context.sendBroadcast(intent)
        }
    }
}
