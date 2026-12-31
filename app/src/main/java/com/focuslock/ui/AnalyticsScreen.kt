package com.focuslock.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focuslock.data.local.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

fun hm(seconds: Long) =
    if (seconds >= 3600) "${seconds / 3600}h ${seconds / 60 % 60}m" else "${seconds / 60}m"

@Composable
fun AnalyticsScreen(dao: SessionDao) {
    var mode by rememberSaveable { mutableStateOf(0) } // week, month, year
    var offset by rememberSaveable { mutableStateOf(0L) }
    val today = LocalDate.now()
    val from = when (mode) {
        0 -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(offset)
        1 -> today.withDayOfMonth(1).plusMonths(offset)
        else -> today.withDayOfYear(1).plusYears(offset)
    }
    val to = when (mode) {
        0 -> from.plusDays(6)
        1 -> from.plusMonths(1).minusDays(1)
        else -> from.plusYears(1).minusDays(1)
    }
    fun f(pattern: String, d: LocalDate) = DateTimeFormatter.ofPattern(pattern).format(d)
    val range = when (mode) {
        0 -> "${f("d MMM", from)} – ${f("d MMM", to)}"
        1 -> f("MMMM yyyy", from)
        else -> "${from.year}"
    }
    // key() drops the previous period's values while the new query loads.
    val (totals, daily) = key(from, to) {
        val t by remember { dao.observeTotals(from, to) }.collectAsStateWithLifecycle(null)
        val d by remember { dao.observeDaily(from, to) }.collectAsStateWithLifecycle(emptyList())
        t to d
    }
    val subjects = key(from, to) {
        val list by remember { dao.observeBySubject(from, to) }.collectAsStateWithLifecycle(emptyList())
        list
    }
    val byDay = daily.associate { it.startDate to it.studySeconds }
    val days = (to.toEpochDay() - from.toEpochDay() + 1).toInt()
    val values = if (mode == 2) (1..12).map { m -> daily.filter { it.startDate.monthValue == m }.sumOf { it.studySeconds } }
        else (0 until days).map { byDay[from.plusDays(it.toLong())] ?: 0L }
    val labels = values.indices.map { i ->
        when (mode) {
            0 -> "MTWTFSS".substring(i, i + 1)
            1 -> if (i % 7 == 0) "${i + 1}" else ""
            else -> "JFMAMJJASOND".substring(i, i + 1)
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp, 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GoalsHeader(dao)
        Row(Modifier.fillMaxWidth().clip(CircleShape).background(Glass).padding(4.dp)) {
            listOf("Week", "Month", "Year").forEachIndexed { i, name ->
                Box(Modifier.weight(1f).clip(CircleShape).background(if (mode == i) Emerald else Glass)
                    .clickable { mode = i; offset = 0 }.padding(vertical = 10.dp), Alignment.Center) {
                    Text(name, color = if (mode == i) Obsidian else Mist, fontSize = 13.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TextButton({ offset-- }) { Text("<", color = Emerald, fontSize = 20.sp) }
            Text(range, style = numerals(16.sp))
            TextButton({ offset++ }, enabled = offset < 0) {
                Text(">", color = if (offset < 0) Emerald else Hairline, fontSize = 20.sp)
            }
        }
        val t = totals ?: return@Column
        GlassCard(Modifier.fillMaxWidth()) {
            Micro("Total study time")
            Text(hm(t.studySeconds), style = numerals(48.sp))
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Micro("Days used")
            Text("${t.activeDays} / $days days", style = numerals(22.sp))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Raised)) {
                Box(Modifier.fillMaxWidth(t.activeDays.toFloat() / days).fillMaxHeight().background(Emerald))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Unlocks", "${t.unlocks}", Modifier.weight(1f))
            Stat("Pickups", "${t.pickups}", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Doubt time", hm(t.doubtSeconds), Modifier.weight(1f))
            Stat("Daily average", hm(if (t.activeDays == 0) 0 else t.studySeconds / t.activeDays), Modifier.weight(1f))
        }
        GlassCard(Modifier.fillMaxWidth()) {
            if (t.activeDays == 0) Box(Modifier.fillMaxWidth().height(180.dp), Alignment.Center) {
                Text("No sessions in this period", color = Steel)
            } else BarChart(values, labels)
        }
        if (subjects.isNotEmpty()) GlassCard(Modifier.fillMaxWidth()) {
            Micro("By Subject")
            val top = subjects.maxOf { it.studySeconds }.coerceAtLeast(1)
            subjects.forEach {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(it.name, fontSize = 13.sp)
                    Text(hm(it.studySeconds), style = numerals(13.sp))
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Raised)) {
                    Box(Modifier.fillMaxWidth(it.studySeconds.toFloat() / top).fillMaxHeight().background(Emerald))
                }
            }
        }
    }
}

@Composable
private fun BarChart(values: List<Long>, labels: List<String>) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(color = Steel, fontSize = 10.sp)
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(60L)
    Micro("Peak ${hm(max)}")
    Spacer(Modifier.height(10.dp))
    Canvas(Modifier.fillMaxWidth().height(180.dp)) {
        val base = size.height - 18.dp.toPx()
        for (i in 0..3) drawLine(Hairline, Offset(0f, base * i / 3), Offset(size.width, base * i / 3))
        val slot = size.width / values.size
        values.forEachIndexed { i, v ->
            val h = base * v / max
            if (v > 0) drawRoundRect(Emerald, Offset(i * slot + slot * .2f, base - h),
                Size(slot * .6f, h), CornerRadius(3.dp.toPx()))
            if (labels[i].isNotEmpty()) {
                val text = measurer.measure(labels[i], style)
                val x = (i * slot + (slot - text.size.width) / 2).coerceIn(0f, size.width - text.size.width)
                drawText(text, topLeft = Offset(x, base + 4.dp.toPx()))
            }
        }
    }
}
