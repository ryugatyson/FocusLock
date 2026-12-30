package com.focuslock.service

import com.focuslock.data.local.StudySession
import kotlin.math.roundToInt

fun focusScore(s: StudySession): Int {
    val study = s.activeStudySeconds
    if (study == 0L) return 0
    val base = (100.0 * study / (study + s.doubtOvertimeSeconds)).roundToInt()
    return (base - 5 * s.unlockCount - 3 * s.pickupCount).coerceIn(0, 100)
}
