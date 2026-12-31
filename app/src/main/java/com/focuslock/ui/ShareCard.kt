package com.focuslock.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.focuslock.data.local.StudySession
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun shareSession(context: Context, s: StudySession, score: Int, tier: String, tierColor: Color) {
    // Theme colors are read here, before leaving the UI thread.
    val colors = CardColors(Obsidian.toArgb(), Glass.toArgb(), Raised.toArgb(), Hairline.toArgb(),
        Ink.toArgb(), Mist.toArgb(), Steel.toArgb(), Emerald.toArgb(), tierColor.toArgb())
    val bitmap = withContext(Dispatchers.Default) { render(s, score, tier, colors) }
    val file = withContext(Dispatchers.IO) {
        File(context.cacheDir, "shared/focuslock-session.png").also { out ->
            out.parentFile?.mkdirs()
            out.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri("FocusLock session", uri) // lets the chooser preview it
    context.startActivity(Intent.createChooser(send, "Share session")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}

private class CardColors(val canvas: Int, val card: Int, val raised: Int, val hairline: Int,
    val ink: Int, val mist: Int, val steel: Int, val emerald: Int, val tier: Int)

private fun render(s: StudySession, score: Int, tier: String, c: CardColors): Bitmap {
    val bitmap = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val light = Typeface.create("sans-serif-light", Typeface.NORMAL)
    val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun text(value: String, x: Float, y: Float, size: Float, color: Int,
             face: Typeface = medium, spacing: Float = 0f) {
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.textSize = size
        paint.typeface = face
        paint.letterSpacing = spacing
        paint.textAlign = Paint.Align.CENTER
        paint.fontFeatureSettings = "tnum"
        canvas.drawText(value, x, y, paint)
    }
    fun box(rect: RectF, radius: Float, fill: Int) {
        paint.style = Paint.Style.FILL
        paint.color = fill
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = c.hairline
        canvas.drawRoundRect(rect, radius, radius, paint)
    }

    canvas.drawColor(c.canvas)
    text("FOCUSLOCK", 540f, 110f, 38f, c.ink, spacing = 0.3f)
    val date = DateTimeFormatter.ofPattern("EEE, d MMM yyyy · HH:mm")
        .withZone(ZoneId.systemDefault()).format(s.startedAt)
    text(date, 540f, 170f, 32f, c.steel)
    if (s.subject.isNotBlank()) {
        paint.textSize = 34f
        paint.typeface = medium
        paint.letterSpacing = 0f
        val half = paint.measureText(s.subject) / 2 + 36f
        box(RectF(540f - half, 205f, 540f + half, 273f), 34f, c.card)
        text(s.subject, 540f, 251f, 34f, c.mist)
    }

    val gauge = RectF(290f, 320f, 790f, 820f)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 28f
    paint.strokeCap = Paint.Cap.ROUND
    paint.color = c.raised
    canvas.drawArc(gauge, 135f, 270f, false, paint)
    paint.color = c.tier
    if (score > 0) canvas.drawArc(gauge, 135f, 270f * score.coerceAtMost(100) / 100f, false, paint)
    text("$score", 540f, 615f, 180f, c.ink, light)
    text(tier.uppercase(), 540f, 695f, 36f, c.tier, spacing = 0.25f)

    text(clock(s.activeStudySeconds), 540f, 940f, 140f, c.ink, light)
    text("TOTAL STUDY TIME", 540f, 1000f, 28f, c.steel, spacing = 0.2f)

    box(RectF(70f, 1055f, 1010f, 1230f), 44f, c.card)
    listOf("UNLOCKS" to "${s.unlockCount}", "PICKUPS" to "${s.pickupCount}",
        "DOUBTS" to clock(s.doubtSolveSeconds)).forEachIndexed { i, (label, value) ->
        val x = 227f + i * 313f
        text(value, x, 1140f, 56f, c.ink, light)
        text(label, x, 1192f, 24f, c.steel, spacing = 0.2f)
    }
    text("Session Sealed · FocusLock", 540f, 1300f, 30f, c.emerald)
    return bitmap
}
