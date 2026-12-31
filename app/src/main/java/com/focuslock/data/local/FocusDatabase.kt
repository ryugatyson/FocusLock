package com.focuslock.data.local

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [StudySession::class, SessionEvent::class], version = 2, exportSchema = true)
@TypeConverters(Converters::class)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
}

/** Adds one column in place; existing rows, including locked ones, get ''. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE study_sessions ADD COLUMN subject TEXT NOT NULL DEFAULT ''")
    }
}

/** Immutability enforced by SQLite itself, not just by the UI. */
object LockTriggers : RoomDatabase.Callback() {
    private fun locked(id: String) =
        "EXISTS (SELECT 1 FROM study_sessions WHERE id = $id AND isLocked = 1)"

    private val triggers = listOf(
        Triple("session_no_replace", "INSERT ON study_sessions", locked("NEW.id")),
        Triple("session_no_update", "UPDATE ON study_sessions", "OLD.isLocked = 1"),
        Triple("session_no_delete", "DELETE ON study_sessions", "OLD.isLocked = 1"),
        Triple("event_no_insert", "INSERT ON session_events", locked("NEW.sessionId")),
        Triple("event_no_update", "UPDATE ON session_events",
            "${locked("OLD.sessionId")} OR ${locked("NEW.sessionId")}"),
        Triple("event_no_delete", "DELETE ON session_events", locked("OLD.sessionId"))
    )

    override fun onOpen(db: SupportSQLiteDatabase) {
        triggers.forEach { (name, event, condition) ->
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS $name BEFORE $event WHEN $condition " +
                "BEGIN SELECT RAISE(ABORT, 'Session is locked'); END"
            )
        }
    }
}
