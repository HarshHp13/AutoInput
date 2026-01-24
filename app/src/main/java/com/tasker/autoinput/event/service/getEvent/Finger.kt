package com.tasker.autoinput.event.service.getEvent

import java.sql.Timestamp

data class Finger(
    var x: Int = 0,
    var y: Int = 0,
    var pressure: Int = 0,
    var timestamp : Long = 0,
    var active: Boolean = false
)