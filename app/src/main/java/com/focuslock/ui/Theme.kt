package com.focuslock.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

data class FocusPalette(val canvas: Color, val card: Color, val raised: Color, val hairline: Color,
    val ink: Color, val mist: Color, val steel: Color, val emerald: Color, val amber: Color, val coral: Color)

private val Night = FocusPalette(Color(0xFF090B0E), Color(0xFF12161C), Color(0xFF181E26), Color.White.copy(alpha = 0.08f),
    Color.White, Color(0xFF94A3B8), Color(0xFF7D8794), Color(0xFF34D399), Color(0xFFFBBF24), Color(0xFFFF6B6B))
private val Porcelain = FocusPalette(Color(0xFFF4F6F8), Color.White, Color(0xFFEBF0F5), Color(0xFFE2E8F0),
    Color(0xFF0F172A), Color(0xFF475569), Color(0xFF64748B), Color(0xFF059669), Color(0xFFD97706), Color(0xFFE11D48))

var darkTheme by mutableStateOf(true)
private val active get() = if (darkTheme) Night else Porcelain
val LocalFocusPalette = staticCompositionLocalOf { Night }

// Backed by snapshot state, so draw scopes and composables both update on toggle.
val Obsidian get() = active.canvas
val Glass get() = active.card
val Raised get() = active.raised
val Hairline get() = active.hairline
val Ink get() = active.ink
val Mist get() = active.mist
val Steel get() = active.steel
val Emerald get() = active.emerald
val Amber get() = active.amber
val Coral get() = active.coral

fun numerals(size: TextUnit, weight: FontWeight = FontWeight.Light) =
    TextStyle(color = Ink, fontSize = size, fontWeight = weight, fontFeatureSettings = "tnum")

fun clock(t: Long): String =
    if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60)
    else "%02d:%02d".format(t / 60, t % 60)

@Composable
fun FocusTheme(content: @Composable () -> Unit) {
    val p = active
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    CompositionLocalProvider(LocalFocusPalette provides p) {
        MaterialTheme(base.copy(primary = p.emerald, onPrimary = p.canvas, background = p.canvas,
            surface = p.card, onBackground = p.ink, onSurface = p.ink, onSurfaceVariant = p.mist,
            surfaceContainerLow = p.raised, surfaceContainerHigh = p.raised), content = content)
    }
}

@Composable
fun Micro(text: String, color: Color = Steel, modifier: Modifier = Modifier) =
    Text(text.uppercase(), modifier, color = color, fontSize = 11.sp, letterSpacing = 2.sp,
        fontWeight = FontWeight.Medium)

@Composable
fun GlassCard(modifier: Modifier = Modifier, border: Color = Hairline, content: @Composable ColumnScope.() -> Unit) =
    Surface(modifier, RoundedCornerShape(20.dp), color = Glass, contentColor = Ink,
        border = BorderStroke(1.dp, border)) { Column(Modifier.padding(14.dp), content = content) }

@Composable
fun Stat(label: String, value: String, modifier: Modifier, detail: String? = null) = GlassCard(modifier) {
    Micro(label)
    Spacer(Modifier.height(8.dp))
    Text(value, style = numerals(22.sp), maxLines = 1)
    if (detail != null) Text(detail, color = Steel, style = numerals(11.sp).copy(color = Steel))
}

@Composable
fun PrimaryPill(label: String, color: Color, onClick: () -> Unit) =
    Button(onClick, Modifier.fillMaxWidth().height(58.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Obsidian)) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
