package com.focuslock.ui

import android.Manifest
import com.focuslock.data.local.FocusDatabase
import com.focuslock.data.local.resetAllHistory
import com.focuslock.service.StudyTrackingService
import kotlinx.coroutines.launch
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

private fun Context.tryStart(intent: Intent) = runCatching { startActivity(intent) }.isSuccess

private fun Context.appInfo() =
    tryStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

private fun Context.autostart() {
    val screens = listOf(
        "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
        "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.letv.android.letvsafe" to "com.letv.android.letvsafe.AutobootManageActivity",
        "com.asus.mobilemanager" to "com.asus.mobilemanager.autostart.AutoStartActivity")
    if (screens.none { (pkg, cls) -> tryStart(Intent().setComponent(ComponentName(pkg, cls))) }) appInfo()
}

@SuppressLint("BatteryLife")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupSheet(db: FocusDatabase, active: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    var notify by remember { mutableStateOf(false) }
    var battery by remember { mutableStateOf(false) }
    fun refresh() {
        notify = NotificationManagerCompat.from(context).areNotificationsEnabled()
        battery = context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName)
    }
    LifecycleResumeEffect(Unit) { refresh(); onPauseOrDispose {} }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh()
        // Denied for good: Android shows no prompt, so send the user to App Info.
        if (!granted) context.appInfo()
    }

    ModalBottomSheet(onDone, containerColor = Raised, contentColor = Ink,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp, 0.dp, 20.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Settings & setup", style = numerals(24.sp))
            ThemeCard()
            GlassCard(Modifier.fillMaxWidth()) {
                Micro(if (notify) "1 · Notifications · On" else "1 · Notifications · Off",
                    if (notify) Emerald else Amber)
                if (!notify) TextButton({
                    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else context.appInfo()
                }) { Text("Allow notifications") }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Micro(if (battery) "2 · Battery · Unrestricted" else "2 · Battery · Restricted",
                    if (battery) Emerald else Amber)
                Text("Xiaomi: App Info → Battery → No restrictions.", color = Mist, fontSize = 13.sp)
                if (!battery) TextButton({
                    if (!context.tryStart(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}")))) context.appInfo()
                }) { Text("Allow background use") }
                TextButton({ context.appInfo() }) { Text("Open App Battery / App Info") }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Micro("3 · Autostart", Mist)
                Text("Switch on FocusLock in the Autostart list.", color = Mist, fontSize = 13.sp)
                TextButton({ context.autostart() }) { Text("Enable Autostart") }
            }
            HapticsCard()
            DoubtAlertCard()
            AutoDndCard()
            StreakCard()
            var confirm by remember { mutableStateOf(false) }
            var typed by remember { mutableStateOf("") }
            var status by remember { mutableStateOf("") }
            val scope = rememberCoroutineScope()
            GlassCard(Modifier.fillMaxWidth()) {
                Micro("Data & Danger Zone", Mist)
                ExportButtons(db.sessionDao())
                TextButton({ typed = ""; confirm = true }, enabled = !active) {
                    Text("Reset All History")
                }
                if (active) Text("End your active session before resetting.", color = Mist, fontSize = 13.sp)
                if (status.isNotEmpty()) Text(status, color = Mist, fontSize = 13.sp)
            }
            if (confirm) AlertDialog(
                onDismissRequest = { confirm = false },
                title = { Text("Erase all history?") },
                text = { OutlinedTextField(typed, { typed = it }, label = { Text("Type RESET") }, singleLine = true) },
                confirmButton = {
                    TextButton({
                        confirm = false
                        scope.launch {
                            status = runCatching {
                                resetAllHistory(db)
                                StudyTrackingService.sealedId.value = null
                            }.fold({ "History erased." }, { "Reset failed." })
                        }
                    }, enabled = typed.trim() == "RESET" && !active) { Text("Erase", color = Coral) }
                },
                dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } })
            PrimaryPill("Done", Emerald, onDone)
            Text("FocusLock v1.2", Modifier.align(Alignment.CenterHorizontally), color = Steel, fontSize = 12.sp)
        }
    }
}
