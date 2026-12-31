package com.focuslock.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun NavBar(selected: Int, onSelect: (Int) -> Unit) = Surface(color = Glass, border = BorderStroke(1.dp, Hairline)) {
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp)) {
        listOf("Focus", "Analytics", "Exams", "History").forEachIndexed { i, name ->
            val c = if (i == selected) Emerald else Steel
            Column(Modifier.weight(1f).clip(CircleShape).clickable { onSelect(i) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(20.dp)) {
                    val w = size.width
                    val line = 2.dp.toPx()
                    when (i) {
                        0 -> { drawCircle(c, w * .42f, style = Stroke(line)); drawCircle(c, w * .12f) }
                        1 -> listOf(.55f, .2f, .4f).forEachIndexed { n, top ->
                            val x = w * (.2f + n * .3f)
                            drawLine(c, Offset(x, w * .9f), Offset(x, w * top), line * 1.6f)
                        }
                        2 -> {
                            drawRect(c, Offset(w * .12f, w * .2f), androidx.compose.ui.geometry.Size(w * .76f, w * .68f), style = Stroke(line))
                            drawLine(c, Offset(w * .12f, w * .42f), Offset(w * .88f, w * .42f), line)
                            listOf(.34f, .66f).forEach { drawLine(c, Offset(w * it, w * .08f), Offset(w * it, w * .28f), line) }
                        }
                        else -> listOf(.22f, .5f, .78f).forEach {
                            drawLine(c, Offset(w * .12f, w * it), Offset(w * .88f, w * it), line)
                        }
                    }
                }
                Micro(name, c)
            }
        }
    }
}
