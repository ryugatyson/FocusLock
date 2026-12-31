package com.focuslock.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focuslock.data.local.SessionDao
import com.focuslock.service.focusScore
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(dao: SessionDao, list: LazyListState, onOpen: (Long) -> Unit) {
    val sessions by remember { dao.observeAllLockedSessions() }.collectAsStateWithLifecycle(null)
    val all = sessions ?: return
    if (all.isEmpty()) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { Text("No sealed sessions yet", color = Steel) }
        return
    }
    val today = LocalDate.now()
    val time = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
    val date = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp), list,
        verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 14.dp)) {
        all.groupBy { it.startDate }.forEach { (day, group) ->
            item(key = "d$day") {
                Micro(when (day) {
                    today -> "Today"
                    today.minusDays(1) -> "Yesterday"
                    else -> date.format(day)
                }, Mist)
            }
            items(group, key = { it.id }) { s ->
                val score = s.focusScore ?: focusScore(s)
                val (tier, color) = scoreTier(score)
                GlassCard(Modifier.fillMaxWidth().clickable { onOpen(s.id) }) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("${time.format(s.startedAt)} – ${s.endedAt?.let(time::format) ?: "?"}",
                            style = numerals(14.sp))
                        Micro("$score · $tier", color)
                    }
                    if (s.subject.isNotBlank()) SubjectTag(s.subject)
                    Text(clock(s.activeStudySeconds), style = numerals(28.sp))
                    Text("${s.unlockCount} unlocks · ${s.pickupCount} pickups · ${clock(s.doubtSolveSeconds)} doubts",
                        style = numerals(12.sp).copy(color = Steel))
                }
            }
        }
    }
}
