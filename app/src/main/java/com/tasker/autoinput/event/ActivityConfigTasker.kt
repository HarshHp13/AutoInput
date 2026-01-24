package com.tasker.autoinput.event

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import com.joaomgcd.taskerpluginlibrary.SimpleResultError
import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfig
import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfigHelper
import com.joaomgcd.taskerpluginlibrary.runner.TaskerPluginRunner

/**
 * Base class for all the ConfigActivities in this example. This is totally optional. You can use any base class you want as long as it implements TaskerPluginConfig
*/


abstract class ActivityConfigTasker<TInput : Any, TOutput : Any, TActionRunner : TaskerPluginRunner<TInput, TOutput>, THelper : TaskerPluginConfigHelper<TInput, TOutput, TActionRunner>>() : Activity(), TaskerPluginConfig<TInput>{
    abstract fun getNewHelper(config: TaskerPluginConfig<TInput>): THelper


    protected val taskerHelper by lazy { getNewHelper(this) }

    open val isConfigurable = true
    override val context: Context get() = applicationContext
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!isConfigurable) {
            taskerHelper.finishForTasker()
            return
        }
        taskerHelper.onCreate()
    }

}
