package com.ironfrog.tracker.bag

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.ironfrog.tracker.IronFrogApplication
import com.ironfrog.tracker.MainActivity
import com.ironfrog.tracker.R
import com.ironfrog.tracker.data.BagPreset
import com.ironfrog.tracker.data.BagSession
import com.ironfrog.tracker.health.HealthManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

/**
 * Runs the heavy bag timer as a foreground service, so the bells keep ringing
 * with the screen off or locked.
 */
class BagService : Service() {

    companion object {
        private const val ACTION_START = "start"
        private const val ACTION_PAUSE = "pause"
        private const val ACTION_RESUME = "resume"
        private const val ACTION_STOP = "stop"
        private const val CHANNEL = "bag_timer"
        private const val NOTE_ID = 42
        @Volatile private var pending: BagPreset? = null

        fun start(ctx: Context, preset: BagPreset) {
            pending = preset
            ctx.startForegroundService(Intent(ctx, BagService::class.java).setAction(ACTION_START))
        }
        fun pause(ctx: Context) = send(ctx, ACTION_PAUSE)
        fun resume(ctx: Context) = send(ctx, ACTION_RESUME)
        fun stop(ctx: Context) = send(ctx, ACTION_STOP)
        private fun send(ctx: Context, action: String) {
            if (BagTimer.state.value.phase in listOf(Phase.Prep, Phase.Round, Phase.Rest)) {
                ctx.startService(Intent(ctx, BagService::class.java).setAction(action))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null
    private var sounds: SoundPool? = null
    private val ids = mutableMapOf<String, Int>()
    private var wake: PowerManager.WakeLock? = null

    private var preset: BagPreset? = null
    private var segments: List<Segment> = emptyList()
    private var startRealtime = 0L
    private var startWall = 0L
    @Volatile private var pausedAt: Long? = null
    @Volatile private var pausedTotal = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> begin()
            ACTION_PAUSE -> if (pausedAt == null) { pausedAt = SystemClock.elapsedRealtime(); publish(force = true) }
            ACTION_RESUME -> pausedAt?.let { pausedTotal += SystemClock.elapsedRealtime() - it; pausedAt = null; publish(force = true) }
            ACTION_STOP -> finish(early = true)
            else -> if (preset == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun begin() {
        val p = pending ?: run { stopSelf(); return }
        pending = null
        loop?.cancel()
        preset = p
        segments = schedule(p)
        startRealtime = SystemClock.elapsedRealtime()
        startWall = System.currentTimeMillis()
        pausedAt = null; pausedTotal = 0

        createChannel()
        ServiceCompat.startForeground(
            this, NOTE_ID, note("Get ready", mmss(p.prepSec.toLong())),
            if (android.os.Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        wake = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "IronFrog:bag").apply { acquire((totalSec(p) + p.prepSec + 600) * 1000L) }
        loadSounds()

        var lastIndex = -1
        var warned = false
        var lastBeep = -1L
        BagTimer.mutable.value = BagState(preset = p, phase = Phase.Prep)
        loop = scope.launch {
            while (true) {
                val active = activeMs()
                var acc = 0L
                var idx = segments.size
                for ((i, s) in segments.withIndex()) {
                    if (active < acc + s.ms) { idx = i; break }
                    acc += s.ms
                }
                if (idx >= segments.size) { play("bell_three"); buzz(600); finish(early = false); break }
                val seg = segments[idx]
                val left = acc + seg.ms - active
                if (idx != lastIndex) {
                    when (seg.phase) {
                        Phase.Round -> { play("bell_one"); buzz(400) }
                        Phase.Rest -> { play("bell_three"); buzz(600) }
                        else -> Unit
                    }
                    lastIndex = idx; warned = false; lastBeep = -1
                }
                if (seg.phase == Phase.Round && !warned && p.warnSec > 0 && seg.ms > p.warnSec * 2000L && left <= p.warnSec * 1000L) {
                    play("clapper"); warned = true
                }
                if (seg.phase == Phase.Prep || seg.phase == Phase.Rest) {
                    val sec = (left + 999) / 1000
                    if (sec in 1..3 && sec != lastBeep) { play("beep"); lastBeep = sec }
                }
                val roundsDone = segments.take(idx).count { it.phase == Phase.Round }
                BagTimer.mutable.value = BagState(
                    preset = p, phase = seg.phase, round = seg.round, leftMs = left, phaseMs = seg.ms,
                    paused = pausedAt != null, roundsDone = roundsDone, elapsedMs = active,
                )
                publish()
                delay(100)
            }
        }
    }

    private fun activeMs(): Long {
        val now = pausedAt ?: SystemClock.elapsedRealtime()
        return now - startRealtime - pausedTotal
    }

    private var lastNoteSec = -1L
    private fun publish(force: Boolean = false) {
        val s = BagTimer.state.value
        val sec = (s.leftMs + 999) / 1000
        if (!force && sec == lastNoteSec) return
        lastNoteSec = sec
        val title = when (s.phase) {
            Phase.Prep -> "Get ready"
            Phase.Round -> "Round ${s.round} of ${s.preset?.rounds ?: 0}"
            Phase.Rest -> "Rest · round ${s.round + 1} next"
            else -> "Heavy bag"
        } + if (pausedAt != null) " · paused" else ""
        getSystemService(NotificationManager::class.java).notify(NOTE_ID, note(title, mmss(sec)))
        if (force) BagTimer.mutable.value = s.copy(paused = pausedAt != null)
    }

    private fun finish(early: Boolean) {
        val p = preset ?: run { stopSelf(); return }
        loop?.let { if (it.isActive && early) it.cancel() }
        val s = BagTimer.state.value
        val done = if (early) s.roundsDone else p.rounds
        val end = System.currentTimeMillis()
        var saved = false
        if (done > 0) {
            val session = BagSession(
                id = UUID.randomUUID().toString(), date = LocalDate.now().toString(), presetName = p.name,
                roundsDone = done, roundsPlanned = p.rounds, roundSec = p.roundSec, restSec = p.restSec,
                startedAt = startWall, finishedAt = end,
            )
            val repo = (application as IronFrogApplication).repo
            repo.addBagSession(session)
            saved = true
            scope.launch {
                val hm = HealthManager(applicationContext)
                if (hm.canWrite()) hm.writeBoxing(session).onSuccess { repo.markBagSent(session.id) }
            }
        }
        BagTimer.mutable.value = s.copy(phase = Phase.Done, roundsDone = done, leftMs = 0, paused = false, saved = saved)
        preset = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        // Let the final bell ring out before letting go of the sounds.
        scope.launch { delay(3500); stopSelf() }
    }

    override fun onDestroy() {
        loop?.cancel()
        sounds?.release(); sounds = null
        wake?.let { if (it.isHeld) it.release() }
        scope.cancel()
        super.onDestroy()
    }

    private fun loadSounds() {
        if (sounds != null) return
        val pool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            ).build()
        ids["bell_one"] = pool.load(this, R.raw.bell_one, 1)
        ids["bell_three"] = pool.load(this, R.raw.bell_three, 1)
        ids["clapper"] = pool.load(this, R.raw.clapper, 1)
        ids["beep"] = pool.load(this, R.raw.beep, 1)
        sounds = pool
    }

    private fun play(name: String) { ids[name]?.let { sounds?.play(it, 1f, 1f, 1, 0, 1f) } }

    private fun buzz(ms: Long) {
        runCatching {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
                .vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Heavy bag timer", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows the round clock while the bag timer runs"
                setShowBadge(false)
            })
        }
    }

    private fun note(title: String, text: String): Notification {
        fun svc(action: String, code: Int) = PendingIntent.getService(
            this, code, Intent(this, BagService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).putExtra("tab", "Bag").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val paused = pausedAt != null
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_bag_note)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .addAction(0, if (paused) "Resume" else "Pause", svc(if (paused) ACTION_RESUME else ACTION_PAUSE, 1))
            .addAction(0, "Stop", svc(ACTION_STOP, 2))
            .build()
    }
}
