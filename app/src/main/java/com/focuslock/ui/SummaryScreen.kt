package com.focuslock.ui

import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.*
import com.focuslock.data.local.EventType
import com.focuslock.data.local.SessionWithEvents
import com.focuslock.service.focusScore
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun scoreTier(score: Int) = when {
    score >= 90 -> "Elite" to Emerald
    score >= 75 -> "Sharp" to Emerald
    score >= 55 -> "Steady" to Amber
    else -> "Scattered" to Coral
}

@Composable
fun SummaryScreen(data: SessionWithEvents, backLabel: String = "Back to Focus", onBack: () -> Unit) {
    val s = data.session
    val score = s.focusScore ?: focusScore(s)
    val (tier, color) = scoreTier(score)
    val sweep = remember(s.id) { Animatable(0f) }
    LaunchedEffect(s.id) { sweep.animateTo(score / 100f, tween(1100)) }
    val zone = ZoneId.systemDefault()
    val date = DateTimeFormatter.ofPattern("EEE, d MMM yyyy · HH:mm").withZone(zone)
    val time = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(zone)
    val events = data.events.filterNot { it.forgiven }.sortedWith(compareBy({ it.occurredAt }, { it.id }))

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }

    Scaffold(containerColor = Obsidian, bottomBar = {
        Row(Modifier.navigationBarsPadding().padding(20.dp, 10.dp), Arrangement.spacedBy(10.dp)) {
            OutlinedButton({
                sharing = true
                scope.launch {
                    runCatching { shareSession(context, s, score, tier, color) }
                        .onFailure { Toast.makeText(context, "Could not share the card.", Toast.LENGTH_SHORT).show() }
                    sharing = false
                }
            }, Modifier.height(58.dp), enabled = !sharing) { Text("Share", color = Ink) }
            Box(Modifier.weight(1f)) { PrimaryPill(backLabel, Emerald, onBack) }
        }
    }) { inner ->
        LazyColumn(Modifier.fillMaxSize().padding(inner).padding(horizontal = 20.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                    Micro("Locked · Immutable", Mist)
                    Text("Session Sealed", style = numerals(24.sp))
                    Text(date.format(s.startedAt), color = Steel, fontSize = 13.sp)
                    if (s.subject.isNotBlank()) SubjectTag(s.subject)
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(190.dp), Alignment.Center) {
                                Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                                    val stroke = Stroke(9.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(Raised, 135f, 270f, false, style = stroke)
                                    drawArc(color, 135f, 270f * sweep.value, false, style = stroke)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$score", style = numerals(56.sp))
                                    Micro(tier, color)
                                }
                            }
                            Text(clock(s.activeStudySeconds), style = numerals(40.sp))
                            Micro("Total study time")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Stat("Study", clock(s.activeStudySeconds), Modifier.weight(1f), "focused")
                        Stat("Doubts", clock(s.doubtSolveSeconds), Modifier.weight(1f),
                            "${s.doubtGapCount} gaps · ${clock(s.doubtOvertimeSeconds)} over")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Stat("Unlocks", "${s.unlockCount}", Modifier.weight(1f))
                        Stat("Pickups", "${s.pickupCount}", Modifier.weight(1f))
                    }
                    Micro("Timeline", modifier = Modifier.align(Alignment.Start).padding(top = 12.dp))
                }
            }
            itemsIndexed(events, key = { _, e -> e.id }) { i, e ->
                val (name, node) = when (e.type) {
                    EventType.STUDY_STARTED -> "Study started" to Emerald
                    EventType.DOUBT_STARTED -> "Doubts started" to Amber
                    EventType.DOUBT_ENDED -> "Doubts ended" to Amber
                    EventType.PICKUP -> "Phone picked up" to Coral
                    EventType.UNLOCK -> "Phone unlocked" to Coral
                    EventType.SESSION_ENDED -> "Session sealed" to Mist
                }
                Row(Modifier.fillMaxWidth().drawBehind {
                    val x = 8.dp.toPx()
                    val y = size.height / 2
                    drawLine(Hairline, Offset(x, if (i == 0) y else 0f),
                        Offset(x, if (i == events.lastIndex) y else size.height), 1.dp.toPx())
                    drawCircle(node.copy(alpha = 0.22f), 8.dp.toPx(), Offset(x, y))
                    drawCircle(node, 3.5.dp.toPx(), Offset(x, y))
                }.padding(start = 30.dp, top = 12.dp, bottom = 12.dp), Arrangement.SpaceBetween) {
                    Text(name, fontSize = 14.sp)
                    Text(time.format(e.occurredAt), style = numerals(13.sp).copy(color = Steel))
                }
            }
        }
    }
}
