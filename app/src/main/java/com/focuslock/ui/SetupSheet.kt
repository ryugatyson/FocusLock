package com.focuslock.ui

import android.Manifest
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
fun SetupSheet(onDone: () -> Unit) {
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

    ModalBottomSheet(onDone, containerColor = Raised, contentColor = androidx.compose.ui.graphics.Color.White,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp, 0.dp, 20.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Initial setup", style = numerals(24.sp))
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
            PrimaryPill("Done", Emerald, onDone)
        }
    }
}
