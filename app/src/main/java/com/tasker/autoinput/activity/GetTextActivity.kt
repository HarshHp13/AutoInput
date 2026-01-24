package com.tasker.autoinput.activity

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tasker.autoinput.service.AutoInputAccessibilityService
import com.tasker.autoinput.ui.theme.AutoInputTheme

class GetTextActivity : ComponentActivity() {

    private var capturedTextState by mutableStateOf("Captured Text Will Appear Here")
    private val TAG = "AutoInputGetText"

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AutoInputAccessibilityService.Companion.ACTION_TEXT_CAPTURED) {
                val text = intent.getStringExtra(AutoInputAccessibilityService.Companion.EXTRA_CAPTURED_TEXT)
                Log.d(TAG, "onReceive ACTION_TEXT_CAPTURED: text=$text")
                capturedTextState = text ?: "No text captured"
                finishWithResult(text)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AutoInputTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    GetTextScreen(capturedTextState)
                }
            }
        }

        val filter = IntentFilter(AutoInputAccessibilityService.Companion.ACTION_TEXT_CAPTURED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
    }

    private fun finishWithResult(text: String?) {
        val resultIntent = Intent()
        resultIntent.putExtra("com.twofortyfouram.locale.intent.extra.BLURB", text)
        val bundle = Bundle()
        bundle.putString("%captured_text", text)
        resultIntent.putExtra("com.twofortyfouram.locale.intent.extra.BUNDLE", bundle)
        setResult(RESULT_OK, resultIntent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(receiver)
    }
}

@Composable
fun GetTextScreen(capturedText: String) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Button(onClick = {
            Log.d("AutoInputGetText", "Start Capturing button clicked")
            Toast.makeText(context, "Click on an element to capture its text", Toast.LENGTH_SHORT).show()
            val startCaptureIntent = Intent(AutoInputAccessibilityService.Companion.ACTION_START_CAPTURE)
            context.sendBroadcast(startCaptureIntent)
        }) {
            Text(text = "Start Capturing")
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = capturedText)
    }
}
