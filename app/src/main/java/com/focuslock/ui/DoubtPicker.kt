package com.focuslock.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun DoubtPicker(onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    var custom by remember { mutableStateOf("") }
    val minutes = custom.toLongOrNull()?.takeIf { it in 1..180 }
    AlertDialog(onDismissRequest = onDismiss, containerColor = Raised,
        title = { Text("Doubts timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15, 20).forEach {
                        FilledTonalButton({ onPick(it * 60L) }, Modifier.weight(1f),
                            contentPadding = PaddingValues(0.dp)) { Text("${it}m") }
                    }
                }
                OutlinedTextField(custom, { custom = it.filter(Char::isDigit).take(3) }, singleLine = true,
                    label = { Text("Custom minutes (1–180)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        },
        confirmButton = { TextButton({ minutes?.let { onPick(it * 60) } }, enabled = minutes != null) { Text("Start") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = Mist) } })
}
