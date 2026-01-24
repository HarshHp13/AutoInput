package com.tasker.autoinput.activity

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tasker.autoinput.ui.theme.AutoInputTheme

class WaitForUiElementActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AutoInputTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    WaitForUiElementScreen { text -> finishWithResult(text) }
                }
            }
        }
    }

    private fun finishWithResult(text: String) {
        val resultIntent = Intent()
        resultIntent.putExtra("com.twofortyfouram.locale.intent.extra.BLURB", "Wait for: $text")
        val bundle = Bundle()
        bundle.putString("text", text)
        resultIntent.putExtra("com.twofortyfouram.locale.intent.extra.BUNDLE", bundle)
        setResult(RESULT_OK, resultIntent)
        finish()
    }
}

@Composable
fun WaitForUiElementScreen(onDone: (String) -> Unit) {
    var text by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Text on UI Element") }
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = { onDone(text) }) {
            Text("Done")
        }
    }
}
