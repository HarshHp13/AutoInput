package com.tasker.autoinput.event

import android.content.Context
import com.joaomgcd.taskerpluginlibrary.condition.TaskerPluginRunnerConditionEvent
import com.joaomgcd.taskerpluginlibrary.input.TaskerInput
import com.joaomgcd.taskerpluginlibrary.runner.TaskerPluginResultCondition
import com.joaomgcd.taskerpluginlibrary.runner.TaskerPluginResultConditionSatisfied
import com.joaomgcd.taskerpluginlibrary.runner.TaskerPluginResultConditionUnsatisfied

class GestureEventRunner : TaskerPluginRunnerConditionEvent<GestureInput, GestureUpdate, GestureUpdate>() {

    override fun getSatisfiedCondition(
        context: Context,
        input: TaskerInput<GestureInput>,
        update: GestureUpdate?
    ): TaskerPluginResultCondition<GestureUpdate> {
        val triggeredGesture = update?.gesture ?: return TaskerPluginResultConditionUnsatisfied()
        val inputData = input.regular ?: return TaskerPluginResultConditionUnsatisfied()
        val expectedGesture = inputData?.gestureType ?: return TaskerPluginResultConditionUnsatisfied()

        return if (expectedGesture.isEmpty() || expectedGesture == triggeredGesture) {
            TaskerPluginResultConditionSatisfied(context, update)
        } else {
            TaskerPluginResultConditionUnsatisfied()
        }
    }

    companion object {
        fun sendGesture(context: Context, gesture: String) {
            requestQuery(
                context,
                GestureEventConfigActivity::class.java, // must be your plugin's config Activity
                GestureUpdate(gesture)
            )
        }
    }
}
