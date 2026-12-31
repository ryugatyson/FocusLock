package com.focuslock.ui

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focuslock.data.local.SessionDao
import com.focuslock.service.StudyTrackingService as Tracker
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var dao: SessionDao
    @javax.inject.Inject lateinit var db: com.focuslock.data.local.FocusDatabase
    private var confirmEnd by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deleteSharedPreferences("demo_app")
        com.focuslock.service.StreakReminder.schedule(this)
        darkTheme = getSharedPreferences("app", MODE_PRIVATE).getBoolean("dark_theme", true)
        applyBars()
        readIntent(intent)
        Tracker.send(this, Tracker.RESTORE)
        setContent { FocusTheme { LaunchedEffect(darkTheme) { applyBars() }; Box(Modifier.fillMaxSize().background(Obsidian)) { App() } } }
    }

    private fun applyBars() {
        val clear = AndroidColor.TRANSPARENT
        val bars = if (darkTheme) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        enableEdgeToEdge(bars, bars)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    /** Consume the extra so rotation does not reopen the dialog. */
    private fun readIntent(intent: Intent) {
        if (intent.getBooleanExtra("confirmEnd", false)) confirmEnd = true
        intent.removeExtra("confirmEnd")
    }

    @Composable
    private fun App() {
        val state by Tracker.state.collectAsStateWithLifecycle()
        val sealed by Tracker.sealedId.collectAsStateWithLifecycle()
        var tab by rememberSaveable { mutableStateOf(0) }
        var opened by rememberSaveable { mutableStateOf<Long?>(null) }
        val historyList = rememberLazyListState()
        val prefs = remember { getSharedPreferences("app", MODE_PRIVATE) }
        var setup by rememberSaveable { mutableStateOf(!prefs.getBoolean("onboarding_done", false)) }
        var restricted by remember { mutableStateOf(false) }
        LifecycleResumeEffect(Unit) {
            restricted = !getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
            onPauseOrDispose {}
        }
        LaunchedEffect(confirmEnd) { if (confirmEnd) { tab = 0; opened = null; setup = false } }
        LaunchedEffect(sealed) { if (sealed != null) confirmEnd = false }

        val id = sealed ?: opened
        if (id != null) {
            val flow = remember(id) { dao.observeSessionWithEvents(id) }
            val data by flow.collectAsStateWithLifecycle(null)
            val close: () -> Unit = { if (sealed != null) Tracker.sealedId.value = null else opened = null }
            BackHandler(onBack = close)
            data?.takeIf { it.session.id == id }?.let {
                SummaryScreen(it, if (sealed != null) "Back to Focus" else "Back to History", close)
            }
        } else {
            BackHandler(tab != 0) { tab = 0 }
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars)) {
                    when (tab) {
                        0 -> TimerScreen(state, { action ->
                            if (action == Tracker.START) startForegroundService(
                                Intent(this@MainActivity, com.focuslock.service.StudyTrackingService::class.java)
                                    .setAction(action).putExtra("subject", prefs.getString("selected_subject", "")))
                            else Tracker.send(this@MainActivity, action)
                        }, { confirmEnd = true },
                            restricted, onDoubt = { seconds, at ->
                                startForegroundService(Intent(this@MainActivity, com.focuslock.service.StudyTrackingService::class.java)
                                    .setAction(Tracker.DOUBT).putExtra("limit", seconds).putExtra("at", at))
                            }, onSettings = { setup = true })
                        1 -> AnalyticsScreen(dao)
                        2 -> ExamsScreen(dao)
                        else -> HistoryScreen(dao, historyList) { opened = it }
                    }
                }
                NavBar(tab) { tab = it }
            }
            if (setup) SetupSheet(db, state.session != null) { prefs.edit().putBoolean("onboarding_done", true).apply(); setup = false }
        }
        if (confirmEnd && state.session != null) AlertDialog(
            onDismissRequest = { confirmEnd = false },
            containerColor = Raised,
            title = { Text("End session?") },
            text = { Text(if ((state.session?.activeStudySeconds ?: 0) < 60)
                "Under 1 minute — ending now will discard this session without saving."
                else "The session will be saved and locked.") },
            confirmButton = {
                TextButton({ confirmEnd = false; Tracker.send(this, Tracker.END) }) {
                    Text(if ((state.session?.activeStudySeconds ?: 0) < 60) "Discard" else "End and lock", color = Coral)
                }
            },
            dismissButton = { TextButton({ confirmEnd = false }) { Text("Keep studying", color = Mist) } })
    }
}
