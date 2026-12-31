package com.focuslock.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import com.focuslock.data.local.*
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private fun fields(s: StudySession) = listOf<Pair<String, Any?>>(
    "id" to s.id, "startDate" to s.startDate.toString(), "startedAt" to s.startedAt.toString(),
    "endedAt" to s.endedAt?.toString(), "activeStudySeconds" to s.activeStudySeconds,
    "doubtSolveSeconds" to s.doubtSolveSeconds, "doubtOvertimeSeconds" to s.doubtOvertimeSeconds,
    "doubtGapCount" to s.doubtGapCount, "unlockCount" to s.unlockCount,
    "pickupCount" to s.pickupCount, "focusScore" to s.focusScore,
    "subject" to s.subject)

/** Quotes text so commas and quotes in custom subjects stay in one cell, and blocks formulas. */
private fun cell(v: Any?): String {
    if (v !is String) return v?.toString() ?: ""
    val safe = if (v.isNotEmpty() && v[0] in "=+-@") "'$v" else v
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

private fun csv(all: List<SessionWithEvents>): String {
    val header = fields(all.firstOrNull()?.session ?: StudySession(startedAt = java.time.Instant.EPOCH,
        startDate = LocalDate.ofEpochDay(0))).joinToString(",") { it.first }
    return (listOf(header) + all.map { row -> fields(row.session).joinToString(",") { cell(it.second) } })
        .joinToString("\n")
}

private fun json(all: List<SessionWithEvents>) = JSONObject().put("app", "FocusLock v1.1")
    .put("sessions", JSONArray(all.map { row ->
        JSONObject().apply { fields(row.session).forEach { put(it.first, it.second ?: JSONObject.NULL) } }
            .put("events", JSONArray(row.events.sortedBy { it.occurredAt }.map {
                JSONObject().put("type", it.type.name).put("occurredAt", it.occurredAt.toString())
                    .put("forgiven", it.forgiven)
            }))
    })).toString(2)

@Composable
fun ExportButtons(dao: SessionDao) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    fun save(uri: Uri?, format: (List<SessionWithEvents>) -> String) {
        if (uri == null) return
        scope.launch {
            status = "Exporting…"
            status = runCatching {
                withContext(Dispatchers.IO) {
                    val all = dao.lockedWithEvents()
                    context.contentResolver.openOutputStream(uri, "wt")!!.use {
                        it.write(format(all).toByteArray())
                    }
                    all.size
                }
            }.fold({ "Exported $it sessions." }, { "Export failed. Please try again." })
        }
    }
    val toCsv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { save(it, ::csv) }
    val toJson = rememberLauncherForActivityResult(CreateDocument("application/json")) { save(it, ::json) }
    Row {
        TextButton({ toCsv.launch("focuslock-${LocalDate.now()}.csv") }) { Text("Export CSV") }
        TextButton({ toJson.launch("focuslock-${LocalDate.now()}.json") }) { Text("Export JSON") }
    }
    if (status.isNotEmpty()) Text(status, color = Mist, fontSize = 13.sp)
}
