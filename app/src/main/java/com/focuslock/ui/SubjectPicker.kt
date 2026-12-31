package com.focuslock.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import org.json.JSONArray

private val DEFAULTS = listOf("Physics", "Chemistry", "Mathematics", "Biology", "English", "Sanskrit", "French", "Kannada", "Hindi")

@Composable
fun SubjectTag(name: String) =
    Surface(shape = CircleShape, color = Glass, border = BorderStroke(1.dp, Hairline)) {
        Text(name, Modifier.padding(10.dp, 4.dp), color = Mist, fontSize = 12.sp, maxLines = 1)
    }

@Composable
fun SubjectPicker() {
    val prefs = LocalContext.current.getSharedPreferences("app", Context.MODE_PRIVATE)
    var subjects by remember {
        mutableStateOf(prefs.getString("subjects_json", null)?.let { saved ->
            runCatching { JSONArray(saved).let { a -> List(a.length()) { a.getString(it) } } }.getOrNull()
        } ?: DEFAULTS)
    }
    // A pick that is no longer listed (such as "General" from v1.1) falls back to None.
    var selected by remember {
        val saved = prefs.getString("selected_subject", "").orEmpty()
        val valid = if (saved in subjects) saved else ""
        if (valid != saved) prefs.edit().putString("selected_subject", valid).apply()
        mutableStateOf(valid)
    }
    var editing by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    fun select(name: String) { selected = name; prefs.edit().putString("selected_subject", name).apply() }
    fun store(list: List<String>) {
        subjects = list
        prefs.edit().putString("subjects_json", JSONArray(list).toString()).apply()
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
        Arrangement.spacedBy(6.dp)) {
        FilterChip(selected.isEmpty(), { select("") }, { Text("None") })
        subjects.forEach { FilterChip(selected == it, { select(it) }, { Text(it) }) }
        AssistChip({ typed = ""; editing = true }, { Text("+") })
    }

    if (editing) {
        val name = typed.trim()
        val valid = name.isNotEmpty() && (subjects + "None" + "Untagged").none { it.equals(name, true) }
        AlertDialog(
            onDismissRequest = { editing = false },
            containerColor = Raised,
            title = { Text("Subjects") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(typed, { typed = it.take(24) }, label = { Text("New subject") }, singleLine = true)
                    TextButton({ store(subjects + name); select(name); typed = "" }, enabled = valid) { Text("Add") }
                    subjects.forEach {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(it, Modifier.weight(1f))
                            TextButton({ store(subjects - it); if (selected == it) select("") }) {
                                Text("Remove", color = Coral)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ editing = false }) { Text("Done") } },
            dismissButton = {
                TextButton({ store(DEFAULTS); if (selected !in DEFAULTS) select("") }) {
                    Text("Reset defaults", color = Mist)
                }
            })
    }
}
