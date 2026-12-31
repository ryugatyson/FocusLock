package com.focuslock.ui

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import java.time.LocalDate
import kotlin.math.*

@Composable
fun ThemeCard() {
    val prefs = LocalContext.current.getSharedPreferences("app", Context.MODE_PRIVATE)
    val x by animateFloatAsState(if (darkTheme) 1f else 0f, label = "theme")
    GlassCard(Modifier.fillMaxWidth().clickable {
        darkTheme = !darkTheme
        prefs.edit().putBoolean("dark_theme", darkTheme).apply()
    }) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("App Theme")
            Canvas(Modifier.size(64.dp, 32.dp)) {
                val r = size.height / 2
                drawRoundRect(if (darkTheme) Color(0xFF334155) else Color(0xFFCBD5E1), cornerRadius = CornerRadius(r))
                val c = Offset(r + (size.width - 2 * r) * x, r)
                val thumb = if (darkTheme) Color(0xFF6366F1) else Color(0xFFF59E0B)
                drawCircle(thumb, r * .82f, c)
                if (darkTheme) {
                    drawCircle(Color.White, r * .45f, c)
                    drawCircle(thumb, r * .39f, c + Offset(r * .24f, -r * .2f))
                } else {
                    drawCircle(Color.White, r * .25f, c)
                    repeat(8) {
                        val d = Offset(cos(it * PI / 4).toFloat(), sin(it * PI / 4).toFloat())
                        drawLine(Color.White, c + d * (r * .4f), c + d * (r * .58f), r * .11f, StrokeCap.Round)
                    }
                }
            }
        }
    }
}

@Composable
fun HapticsCard() {
    val prefs = LocalContext.current.getSharedPreferences("app", Context.MODE_PRIVATE)
    var on by remember { mutableStateOf(prefs.getBoolean("haptics_enabled", true)) }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Vibration / Haptics")
            Switch(on, { on = it; prefs.edit().putBoolean("haptics_enabled", it).apply() })
        }
    }
}
