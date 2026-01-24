package com.tasker.autoinput.activity

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tasker.autoinput.ui.theme.AutoInputTheme

class PerformActionActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AutoInputTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PerformActionScreen { action, extras -> finishWithResult(action, extras) }
                }
            }
        }
    }

    private fun finishWithResult(action: String, extras: Bundle) {
        val resultIntent = Intent()
        var blurb = "Action: $action"
        extras.getString("target")?.let { blurb += ", Target: $it" }
        extras.getString("startX")?.let { blurb += ", StartX: $it" }
        extras.getString("direction")?.let { blurb += ", Direction: $it" }
        extras.getString("resId")?.let { blurb += ", ResId: $it" }
        // ... and so on for other extras

        Log.d("AutoInputPerformAct", "finishWithResult: action=$action extras=${extras}")

        resultIntent.putExtra("com.twofortyfouram.locale.intent.extra.BLURB", blurb)
        resultIntent.putExtra("com.twofortyfouram.locale.intent.extra.BUNDLE", extras)

        setResult(RESULT_OK, resultIntent)
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformActionScreen(onDone: (String, Bundle) -> Unit) {
    val actions = listOf("Tap", "Long Tap", "Swipe", "Text Input", "Click by Text", "Scroll", "Home", "Back", "Recents", "Volume Up", "Volume Down")
    val scrollDirections = listOf("Forward", "Backward")
    var selectedAction by remember { mutableStateOf(actions[0]) }
    var selectedDirection by remember { mutableStateOf(scrollDirections[0]) }
    var targetText by remember { mutableStateOf("") }
    var resId by remember { mutableStateOf("") }
    var startX by remember { mutableStateOf("") }
    var startY by remember { mutableStateOf("") }
    var endX by remember { mutableStateOf("") }
    var endY by remember { mutableStateOf("") }
    var actionExpanded by remember { mutableStateOf(false) }
    var directionExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ExposedDropdownMenuBox(expanded = actionExpanded, onExpandedChange = { actionExpanded = !actionExpanded }) {
            OutlinedTextField(
                value = selectedAction,
                onValueChange = {},
                readOnly = true,
                label = { Text("Action") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = actionExpanded) },
                modifier = Modifier.fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = actionExpanded, onDismissRequest = { actionExpanded = false }) {
                actions.forEach { action ->
                    DropdownMenuItem(text = { Text(action) }, onClick = {
                        selectedAction = action
                        actionExpanded = false
                    })
                }
            }
        }

        when (selectedAction) {
            "Swipe" -> {
                Row {
                    OutlinedTextField(value = startX, onValueChange = { startX = it }, label = { Text("Start X") }, modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(value = startY, onValueChange = { startY = it }, label = { Text("Start Y") }, modifier = Modifier.weight(1f))
                }
                Row {
                    OutlinedTextField(value = endX, onValueChange = { endX = it }, label = { Text("End X") }, modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(value = endY, onValueChange = { endY = it }, label = { Text("End Y") }, modifier = Modifier.weight(1f))
                }
            }
            "Scroll" -> {
                ExposedDropdownMenuBox(expanded = directionExpanded, onExpandedChange = { directionExpanded = !directionExpanded }) {
                    OutlinedTextField(
                        value = selectedDirection,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Direction") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = directionExpanded) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = directionExpanded, onDismissRequest = { directionExpanded = false }) {
                        scrollDirections.forEach { direction ->
                            DropdownMenuItem(text = { Text(direction) }, onClick = {
                                selectedDirection = direction
                                directionExpanded = false
                            })
                        }
                    }
                }
            }
            "Home", "Back", "Recents", "Volume Up", "Volume Down" -> { /* No fields needed */ }
            else -> {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text(if (selectedAction == "Text Input") "Text to input" else "Text on UI Element") }
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = resId,
                    onValueChange = { resId = it },
                    label = { Text("Resource-id (e.g. com.app:id/button_live)") }
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = {
            val extras = Bundle()
            extras.putString("action", selectedAction)
            when (selectedAction) {
                "Swipe" -> {
                    extras.putString("startX", startX)
                    extras.putString("startY", startY)
                    extras.putString("endX", endX)
                    extras.putString("endY", endY)
                }
                "Scroll" -> {
                    extras.putString("direction", selectedDirection)
                }
                "Home", "Back", "Recents", "Volume Up", "Volume Down" -> {}
                else -> {
                    extras.putString("target", targetText)
                    extras.putString("resId", resId)
                }
            }
            Log.d("AutoInputPerformAct", "Done clicked: action=$selectedAction extras=$extras")
            onDone(selectedAction, extras)
        }) {
            Text("Done")
        }
    }
}
