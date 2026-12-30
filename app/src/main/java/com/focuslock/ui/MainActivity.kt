package com.focuslock.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.*
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
    private var confirmEnd by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        readIntent(intent)
        Tracker.send(this, Tracker.RESTORE)
        setContent { FocusTheme { Box(Modifier.fillMaxSize().background(Obsidian)) { App() } } }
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
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        LaunchedEffect(sealed) { if (sealed != null) confirmEnd = false }

        val id = sealed
        if (id != null) {
            val flow = remember(id) { dao.observeSessionWithEvents(id) }
            val data by flow.collectAsStateWithLifecycle(null)
            BackHandler { Tracker.sealedId.value = null }
            data?.takeIf { it.session.id == id }?.let { SummaryScreen(it) { Tracker.sealedId.value = null } }
            return
        }
        TimerScreen(state, { Tracker.send(this, it) }, { confirmEnd = true }) { BatteryCard() }
        if (confirmEnd && state.session != null) AlertDialog(
            onDismissRequest = { confirmEnd = false },
            containerColor = Raised,
            title = { Text("End session?") },
            text = { Text("It will be locked and cannot be edited or deleted.", color = Mist) },
            confirmButton = {
                TextButton({ confirmEnd = false; Tracker.send(this, Tracker.END) }) {
                    Text("End and lock", color = Coral)
                }
            },
            dismissButton = { TextButton({ confirmEnd = false }) { Text("Keep studying", color = Mist) } })
    }

    @SuppressLint("BatteryLife")
    @Composable
    private fun BatteryCard() {
        var exempt by remember { mutableStateOf(true) }
        var dismissed by rememberSaveable { mutableStateOf(false) }
        LifecycleResumeEffect(Unit) {
            exempt = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
            onPauseOrDispose {}
        }
        if (exempt || dismissed) return
        GlassCard(Modifier.fillMaxWidth()) {
            Micro("HyperOS battery", Amber)
            Text("Allow background use and turn on Autostart so the timer is not stopped.",
                color = Mist, fontSize = 13.sp)
            Row {
                TextButton({
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")))
                }) { Text("Allow") }
                TextButton({ dismissed = true }) { Text("Dismiss", color = Steel) }
            }
        }
    }
}
