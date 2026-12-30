package com.focuslock.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.*
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focuslock.data.local.SessionPhase
import com.focuslock.service.DOUBT_LIMIT
import com.focuslock.service.StudyTrackingService as Tracker
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var confirmEnd by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        confirmEnd = intent.getBooleanExtra("confirmEnd", false)
        Tracker.send(this, Tracker.RESTORE)
        setContent {
            MaterialTheme(darkColorScheme(background = Color(0xFF121416), surface = Color(0xFF121416))) {
                Scaffold { inner -> Screen(Modifier.padding(inner).consumeWindowInsets(inner).safeDrawingPadding()) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("confirmEnd", false)) confirmEnd = true
    }

    private fun time(t: Long) = "%02d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60)

    @Composable
    private fun Screen(modifier: Modifier) {
        val state by Tracker.state.collectAsStateWithLifecycle()
        val s = state.session
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val color = when (s?.phase) {
            SessionPhase.STUDYING -> Color(0xFF34D399)
            SessionPhase.DOUBT_SOLVE -> Color(0xFFFBBF24)
            SessionPhase.PAUSED_DISTRACTION -> Color(0xFFFF7F6E)
            else -> Color.White
        }
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s?.phase?.name?.replace('_', ' ') ?: "IDLE", color = color,
                style = MaterialTheme.typography.headlineSmall)
            Text(time(s?.activeStudySeconds ?: 0), color = color,
                style = MaterialTheme.typography.displayMedium)
            if (s?.phase == SessionPhase.DOUBT_SOLVE) {
                val left = DOUBT_LIMIT - state.doubtElapsed
                Text(if (left >= 0) "Doubt left ${time(left)}" else "Overtime ${time(-left)}", color = color)
            }
            Text("Doubt total ${time(s?.doubtSolveSeconds ?: 0)}, overtime ${time(s?.doubtOvertimeSeconds ?: 0)}")
            Text("Gaps ${s?.doubtGapCount ?: 0}   Unlocks ${s?.unlockCount ?: 0}   Pickups ${s?.pickupCount ?: 0}")

            if (s == null) Action("Start session") { Tracker.send(this@MainActivity, Tracker.START) }
            else {
                if (s.phase == SessionPhase.DOUBT_SOLVE)
                    Action("Done") { Tracker.send(this@MainActivity, Tracker.DONE) }
                else Action("AI Doubt") { Tracker.send(this@MainActivity, Tracker.DOUBT) }
                Action("End session") { confirmEnd = true }
            }

            val exempt = getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(packageName)
            if (!exempt) {
                Text("HyperOS may stop the timer in the background. Allow unrestricted battery use, " +
                    "and also turn on Autostart for FocusLock in the app's settings.")
                OutlinedButton(onClick = {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")))
                }) { Text("Allow background use") }
            }
        }
        if (confirmEnd && s != null) AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("End session?") },
            text = { Text("It will be locked and cannot be edited or deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnd = false
                    Tracker.send(this@MainActivity, Tracker.END)
                }) { Text("End and lock") }
            },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep studying") } })
    }

    @Composable
    private fun Action(label: String, onClick: () -> Unit) =
        Button(onClick, Modifier.fillMaxWidth()) { Text(label) }
}
