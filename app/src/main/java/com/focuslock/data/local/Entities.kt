package com.focuslock.data.local

import androidx.room.*
import java.time.Instant
import java.time.LocalDate

enum class SessionPhase { WAITING_FOR_PHONE_DOWN, STUDYING, PAUSED_DISTRACTION, DOUBT_SOLVE, ENDED }

enum class EventType { PICKUP, UNLOCK, STUDY_STARTED, DOUBT_STARTED, DOUBT_ENDED, SESSION_ENDED }

@Entity(tableName = "study_sessions", indices = [Index("startDate"), Index("isLocked")])
data class StudySession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Instant,
    val startDate: LocalDate,            // local date at start; used by analytics
    val endedAt: Instant? = null,
    val phase: SessionPhase = SessionPhase.WAITING_FOR_PHONE_DOWN,
    val activeStudySeconds: Long = 0,
    val doubtSolveSeconds: Long = 0,
    val doubtOvertimeSeconds: Long = 0,
    val doubtGapCount: Int = 0,
    val unlockCount: Int = 0,
    val pickupCount: Int = 0,
    val focusScore: Int? = null,
    val isLocked: Boolean = false,
    @ColumnInfo(defaultValue = "") val subject: String = ""
)

@Entity(
    tableName = "session_events",
    foreignKeys = [ForeignKey(
        entity = StudySession::class, parentColumns = ["id"],
        childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("sessionId")]
)
data class SessionEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val type: EventType,
    val occurredAt: Instant,
    val forgiven: Boolean = false       // kept for audit, hidden from counts/timeline
)

data class SessionWithEvents(
    @Embedded val session: StudySession,
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    val events: List<SessionEvent>
)

data class PeriodTotals(
    val studySeconds: Long, val doubtSeconds: Long,
    val unlocks: Int, val pickups: Int, val activeDays: Int
)

data class DailyStudy(val startDate: LocalDate, val studySeconds: Long)

data class SubjectStudy(val name: String, val studySeconds: Long)
