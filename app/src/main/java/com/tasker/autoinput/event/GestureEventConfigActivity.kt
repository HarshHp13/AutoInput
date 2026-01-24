package com.tasker.autoinput.event

import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfig
import com.joaomgcd.taskerpluginlibrary.input.TaskerInput

class GestureEventConfigActivity : ActivityConfigTasker<GestureInput, GestureUpdate, GestureEventRunner, GestureEventHelper>() {
    override val inputForTasker: TaskerInput<GestureInput>
        get() = TODO("Not yet implemented")

    override fun assignFromInput(input: TaskerInput<GestureInput>) {
    }

    override fun getNewHelper(config: TaskerPluginConfig<GestureInput>) = GestureEventHelper(config)

}