package com.tasker.autoinput.event

import com.joaomgcd.taskerpluginlibrary.input.TaskerInputField
import com.joaomgcd.taskerpluginlibrary.input.TaskerInputObject
import com.joaomgcd.taskerpluginlibrary.input.TaskerInputRoot

@TaskerInputRoot
class GestureInput(
    @field:TaskerInputField("gestureType", labelResIdName = "gesture_type", descriptionResIdName = "gesture_type_desc")
    var gestureType: String = "",

    @field:TaskerInputField("fingers", labelResIdName = "fingers", descriptionResIdName = "finger_desc")
    var fingers: Int = 1



)
