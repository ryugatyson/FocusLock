package com.focuslock.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focuslock.data.local.SessionDao
import java.time.LocalDate

@Composable
fun GoalsHeader(dao: SessionDao, showExam: Boolean = true) {
    val prefs = LocalContext.current.getSharedPreferences("app", Context.MODE_PRIVATE)
    val today = LocalDate.now()
    val daily by remember(today) { dao.observeDaily(today, today) }.collectAsStateWithLifecycle(emptyList())
    val dates by remember { dao.observeStudyDates() }.collectAsStateWithLifecycle(emptyList())
    val done = daily.sumOf { it.studySeconds }
    val goal = prefs.getInt("daily_goal_minutes", 180) * 60L
    val exam = prefs.getLong("exam_date_epoch_day", -1)
    // A streak stays alive until a whole day is missed.
    val days = dates.toSet()
    var d = if (today in days) today else today.minusDays(1)
    var streak = 0
    while (d in days) { streak++; d = d.minusDays(1) }

    GlassCard(Modifier.fillMaxWidth()) {
        if (showExam && exam >= 0) {
            val left = exam - today.toEpochDay()
            val head = when { left > 0 -> "$left days left"; left == 0L -> "Exam day"; else -> "Completed" }
            val name = prefs.getString("exam_name", "").orEmpty()
            Micro(if (name.isBlank()) head else "$head · $name", Amber)
            Spacer(Modifier.height(8.dp))
        }
        Text("Today  ${hm(done)} / ${hm(goal)}", style = numerals(18.sp))
        LinearProgressIndicator({ (done.toFloat() / goal).coerceIn(0f, 1f) },
            Modifier.fillMaxWidth().padding(vertical = 8.dp), color = Emerald, trackColor = Raised)
        Micro("$streak day streak")
    }
}
