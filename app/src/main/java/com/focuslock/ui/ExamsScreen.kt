package com.focuslock.ui

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import com.focuslock.data.local.SessionDao
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private data class Exam(val id: Long, val name: String, val day: Long)

private fun countdown(day: Long): String {
    val left = day - LocalDate.now().toEpochDay()
    return when { left > 0 -> "$left days left"; left == 0L -> "Exam day"; else -> "Completed" }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamsScreen(dao: SessionDao) {
    val prefs = LocalContext.current.getSharedPreferences("app", Context.MODE_PRIVATE)
    var exams by remember {
        val stored = prefs.getString("exams_json", null)
        val old = prefs.getLong("exam_date_epoch_day", -1)
        mutableStateOf(if (stored != null) JSONArray(stored).let { a ->
            List(a.length()) { a.getJSONObject(it).run { Exam(getLong("id"), getString("name"), getLong("day")) } }
        } else if (old >= 0) listOf(Exam(1, prefs.getString("exam_name", "").orEmpty(), old)) else emptyList())
    }
    var pinned by remember { mutableStateOf(prefs.getLong("pinned_exam", 1)) }
    var editing by remember { mutableStateOf<Exam?>(null) }
    var goal by remember { mutableStateOf(prefs.getInt("daily_goal_minutes", 180)) }

    fun save(list: List<Exam>, pin: Long) {
        val today = LocalDate.now().toEpochDay()
        val main = list.find { it.id == pin }
            ?: list.filter { it.day >= today }.minByOrNull { it.day } ?: list.firstOrNull()
        exams = list
        pinned = main?.id ?: 0
        val json = JSONArray(list.map { JSONObject().put("id", it.id).put("name", it.name).put("day", it.day) })
        prefs.edit().putString("exams_json", json.toString()).putLong("pinned_exam", pinned).apply {
            if (main == null) remove("exam_name").remove("exam_date_epoch_day")
            else putString("exam_name", main.name).putLong("exam_date_epoch_day", main.day)
        }.apply()
    }
    LaunchedEffect(Unit) { if (!prefs.contains("exams_json")) save(exams, pinned) }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp, 14.dp),
        Arrangement.spacedBy(12.dp)) {
        Text("Exams", style = numerals(24.sp))
        val main = exams.find { it.id == pinned }
        GlassCard(Modifier.fillMaxWidth()) {
            if (main == null) Text("No exam added yet", color = Mist) else {
                Micro("Pinned", Amber)
                Text(countdown(main.day), style = numerals(36.sp))
                Text(main.name.ifBlank { "Exam" })
                Text(LocalDate.ofEpochDay(main.day).toString(), color = Steel)
                Row {
                    TextButton({ editing = main }) { Text("Edit") }
                    TextButton({ save(exams - main, 0) }) { Text("Delete", color = Coral) }
                }
            }
        }
        exams.filter { it.id != pinned }.sortedBy { it.day }.forEach { e ->
            GlassCard(Modifier.fillMaxWidth()) {
                Text(e.name.ifBlank { "Exam" })
                Micro("${countdown(e.day)} · ${LocalDate.ofEpochDay(e.day)}")
                Row {
                    TextButton({ save(exams, e.id) }) { Text("Pin") }
                    TextButton({ editing = e }) { Text("Edit") }
                    TextButton({ save(exams - e, pinned) }) { Text("Delete", color = Coral) }
                }
            }
        }
        OutlinedButton({ editing = Exam(System.currentTimeMillis(), "", -1) }, Modifier.fillMaxWidth()) {
            Text("Add exam")
        }
        key(goal) { GoalsHeader(dao, showExam = false) }
        Micro("Daily target")
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
            listOf(1, 2, 3, 4, 6, 8).forEach {
                FilterChip(goal == it * 60, {
                    goal = it * 60
                    prefs.edit().putInt("daily_goal_minutes", goal).apply()
                }, { Text("${it}h") })
            }
        }
    }

    editing?.let { exam ->
        var name by remember(exam.id) { mutableStateOf(exam.name) }
        val picker = rememberDatePickerState(if (exam.day < 0) null else exam.day * 86_400_000)
        DatePickerDialog({ editing = null }, confirmButton = {
            TextButton({
                val day = picker.selectedDateMillis!! / 86_400_000
                val new = Exam(exam.id, name.trim(), day)
                save(exams.filter { it.id != exam.id } + new, pinned)
                editing = null
            }, enabled = picker.selectedDateMillis != null) { Text("Save") }
        }, dismissButton = { TextButton({ editing = null }) { Text("Cancel") } }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().padding(16.dp),
                    label = { Text("Exam name") }, singleLine = true)
                DatePicker(picker)
            }
        }
    }
}
