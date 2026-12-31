package com.focuslock.service

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.hardware.*
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.focuslock.R
import com.focuslock.data.local.*
import com.focuslock.ui.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock


/** session == null means IDLE. */
data class TrackerState(val session: StudySession? = null, val doubtElapsed: Long = 0, val doubtLimit: Long = 600)

@AndroidEntryPoint
class StudyTrackingService : LifecycleService(), SensorEventListener {
    @Inject lateinit var dao: SessionDao

    private var s: StudySession? = null
    private val settings by lazy { getSharedPreferences("app", MODE_PRIVATE) }
    private val haptics get() = settings.getBoolean("haptics_enabled", true)
    /** Fixed when a doubt starts, so changing the setting cannot rewrite one in progress. */
    private val limit get() = prefs.getLong("limit", 600)
    private val mutex = Mutex()
    private val prefs by lazy { getSharedPreferences("tracker", MODE_PRIVATE) }
    private val sensors by lazy { getSystemService(SensorManager::class.java) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private var wakeLock: PowerManager.WakeLock? = null
    private var ticker: Job? = null
    private var downSince: Long? = null
    private var liftedSince: Long? = null
    private var doubtDownSince: Long? = null
    private var last: FloatArray? = null
    private var flatNow = true
    private var lastTick = 0L
    private var carryMs = 0L
    private var shown = ""

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = act {
            val phase = s?.phase
            if (phase == SessionPhase.STUDYING || phase == SessionPhase.PAUSED_DISTRACTION) {
                // A fast fingerprint unlock can beat the 1.5 s lift timer.
                if (phase == SessionPhase.STUDYING && !flatNow) distract(EventType.PICKUP)
                distract(EventType.UNLOCK)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(
            NotificationChannel("track", "Study timer", NotificationManager.IMPORTANCE_LOW))
        notifications.createNotificationChannel(
            NotificationChannel("alert", "Doubts time up", NotificationManager.IMPORTANCE_HIGH))
        // USER_PRESENT is a protected broadcast sent from outside this app.
        ContextCompat.registerReceiver(this, unlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val type = if (Build.VERSION.SDK_INT >= 34)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 1, notification(), type)
        val action = intent?.action
        act {
            if (s == null) restore()
            when (action) {
                START -> if (s == null) start()
                DOUBT -> startDoubt(intent)
                DONE -> endDoubt(SessionPhase.WAITING_FOR_PHONE_DOWN)
                END -> end()
            }
            if (s == null) {
                ServiceCompat.stopForeground(this@StudyTrackingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            } else run()
        }
        return START_STICKY
    }

    /** Every state change goes through one lock, in arrival order. */
    private fun act(block: suspend () -> Unit) {
        lifecycleScope.launch { mutex.withLock { block(); publish() } }
    }

    private suspend fun start() {
        val now = Instant.now()
        val new = StudySession(startedAt = now, startDate = LocalDate.now())
        s = new.copy(id = dao.insertSession(new))
        prefs.edit().clear().apply()
        sealedId.value = null
    }

    private suspend fun restore() {
        val saved = dao.activeSession() ?: return
        s = saved
        // Time while the process was dead is not counted as study.
        if (saved.phase == SessionPhase.STUDYING) move(SessionPhase.PAUSED_DISTRACTION)
    }

    private fun run() {
        if (ticker != null) return
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "focuslock:session")
            .apply { acquire(16 * 60 * 60 * 1000L) }
        sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        lastTick = SystemClock.elapsedRealtime()
        ticker = lifecycleScope.launch {
            while (isActive) { delay(250); act { tick() } }
        }
    }

    override fun onSensorChanged(e: SensorEvent) {
        val (x, y, z) = e.values
        val moved = last?.let { abs(x - it[0]) + abs(y - it[1]) + abs(z - it[2]) } ?: 0f
        last = e.values.clone()
        val now = SystemClock.elapsedRealtime()
        val flat = abs(z) > 8.8f && abs(x) < 2.5f && abs(y) < 2.5f
        flatNow = flat
        downSince = if (flat && moved < 0.6f) downSince ?: now else null
        liftedSince = if (!flat || moved > 2.5f) liftedSince ?: now else null
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private suspend fun tick() {
        val cur = s ?: return
        val now = SystemClock.elapsedRealtime()
        carryMs += now - lastTick
        lastTick = now
        val seconds = carryMs / 1000
        carryMs %= 1000
        val locked = !getSystemService(PowerManager::class.java).isInteractive ||
            getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val down = locked && downSince?.let { now - it >= 3000 } == true

        when (cur.phase) {
            SessionPhase.WAITING_FOR_PHONE_DOWN, SessionPhase.PAUSED_DISTRACTION ->
                if (down) study()
            SessionPhase.STUDYING -> {
                if (liftedSince?.let { now - it > 1500 } == true) distract(EventType.PICKUP)
                else if (seconds > 0) save(cur.copy(activeStudySeconds = cur.activeStudySeconds + seconds))
            }
            SessionPhase.DOUBT_SOLVE -> {
                updateDoubt()
                if (doubtElapsed() >= limit && !prefs.getBoolean("alerted", false)) timeUp()
                doubtDownSince = if (down) doubtDownSince ?: now else null
                if (doubtDownSince?.let { now - it > 10_000 } == true) {
                    endDoubt(SessionPhase.STUDYING)
                }
            }
            SessionPhase.ENDED -> Unit
        }
    }

    private suspend fun save(new: StudySession) { s = new; dao.updateSession(new) }
    private suspend fun move(phase: SessionPhase) { s?.let { save(it.copy(phase = phase)) } }
    private suspend fun log(type: EventType) {
        s?.let { dao.insertEvent(SessionEvent(sessionId = it.id, type = type, occurredAt = Instant.now())) }
    }

    private suspend fun study() {
        move(SessionPhase.STUDYING)
        log(EventType.STUDY_STARTED)
        liftedSince = null
        carryMs = 0
        vibrate(80)
    }

    private suspend fun distract(type: EventType) {
        val id = s?.id ?: return
        val wasStudying = s?.phase == SessionPhase.STUDYING
        move(SessionPhase.PAUSED_DISTRACTION)
        dao.recordDistraction(id, type, Instant.now())
        s = dao.session(id)
        downSince = null
        if (wasStudying) vibrate(300)
    }

    private fun doubtElapsed() =
        (System.currentTimeMillis() - prefs.getLong("doubtStart", System.currentTimeMillis())) / 1000

    private suspend fun updateDoubt() {
        val cur = s ?: return
        val elapsed = doubtElapsed()
        save(cur.copy(
            doubtSolveSeconds = prefs.getLong("doubtBase", 0) + elapsed,
            doubtOvertimeSeconds = prefs.getLong("overBase", 0) + maxOf(elapsed - limit, 0)))
    }

    private suspend fun startDoubt(intent: Intent?) {
        val id = s?.id ?: return
        if (s?.phase == SessionPhase.DOUBT_SOLVE) return
        // The picker sends its opening time, so choosing a duration doesn't use up the 30 s grace.
        val at = intent?.getLongExtra("at", 0) ?: 0
        dao.forgive(id, if (at > 0) Instant.ofEpochMilli(at) else Instant.now())
        val picked = intent?.getLongExtra("limit", 0) ?: 0
        if (picked > 0) settings.edit().putLong("doubt_limit_seconds", picked).apply()
        val cur = dao.session(id) ?: return
        prefs.edit().clear()
            .putLong("limit", settings.getLong("doubt_limit_seconds", 600))
            .putLong("doubtStart", System.currentTimeMillis())
            .putLong("doubtBase", cur.doubtSolveSeconds)
            .putLong("overBase", cur.doubtOvertimeSeconds).apply()
        save(cur.copy(phase = SessionPhase.DOUBT_SOLVE, doubtGapCount = cur.doubtGapCount + 1))
        log(EventType.DOUBT_STARTED)
        doubtDownSince = null
    }

    private suspend fun endDoubt(next: SessionPhase) {
        if (s?.phase != SessionPhase.DOUBT_SOLVE) return
        updateDoubt()
        log(EventType.DOUBT_ENDED)
        notifications.cancel(2)
        downSince = null
        if (next == SessionPhase.STUDYING) study() else move(next)
    }

    private suspend fun end() {
        val id = s?.id ?: return
        if (s?.phase == SessionPhase.DOUBT_SOLVE) updateDoubt()
        if ((s?.activeStudySeconds ?: 0) < 60) {
            dao.deleteDraftEvents(id)
            dao.deleteDraft(id)
            sealedId.value = null
            s = null
            release()
            notifications.cancel(2)
            return
        }
        // Unlocking just to end the session is not a distraction (same 30 s window as Doubts).
        dao.forgive(id, Instant.now())
        s = dao.session(id) ?: s
        log(EventType.SESSION_ENDED) // must precede the lock
        s?.let {
            save(it.copy(phase = SessionPhase.ENDED, endedAt = Instant.now(), isLocked = true,
                focusScore = focusScore(it)))
        }
        sealedId.value = id
        s = null
        release()
        notifications.cancel(2)
    }

    private fun publish() {
        val doubt = if (s?.phase == SessionPhase.DOUBT_SOLVE) doubtElapsed() else 0
        mutableState.value = TrackerState(s, doubt, limit)
        val key = s?.phase?.name ?: return
        if (key != shown) { shown = key; notifications.notify(1, notification()) }
    }

    private fun service(action: String) = PendingIntent.getForegroundService(this, action.hashCode(),
        Intent(this, StudyTrackingService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE)

    private fun open(confirmEnd: Boolean) = PendingIntent.getActivity(this, if (confirmEnd) 1 else 0,
        Intent(this, MainActivity::class.java).putExtra("confirmEnd", confirmEnd)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun notification(): Notification {
        val doubt = s?.phase == SessionPhase.DOUBT_SOLVE
        val builder = NotificationCompat.Builder(this, "track")
            .setSmallIcon(R.drawable.ic_focus)
            .setContentTitle("FocusLock")
            .setContentText(if (doubt) "DOUBTS" else s?.phase?.name?.replace('_', ' ') ?: "Starting")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open(false))
            .addAction(0, if (doubt) "Done" else "Doubts", service(if (doubt) DONE else DOUBT))
            .addAction(0, "End session", open(true))
        val now = System.currentTimeMillis()
        val left = limit - if (doubt) doubtElapsed() else 0
        val base = when {
            s?.phase == SessionPhase.STUDYING -> now - (s?.activeStudySeconds ?: 0) * 1000
            doubt -> now + left * 1000 // past time once overdue, so it counts up
            else -> null
        }
        if (base == null) builder.setShowWhen(false)
        else builder.setWhen(base).setShowWhen(true).setUsesChronometer(true)
            .setChronometerCountDown(doubt && left > 0)
        return builder.build()
    }

    private fun timeUp() {
        prefs.edit().putBoolean("alerted", true).apply()
        notifications.notify(2, NotificationCompat.Builder(this, "alert")
            .setSmallIcon(R.drawable.ic_focus)
            .setContentTitle("Doubts time is up")
            .setSilent(!haptics)
            .setContentText("Put the phone down to resume studying.")
            .setContentIntent(open(false))
            .addAction(0, "Done", service(DONE))
            .build())
        vibrate(1000)
        notifications.notify(1, notification())
    }

    @Suppress("DEPRECATION")
    private fun vibrate(ms: Long) {
        if (haptics) getSystemService(Vibrator::class.java).vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun release() {
        ticker?.cancel(); ticker = null
        shown = ""
        sensors.unregisterListener(this)
        wakeLock?.let { if (it.isHeld) it.release() }
    }

    override fun onDestroy() {
        release()
        unregisterReceiver(unlockReceiver)
        super.onDestroy()
    }

    companion object {
        const val START = "start"
        const val DOUBT = "doubt"
        const val DONE = "done"
        const val END = "end"
        const val RESTORE = "restore"
        private val mutableState = MutableStateFlow(TrackerState())
        val state = mutableState.asStateFlow()
        /** The session just sealed; the UI shows its summary until dismissed. */
        val sealedId = MutableStateFlow<Long?>(null)

        fun send(context: Context, action: String) = ContextCompat.startForegroundService(
            context, Intent(context, StudyTrackingService::class.java).setAction(action))
    }
}
