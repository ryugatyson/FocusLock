package com.focuslock.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

@Dao
abstract class SessionDao {
    @Query("DELETE FROM session_events WHERE sessionId = :id")
    abstract suspend fun deleteDraftEvents(id: Long)
    @Query("DELETE FROM study_sessions WHERE id = :id AND isLocked = 0")
    abstract suspend fun deleteDraft(id: Long)
    @Query("SELECT DISTINCT startDate FROM study_sessions WHERE isLocked = 1 ORDER BY startDate DESC")
    abstract fun observeStudyDates(): kotlinx.coroutines.flow.Flow<List<java.time.LocalDate>>
    @Transaction
    @Query("SELECT * FROM study_sessions WHERE isLocked = 1 ORDER BY startedAt")
    abstract suspend fun lockedWithEvents(): List<SessionWithEvents>
    @Query("SELECT COALESCE(SUM(activeStudySeconds),0) FROM study_sessions WHERE startDate = :day")
    abstract suspend fun studySecondsOn(day: LocalDate): Long
    @Query("""SELECT CASE WHEN TRIM(subject) = '' THEN 'Untagged' ELSE subject END AS name,
              SUM(activeStudySeconds) AS studySeconds FROM study_sessions
              WHERE isLocked = 1 AND startDate BETWEEN :from AND :to
              GROUP BY name ORDER BY studySeconds DESC""")
    abstract fun observeBySubject(from: LocalDate, to: LocalDate): Flow<List<SubjectStudy>>

    @Insert abstract suspend fun insertSession(session: StudySession): Long
    @Update abstract suspend fun updateSession(session: StudySession)
    @Insert abstract suspend fun insertEvent(event: SessionEvent): Long

    @Query("SELECT * FROM study_sessions WHERE id = :id")
    abstract suspend fun session(id: Long): StudySession?

    /** Used to restore the service if the process is killed. */
    @Query("SELECT * FROM study_sessions WHERE isLocked = 0 ORDER BY id DESC LIMIT 1")
    abstract suspend fun activeSession(): StudySession?

    @Query("SELECT * FROM study_sessions WHERE isLocked = 0 ORDER BY id DESC LIMIT 1")
    abstract fun observeActiveSession(): Flow<StudySession?>

    @Query("SELECT * FROM study_sessions WHERE isLocked = 1 ORDER BY startedAt DESC")
    abstract fun observeAllLockedSessions(): Flow<List<StudySession>>

    @Transaction
    @Query("SELECT * FROM study_sessions WHERE id = :id")
    abstract fun observeSessionWithEvents(id: Long): Flow<SessionWithEvents?>

    @Query("""SELECT * FROM study_sessions WHERE isLocked = 1
              AND startDate BETWEEN :from AND :to ORDER BY startedAt DESC""")
    abstract fun observeSessions(from: LocalDate, to: LocalDate): Flow<List<StudySession>>

    @Query("""SELECT COALESCE(SUM(activeStudySeconds),0) AS studySeconds,
              COALESCE(SUM(doubtSolveSeconds),0) AS doubtSeconds,
              COALESCE(SUM(unlockCount),0) AS unlocks,
              COALESCE(SUM(pickupCount),0) AS pickups,
              COUNT(DISTINCT startDate) AS activeDays
              FROM study_sessions WHERE isLocked = 1 AND startDate BETWEEN :from AND :to""")
    abstract fun observeTotals(from: LocalDate, to: LocalDate): Flow<PeriodTotals>

    @Query("""SELECT startDate, SUM(activeStudySeconds) AS studySeconds FROM study_sessions
              WHERE isLocked = 1 AND startDate BETWEEN :from AND :to
              GROUP BY startDate ORDER BY startDate""")
    abstract fun observeDaily(from: LocalDate, to: LocalDate): Flow<List<DailyStudy>>

    @Query("""SELECT * FROM session_events WHERE sessionId = :sessionId AND type = :type
              AND forgiven = 0 AND occurredAt >= :since ORDER BY occurredAt DESC, id DESC LIMIT 1""")
    protected abstract suspend fun latestEvent(sessionId: Long, type: EventType, since: Instant): SessionEvent?

    @Query("UPDATE session_events SET forgiven = 1 WHERE id = :id")
    protected abstract suspend fun markForgiven(id: Long)

    @Query("UPDATE study_sessions SET unlockCount = MAX(unlockCount - 1, 0) WHERE id = :id")
    protected abstract suspend fun decrementUnlocks(id: Long)

    @Query("UPDATE study_sessions SET pickupCount = MAX(pickupCount - 1, 0) WHERE id = :id")
    protected abstract suspend fun decrementPickups(id: Long)

    @Query("UPDATE study_sessions SET unlockCount = unlockCount + 1 WHERE id = :id")
    protected abstract suspend fun incrementUnlocks(id: Long)

    @Query("UPDATE study_sessions SET pickupCount = pickupCount + 1 WHERE id = :id")
    protected abstract suspend fun incrementPickups(id: Long)

    @Transaction
    open suspend fun recordDistraction(sessionId: Long, type: EventType, at: Instant) {
        require(type == EventType.UNLOCK || type == EventType.PICKUP)
        insertEvent(SessionEvent(sessionId = sessionId, type = type, occurredAt = at))
        if (type == EventType.UNLOCK) incrementUnlocks(sessionId) else incrementPickups(sessionId)
    }

    /** Doubts or End: revert one unlock and its pickup if within 30 s of the unlock. */
    @Transaction
    open suspend fun forgive(sessionId: Long, now: Instant): Boolean {
        val unlock = latestEvent(sessionId, EventType.UNLOCK, now.minusSeconds(30)) ?: return false
        markForgiven(unlock.id)
        decrementUnlocks(sessionId)
        latestEvent(sessionId, EventType.PICKUP, unlock.occurredAt.minusSeconds(30))?.let {
            markForgiven(it.id)
            decrementPickups(sessionId)
        }
        return true
    }
}
