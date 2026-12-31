package com.focuslock.ui

// TEMPORARY screenshot mode. Phase 6: delete this file, the DemoHost() branch and .demoTap().
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.room.Room
import com.focuslock.data.local.*
import com.focuslock.service.TrackerState
import kotlinx.coroutines.*
import java.time.*

var demoOn by mutableStateOf(false)
private var barHidden by mutableStateOf(false)
private var taps = emptyList<Long>()

fun Modifier.demoTap() = clickable {
    val now = SystemClock.elapsedRealtime()
    taps = taps.filter { now - it < 4000 } + now
    barHidden = false
    if (taps.size >= 7) { demoOn = !demoOn; taps = emptyList() }
}

private fun session(id: Long, date: LocalDate, hour: Int, seconds: Long, score: Int): StudySession {
    val start = date.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant()
    return StudySession(id, start, date, start.plusSeconds(seconds + 300), SessionPhase.ENDED,
        seconds, 240, 0, 1, (id % 3).toInt(), (id % 2).toInt(), score, true)
}

private fun sealedSample(): SessionWithEvents {
    val s = session(1, LocalDate.now(), 9, 6480, 96).copy(unlockCount = 1, pickupCount = 0)
    fun at(type: EventType, sec: Long) = SessionEvent(sec + 1, 1, type, s.startedAt.plusSeconds(sec))
    return SessionWithEvents(s, listOf(at(EventType.STUDY_STARTED, 0), at(EventType.UNLOCK, 2400),
        at(EventType.STUDY_STARTED, 2460), at(EventType.DOUBT_STARTED, 4200),
        at(EventType.DOUBT_ENDED, 4440), at(EventType.SESSION_ENDED, 6780)))
}

private suspend fun seed(db: FocusDatabase) {
    val dao = db.sessionDao()
    val today = LocalDate.now()
    var id = 2L
    dao.insertSession(session(id++, today, 7, 6480, 96))
    dao.insertSession(session(id++, today, 11, 3420, 91))
    for (back in 1..364) {
        // Days 1-5 keep a 6 day streak; day 6 breaks it.
        if (back == 6 || (back > 6 && back % 5 == 0)) continue
        dao.insertSession(session(id++, today.minusDays(back.toLong()), 8,
            5400L + (back * 37 % 11) * 900, 78 + back * 7 % 20))
    }
}

/** Uses its own in-memory database and preferences file; real logs and settings stay untouched. */
@Composable
fun DemoHost() {
    val context = LocalContext.current
    DisposableEffect(Unit) { val saved = darkTheme; onDispose { darkTheme = saved } }
    val db = remember { Room.inMemoryDatabaseBuilder(context.applicationContext, FocusDatabase::class.java).build() }
    DisposableEffect(Unit) { onDispose { db.close() } }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { seed(db) }; ready = true }
    val demoContext = remember {
        object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("demo_$name", mode)
        }.also {
            it.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putString("exam_name", "Finals")
                .putLong("exam_date_epoch_day", LocalDate.now().toEpochDay() + 38)
                .putInt("daily_goal_minutes", 240)
                .putLong("pinned_exam", 1).putString("exams_json", listOf("Finals" to 38, "Mock Test" to 12,
                    "Practicals" to 60).mapIndexed { i, (name, days) ->
                    """{"id":${i + 1},"name":"$name","day":${LocalDate.now().toEpochDay() + days}}"""
                }.joinToString(",", "[", "]")).apply()
        }
    }
    val names = listOf("Studying", "Paused", "Doubts", "Sealed", "Analytics", "Exams", "History")
    var page by remember { mutableStateOf(0) }
    val list = rememberLazyListState()
    BackHandler { if (barHidden) barHidden = false else demoOn = false }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).then(if (page != 3 || !barHidden)
            Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) {
            CompositionLocalProvider(LocalContext provides demoContext) {
                when {
                    page < 3 -> {
                        val phase = listOf(SessionPhase.STUDYING, SessionPhase.PAUSED_DISTRACTION,
                            SessionPhase.DOUBT_SOLVE)[page]
                        val s = session(1, LocalDate.now(), 9, 2538, 96).copy(endedAt = null, phase = phase,
                            isLocked = false, unlockCount = if (page == 1) 1 else 0,
                            pickupCount = if (page == 1) 1 else 0)
                        TimerScreen(TrackerState(s, if (page == 2) 85 else 0, 600), {}, {}, false) {}
                    }
                    page == 3 -> SummaryScreen(sealedSample(), "Back to Focus") { page = 0 }
                    !ready -> Unit
                    page == 4 -> AnalyticsScreen(db.sessionDao())
                    page == 5 -> ExamsScreen(db.sessionDao())
                    else -> HistoryScreen(db.sessionDao(), list) { page = 3 }
                }
            }
        }
        if (page != 3) Box(if (barHidden) Modifier else Modifier.consumeWindowInsets(WindowInsets.navigationBars)) {
            NavBar(if (page < 3) 0 else page - 3) { page = if (it == 0) 0 else it + 3 }
        }
        if (!barHidden) Surface(color = Raised) {
            Row(Modifier.navigationBarsPadding().horizontalScroll(rememberScrollState()).padding(8.dp, 0.dp)) {
                TextButton({ barHidden = true }) { Text("Hide Dev Bar", color = Coral) }
                TextButton({ darkTheme = !darkTheme }) { Text(if (darkTheme) "Light" else "Dark", color = Amber) }
                names.forEachIndexed { i, n ->
                    TextButton({ page = i }) { Text(n, color = if (page == i) Emerald else Mist) }
                }
                TextButton({ demoOn = false }) { Text("Exit", color = Coral) }
            }
        }
    }
}
