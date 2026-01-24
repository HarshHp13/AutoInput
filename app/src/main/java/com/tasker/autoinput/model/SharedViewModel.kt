package com.tasker.autoinput.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class SharedViewModel : ViewModel() {
    var autoDismissDialogs by mutableStateOf(false)
    var showGestureOverlay by mutableStateOf(false)
}