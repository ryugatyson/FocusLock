package com.focuslock.data.local

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The only path that removes locked rows. Triggers are restored in the same transaction. */
suspend fun resetAllHistory(db: FocusDatabase) = withContext(Dispatchers.IO) {
    val sql = db.openHelper.writableDatabase
    sql.beginTransaction()
    try {
        try {
            sql.execSQL("DROP TRIGGER IF EXISTS session_no_delete")
            sql.execSQL("DROP TRIGGER IF EXISTS event_no_delete")
            sql.execSQL("DELETE FROM session_events")
            sql.execSQL("DELETE FROM study_sessions")
            runCatching {
                sql.execSQL("DELETE FROM sqlite_sequence WHERE name IN ('session_events','study_sessions')")
            }
        } finally {
            LockTriggers.onOpen(sql)
        }
        sql.setTransactionSuccessful()
    } finally {
        sql.endTransaction()
    }
    db.invalidationTracker.refreshVersionsAsync()
}
