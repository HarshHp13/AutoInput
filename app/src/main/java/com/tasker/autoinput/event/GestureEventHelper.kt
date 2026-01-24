package com.tasker.autoinput.event

import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfig
import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfigHelper

class GestureEventHelper(config: TaskerPluginConfig<GestureInput>) :
    TaskerPluginConfigHelper<GestureInput, GestureUpdate, GestureEventRunner>(config){
    override val runnerClass = GestureEventRunner::class.java
    override val inputClass = GestureInput::class.java
    override val outputClass = GestureUpdate::class.java

}