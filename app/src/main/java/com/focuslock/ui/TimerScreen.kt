package com.focuslock.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.focuslock.data.local.SessionPhase
import com.focuslock.service.TrackerState
import com.focuslock.service.StudyTrackingService as Tracker

@Composable
fun TimerScreen(state: TrackerState, onAction: (String) -> Unit, onEnd: () -> Unit, restricted: Boolean, onDoubt: (Long, Long) -> Unit = { _, _ -> }, onSettings: () -> Unit) {
    var askedAt by remember { mutableStateOf(0L) }
    if (askedAt > 0) DoubtPicker({ askedAt = 0 }) { onDoubt(it, askedAt); askedAt = 0 }
    val s = state.session
    val doubt = s?.phase == SessionPhase.DOUBT_SOLVE
    val left = state.doubtLimit - state.doubtElapsed
    val over = doubt && left <= 0
    val study = s?.activeStudySeconds ?: 0
    val (label, caption, target) = when (s?.phase) {
        SessionPhase.STUDYING -> Triple("Studying", "Stay with it", Emerald)
        SessionPhase.PAUSED_DISTRACTION -> Triple("Paused", "Lock and place flat to resume", Coral)
        SessionPhase.WAITING_FOR_PHONE_DOWN -> Triple("Place flat", "Place phone flat & lock to begin", Mist)
        SessionPhase.DOUBT_SOLVE ->
            if (over) Triple("Overtime", "Wrap up your doubts", Coral)
            else Triple("Doubts", "Time left for your doubts", Amber)
        else -> Triple("Ready", "Start, then lock and place flat", Mist)
    }
    val color by animateColorAsState(target, tween(600), label = "state")
    val blink by rememberInfiniteTransition(label = "dot").animateFloat(
        0.3f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "alpha")
    val progress = when {
        over -> 1f
        doubt -> left.toFloat() / state.doubtLimit
        else -> (study % 3600) / 3600f
    }

    Scaffold(containerColor = Obsidian,
        topBar = {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp, 14.dp),
                Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("FOCUSLOCK", color = Ink, fontSize = 14.sp, letterSpacing = 4.sp,
                    fontWeight = FontWeight.SemiBold)
                Surface(shape = CircleShape, color = Glass, border = BorderStroke(1.dp, Hairline)) {
                    Row(Modifier.padding(12.dp, 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).graphicsLayer { alpha = blink }.background(color, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Micro(label, color)
                    }
                }
                IconButton(onSettings) {
                    Box {
                        Icon(Icons.Default.Settings, "Setup", tint = Mist)
                        if (restricted) Box(Modifier.align(Alignment.TopEnd).size(8.dp).background(Amber, CircleShape))
                    }
                }
            }
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp, 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (s == null) SubjectPicker()
                when {
                    s == null -> PrimaryPill("Start Focus", Emerald) { onAction(Tracker.START) }
                    doubt -> PrimaryPill("Done with Doubts", color) { onAction(Tracker.DONE) }
                    else -> PrimaryPill("Doubts", Amber) { askedAt = System.currentTimeMillis() }
                }
                if (s != null) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onEnd, border = BorderStroke(1.dp, Hairline)) { Text("End Session", color = Mist) }
                }
            }
        }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Spacer(Modifier.height(8.dp))
            if (s != null && s.subject.isNotBlank()) SubjectTag(s.subject)
            ChronographRing(progress, color, over) {
                Micro(if (doubt) "Doubts" else "Study time")
                Text(when {
                    over -> "+" + clock(-left)
                    doubt -> clock(left)
                    else -> clock(study)
                }, style = numerals(54.sp), maxLines = 1)
                if (over) Micro("Overtime", Coral)
                if (!doubt && study >= 3600) Micro("HR ${study / 3600 + 1}", color)
                Text(caption, Modifier.widthIn(max = 180.dp), color = Steel, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            if (doubt) GlassCard(Modifier.fillMaxWidth(), color.copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Micro(if (over) "Doubts overtime" else "Doubts time left", color)
                        Text(if (over) "+" + clock(-left) else clock(left), style = numerals(24.sp))
                    }
                    TextButton({ onAction(Tracker.DONE) }) { Text("Done", color = color) }
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                Stat("Unlocks", "${s?.unlockCount ?: 0}", Modifier.weight(1f))
                Stat("Pickups", "${s?.pickupCount ?: 0}", Modifier.weight(1f))
                Stat("Doubts", clock(s?.doubtSolveSeconds ?: 0), Modifier.weight(1f))
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
