package com.focuslock.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

val Obsidian = Color(0xFF090B0E)
val Glass = Color(0xFF12161C)
val Raised = Color(0xFF181E26)
val Hairline = Color.White.copy(alpha = 0.08f)
val Emerald = Color(0xFF34D399)
val Amber = Color(0xFFFBBF24)
val Coral = Color(0xFFFF6B6B)
val Mist = Color(0xFF94A3B8)
val Steel = Color(0xFF7D8794)

fun numerals(size: TextUnit, weight: FontWeight = FontWeight.Light) =
    TextStyle(color = Color.White, fontSize = size, fontWeight = weight, fontFeatureSettings = "tnum")

fun clock(t: Long): String =
    if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60)
    else "%02d:%02d".format(t / 60, t % 60)

@Composable
fun FocusTheme(content: @Composable () -> Unit) = MaterialTheme(
    darkColorScheme(primary = Emerald, background = Obsidian, surface = Glass,
        onBackground = Color.White, onSurface = Color.White), content = content)

@Composable
fun Micro(text: String, color: Color = Steel, modifier: Modifier = Modifier) =
    Text(text.uppercase(), modifier, color = color, fontSize = 11.sp, letterSpacing = 2.sp,
        fontWeight = FontWeight.Medium)

@Composable
fun GlassCard(modifier: Modifier = Modifier, border: Color = Hairline, content: @Composable ColumnScope.() -> Unit) =
    Surface(modifier, RoundedCornerShape(20.dp), color = Glass, contentColor = Color.White,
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
