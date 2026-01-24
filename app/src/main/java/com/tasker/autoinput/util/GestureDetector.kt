package com.tasker.autoinput.util

import android.util.Log
import kotlin.math.abs


class GestureDetector {
    private val fingers = mutableMapOf<Int, Finger>()
    private val startSnapshot = mutableMapOf<Int, Finger>()
    private var currentSlot = 0

    companion object{
        // Raw touch sensor range from getevent -p
        private const val RAW_X_MAX = 10799f
        private const val RAW_Y_MAX = 24239f

        // Actual screen resolution (adjust to your device)
        private const val SCREEN_WIDTH = 1080f
        private const val SCREEN_HEIGHT = 2400f
    }

    fun processLine(line: String): String? {
        Log.d("GestureDebug", "Processing line: $line")
        if (!line.contains("EV_ABS")) return null

        // Split and clean multiple spaces
        val parts = line.trim().split(Regex("\\s+"))
        if (parts.size < 5) return null

        // Find where "EV_ABS" is to locate following fields safely
        val evIndex = parts.indexOf("EV_ABS")
        if (evIndex == -1 || evIndex + 2 >= parts.size) return null

        val code = parts[evIndex + 1].trim()
        val valueHex = parts[evIndex + 2].trim()
        Log.d("GestureDebug", "Code: $code, Value: $valueHex")
        val value = valueHex.toIntOrNull(16) ?: -1

        if (code == "ABS_MT_POSITION_X" || code == "ABS_MT_POSITION_Y") {
            Log.d("RawCheck", "Raw $code = $valueHex ($value)")
        }

        when (code) {
            "ABS_MT_SLOT" -> currentSlot = value
            "ABS_MT_TRACKING_ID" -> {
                Log.d("GestureDebug", "Tracking ID: $valueHex for slot $currentSlot")
                if (valueHex.lowercase() == "ffffffff") {
                    fingers[currentSlot]?.active = false
                } else {
                    fingers[currentSlot] = Finger(active = true)
                }
            }
            "ABS_MT_POSITION_X" -> fingers[currentSlot]?.x = ((value / RAW_X_MAX) * SCREEN_WIDTH).toInt()
            "ABS_MT_POSITION_Y" -> fingers[currentSlot]?.y = ((value / RAW_Y_MAX) * SCREEN_HEIGHT).toInt()
        }

        val activeFingerCount = fingers.values.count { it.active && it.x!=0 && it.y!=0}
        // Snapshot when at least 2 fingers down
        if (startSnapshot.size < activeFingerCount && activeFingerCount >= 2) {
            startSnapshot.putAll(fingers.mapValues { it.value.copy() })
            Log.d("Snapshot", "Snapshot start: ${startSnapshot.size} fingers")
        }

        // Detect gesture when all fingers lifted
        if (fingers.isNotEmpty() && fingers.none { it.value.active }) {
            Log.d("GestureDebug", "All fingers lifted -> detect gesture")
            val gesture = detectGesture(startSnapshot, fingers)
            startSnapshot.clear()
            fingers.clear()
            return gesture
        }

        return null
    }


    private fun parseValue(line: String): Int {
        val parts = line.trim().split(" ")
        return parts.lastOrNull()?.toIntOrNull(16) ?: 0
    }


    private fun detectGesture(start: Map<Int, Finger>, end: Map<Int, Finger>): String? {
        val fingerCount = start.count { it.value.active }
        if (fingerCount < 2 || start.size != end.size) return null

        var dx=0.0
        var dy=0.0
        for (it in start) {
            if(!end.contains(it.key)) return null
            Log.e("Coordinates", "Finger ${it.key}: start(${it.value.x}, ${it.value.y}) -> end(${end[it.key]?.x}, ${end[it.key]?.y})")
            dx+= ((end[it.key]?.x ?: 0) - it.value.x) / fingerCount
            dy+= ((end[it.key]?.y ?: 0) - it.value.y) / fingerCount
        }


        Log.d("GestureDebug", "dx=$dx, dy=$dy, fingers=$fingerCount")

        return when {
            abs(dx) > abs(dy) && dx > 150 -> "${fingerCount}_FINGER_SWIPE_RIGHT"
            abs(dx) > abs(dy) && dx < -150 -> "${fingerCount}_FINGER_SWIPE_LEFT"
            abs(dy) > abs(dx) && dy > 300 -> "${fingerCount}_FINGER_SWIPE_DOWN"
            abs(dy) > abs(dx) && dy < -300 -> "${fingerCount}_FINGER_SWIPE_UP"
            else -> null
        }
    }
}
