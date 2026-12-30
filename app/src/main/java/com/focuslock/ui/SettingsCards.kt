package com.focuslock.ui

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import java.time.LocalDate
import kotlin.math.*

@Composable
fun ThemeCard() {
    val prefs = LocalContext.current.getSharedPreferences("app", Context.MODE_PRIVATE)
    val x by animateFloatAsState(if (darkTheme) 1f else 0f, label = "theme")
    GlassCard(Modifier.fillMaxWidth().clickable {
        darkTheme = !darkTheme
        prefs.edit().putBoolean("dark_theme", darkTheme).apply()
    }) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("App Theme")
            Canvas(Modifier.size(64.dp, 32.dp)) {
                val r = size.height / 2
                drawRoundRect(if (darkTheme) Color(0xFF334155) else Color(0xFFCBD5E1), cornerRadius = CornerRadius(r))
                val c = Offset(r + (size.width - 2 * r) * x, r)
                val thumb = if (darkTheme) Color(0xFF6366F1) else Color(0xFFF59E0B)
                drawCircle(thumb, r * .82f, c)
                if (darkTheme) {
                    drawCircle(Color.White, r * .45f, c)
                    drawCircle(thumb, r * .39f, c + Offset(r * .24f, -r * .2f))
                } else {
                    drawCircle(Color.White, r * .25f, c)
                    repeat(8) {
                        val d = Offset(cos(it * PI / 4).toFloat(), sin(it * PI / 4).toFloat())
                        drawLine(Color.White, c + d * (r * .4f), c + d * (r * .58f), r * .11f, StrokeCap.Round)
                    }
                }
            }
        }
    }
}

@Composable
private fun Chips(options: List<Pair<String, Long>>, selected: Long, pick: (Long) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
        options.forEach { (label, v) -> FilterChip(selected == v, { pick(v) }, { Text(label) }) }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalCards() {
    val prefs = LocalContext.current.getSharedPreferences("app", Context.MODE_PRIVATE)
    var name by remember { mutableStateOf(prefs.getString("exam_name", "").orEmpty()) }
    var day by remember { mutableStateOf(prefs.getLong("exam_date_epoch_day", -1)) }
    var goal by remember { mutableStateOf(prefs.getInt("daily_goal_minutes", 180)) }
    var doubt by remember { mutableStateOf(prefs.getLong("doubt_limit_seconds", 600)) }
    var haptics by remember { mutableStateOf(prefs.getBoolean("haptics_enabled", true)) }
    var picking by remember { mutableStateOf(false) }

    GlassCard(Modifier.fillMaxWidth()) {
        Micro("Study Goals & Exam")
        OutlinedTextField(name, { name = it; prefs.edit().putString("exam_name", it).apply() },
            Modifier.fillMaxWidth(), label = { Text("Exam name (optional)") }, singleLine = true)
        Row {
            TextButton({ picking = true }) {
                Text(if (day < 0) "Set target date" else "Date: ${LocalDate.ofEpochDay(day)}")
            }
            if (day >= 0) TextButton({ day = -1; prefs.edit().remove("exam_date_epoch_day").apply() }) { Text("Clear") }
        }
        Micro("Daily target")
        Chips(listOf(1, 2, 3, 4, 6, 8).map { "${it}h" to it * 60L }, goal.toLong()) {
            goal = it.toInt(); prefs.edit().putInt("daily_goal_minutes", goal).apply()
        }
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Micro("Doubts duration")
        Chips(listOf("5m" to 300L, "10m" to 600L, "15m" to 900L), doubt) {
            doubt = it; prefs.edit().putLong("doubt_limit_seconds", it).apply()
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Vibration / Haptics")
            Switch(haptics, { haptics = it; prefs.edit().putBoolean("haptics_enabled", it).apply() })
        }
    }
    if (picking) {
        val picker = rememberDatePickerState(if (day < 0) null else day * 86_400_000)
        DatePickerDialog({ picking = false }, confirmButton = {
            TextButton({
                picker.selectedDateMillis?.let {
                    day = it / 86_400_000
                    prefs.edit().putLong("exam_date_epoch_day", day).apply()
                }
                picking = false
            }) { Text("Set") }
        }) { DatePicker(picker) }
    }
}
