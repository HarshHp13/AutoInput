package com.tasker.autoinput

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tasker.autoinput.event.service.getEvent.ListenToGesturesService
import com.tasker.autoinput.model.SharedViewModel
import com.tasker.autoinput.service.AutoInputAccessibilityService
import com.tasker.autoinput.ui.theme.AutoInputTheme
import androidx.core.net.toUri
import rikka.shizuku.Shizuku
import rikka.shizuku.Shizuku.OnRequestPermissionResultListener

class MainActivity : ComponentActivity(), OnRequestPermissionResultListener {
    private var permissionIsGranted = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestPermission()
        setContent {
            AutoInputTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen()
                }
            }
        }
    }

    fun requestPermission(){
        if (Shizuku.pingBinder()) {
            val permissionIsGranted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            if (permissionIsGranted) {
                Shizuku.removeRequestPermissionResultListener(this)
            } else {
                Shizuku.addRequestPermissionResultListener(this)
                Shizuku.requestPermission(0)
            }
        }
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = "package:$packageName".toUri()
        }
        startActivity(intent)
    }

    override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
        permissionIsGranted = grantResult == 0
    }
}

@Composable
fun MainScreen(viewModel: SharedViewModel = viewModel()) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Welcome to AutoInput",
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "To use this app, you need to enable the AutoInput accessibility service in your device's settings."
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            context.startActivity(intent)
        }) {
            Text(text = "Open Accessibility Settings")
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION
            )
            context.startActivity(intent)
        }) {
            Text(text = "Open Draw Over Other Apps Settings")
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = {

            val intent = Intent(context, ListenToGesturesService::class.java)
            context.startForegroundService( intent)
        }) {
            Text(text = "Start GetEvent Service")
        }

        Spacer(modifier = Modifier.height(32.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Auto Dismiss Dialogs")
            Spacer(modifier = Modifier.width(16.dp))
            Switch(
                checked = viewModel.autoDismissDialogs,
                onCheckedChange = { 
                    viewModel.autoDismissDialogs = it
                    val intent = Intent(AutoInputAccessibilityService.Companion.ACTION_UPDATE_SETTINGS)
                    intent.putExtra(AutoInputAccessibilityService.Companion.EXTRA_AUTO_DISMISS_DIALOGS, it)
                    context.sendBroadcast(intent)
                }
            )
        }
    }
}
