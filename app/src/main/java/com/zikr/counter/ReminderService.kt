package com.zikr.counter

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import java.io.FileInputStream
import java.util.Calendar

class ReminderService : Service() {

    companion object {
        var instance: ReminderService? = null
    }

    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var remaining = 0
    private var curSound = -1
    private var nextPlay: Runnable? = null
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    private var fallbackAt = 0L
    private val fallback = Runnable { fireSlot(fallbackAt) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = getSharedPreferences(Prefs.FILE, MODE_PRIVATE)
        startAsForeground()

        val l = object : SharedPreferences.OnSharedPreferenceChangeListener {
            override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
                // One state, immediate sync: any setting that affects the
                // reminder reschedules it from the moment of the edit.
                val affects = key == Keys.R_ON || key == Keys.R_MIN ||
                    key == Keys.R_REPEAT || key == Keys.R_GAP || key == Keys.R_VOL ||
                    key == Keys.SND_SEL || key == Keys.SND_ROT ||
                    key == Keys.R_WIN || key == Keys.R_SCREEN || key == Keys.R_QUIET ||
                    key == Keys.R_AUTO || key == K4.W_FROM || key == K4.W_TO ||
                    key == K4.SLEEP || key == K4.S_FROM || key == K4.S_TO
                if (affects) {
                    if (!prefs.getBoolean(Keys.R_ON, false)) {
                        stopSelf()
                    } else {
                        scheduleNext(force = true)
                    }
                }
            }
        }
        listener = l
        prefs.registerOnSharedPreferenceChangeListener(l)

        if (prefs.getInt(Keys.R_MODE, 0) != 0) {
            prefs.edit().putInt(Keys.R_MODE, 0).apply()
        }
        if (!prefs.getBoolean(Keys.R_ON, false)) {
            stopSelf()
            return
        }
        scheduleNext()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == "FIRE") {
            fireSlot(intent.getLongExtra("at", 0L))
        } else if (action == "PLAY") {
            playNow()
        } else if (action == "STOP") {
            prefs.edit().putBoolean(Keys.R_ON, false).apply()
            stopSelf()
        } else {
            // plain (re)start, e.g. opening the app: keep the pending
            // alarm instead of restarting the interval from zero
            scheduleNext()
        }
        return START_STICKY
    }

    @Suppress("DEPRECATION")
    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val builder: Notification.Builder
        if (Build.VERSION.SDK_INT >= 26) {
            nm.deleteNotificationChannel("zikr_rem")
            nm.createNotificationChannel(
                NotificationChannel("zikr_rem_quiet", "التذكير الصوتي", NotificationManager.IMPORTANCE_MIN)
            )
            builder = Notification.Builder(this, "zikr_rem_quiet")
        } else {
            builder = Notification.Builder(this)
            builder.setPriority(Notification.PRIORITY_MIN)
        }
        val pf = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(
            this, 23, Intent(this, MainActivity::class.java), pf
        )
        val n = builder
            .setContentTitle("يقين")
            .setContentText("التذكير الصوتي شغّال")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentIntent(open)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_SECRET)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(2, n)
        }
    }

    private fun firePi(at: Long = 0L): PendingIntent {
        val i = Intent(this, ReminderService::class.java)
        i.action = "FIRE"
        i.putExtra("at", at)
        val f = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return if (Build.VERSION.SDK_INT >= 26) {
            PendingIntent.getForegroundService(this, 11, i, f)
        } else {
            PendingIntent.getService(this, 11, i, f)
        }
    }

    private fun scheduleNext(force: Boolean = false, anchored: Boolean = false) {
        if (!prefs.getBoolean(Keys.R_ON, false)) return
        val ms = prefs.getInt(Keys.R_MIN, 5).coerceIn(1, 60) * 60000L
        val now = System.currentTimeMillis()
        val saved = prefs.getLong("r_next_at", 0L)
        val at = when {
            // keep the already-pending alarm (app reopen, service restart)
            !force && !anchored && saved > now -> saved
            // next slot counted from the previous slot on the same grid,
            // even if delivery was late: no drift, no skipped/doubled fires
            anchored && saved > 0L -> {
                var t = saved + ms
                while (t <= now) t += ms
                t
            }
            else -> now + ms
        }
        prefs.edit().putLong("r_next_at", at).apply()
        // Dual path, one slot: an in-process timer while this foreground
        // service lives, plus an exact alarm that wakes us if the process
        // was killed. fireSlot() dedupes by slot, so it can never double.
        handler.removeCallbacks(fallback)
        fallbackAt = at
        handler.postDelayed(fallback, maxOf(250L, at - System.currentTimeMillis()))
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        val pi = firePi(at)
        am.cancel(firePi())
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: Exception) {
        }
    }

    private fun inGameOrHiddenApp(): Boolean {
        val pkg = Fg.pkg(this) ?: return false
        if (pkg == packageName) return false
        if (prefs.getBoolean(Keys.HIDE_GAMES, true) && Fg.isGame(this, pkg)) return true
        val hidden = prefs.getStringSet(Keys.HIDE_APPS, null)
        return hidden != null && hidden.contains(pkg)
    }

    private fun fireSlot(at: Long) {
        if (!prefs.getBoolean(Keys.R_ON, false)) {
            stopSelf()
            return
        }
        // The same slot may arrive from both the timer and the alarm.
        if (at > 0L && at == prefs.getLong("r_last_fired", 0L)) return
        if (at > 0L) prefs.edit().putLong("r_last_fired", at).apply()
        fire()
        scheduleNext(anchored = true)
    }

    private fun fire() {
        if (!prefs.getBoolean(Keys.R_ON, false)) {
            stopSelf()
            return
        }
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (!pm.isInteractive && !prefs.getBoolean(Keys.R_SCREEN, true)) return

        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        if (prefs.getBoolean(Keys.R_WIN, false)) {
            val f = prefs.getInt(K4.W_FROM, 480)
            val t = prefs.getInt(K4.W_TO, 1320)
            if (!Fmt.inRange(nowMin, f, t)) return
        }
        if (prefs.getBoolean(K4.SLEEP, false)) {
            val f = prefs.getInt(K4.S_FROM, 1380)
            val t = prefs.getInt(K4.S_TO, 360)
            if (Fmt.inRange(nowMin, f, t)) return
        }
        if (prefs.getBoolean(Keys.R_QUIET, true) && inGameOrHiddenApp()) return

        playNow()

        if (prefs.getBoolean(Keys.R_AUTO, false)) {
            val flags = Counting.bump(this, prefs.getInt(Keys.R_REPEAT, 1))
            val svc = OverlayService.instance
            if (svc != null && flags != 0) svc.celebrate(flags)
        }
    }

    // ----------------------------------------------------------------- audio

    private fun pickSound(): Int {
        val list = Sounds.list(this)
        if (list.isEmpty()) return -1
        if (prefs.getBoolean(Keys.SND_ROT, false)) {
            val i = prefs.getInt("snd_rot_idx", 0) % list.size
            prefs.edit().putInt("snd_rot_idx", i + 1).apply()
            return list[i].first
        }
        val sel = prefs.getInt(Keys.SND_SEL, list[0].first)
        for (s in list) {
            if (s.first == sel) return sel
        }
        return list[0].first
    }

    private fun stopPlayer() {
        val nx = nextPlay
        if (nx != null) handler.removeCallbacks(nx)
        nextPlay = null
        val p = player
        if (p != null) {
            try {
                p.stop()
            } catch (e: Exception) {
            }
            p.release()
        }
        player = null
        remaining = 0
    }

    private fun playSound(times: Int) {
        // never cut a salawat that is still playing for the next slot
        if (player != null || remaining > 0) return
        stopPlayer()
        val idx = pickSound()
        if (idx < 0) return
        curSound = idx
        remaining = times
        playOnce()
    }

    private fun playOnce() {
        if (remaining <= 0 || curSound < 0) return
        try {
            val mp = MediaPlayer()
            val fis = FileInputStream(Sounds.file(this, curSound))
            mp.setDataSource(fis.fd)
            fis.close()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            val v = prefs.getInt(Keys.R_VOL, 90) / 100f
            mp.setVolume(v, v)
            mp.setOnCompletionListener { m -> advance(m) }
            mp.setOnErrorListener { m, _, _ -> advance(m); true }
            mp.prepare()
            mp.start()
            player = mp
        } catch (e: Exception) {
            remaining = 0
            player = null
        }
    }

    private fun advance(m: MediaPlayer) {
        try {
            m.release()
        } catch (e: Exception) {
        }
        if (player === m) player = null
        remaining--
        if (remaining > 0) {
            val gap = prefs.getInt(Keys.R_GAP, 1).coerceIn(0, 30) * 1000L
            val r = Runnable { playOnce() }
            nextPlay = r
            handler.postDelayed(r, gap)
        }
    }

    private fun playNow() {
        // library files only; with an empty library there is nothing to play
        if (Sounds.list(this).isEmpty()) return
        playSound(prefs.getInt(Keys.R_REPEAT, 1).coerceIn(1, 50))
    }

    override fun onDestroy() {
        instance = null
        handler.removeCallbacks(fallback)
        if (!prefs.getBoolean(Keys.R_ON, false)) {
            prefs.edit().putLong("r_next_at", 0L).apply()
        }
        try {
            val am = getSystemService(ALARM_SERVICE) as AlarmManager
            am.cancel(firePi())
        } catch (e: Exception) {
        }
        val l = listener
        if (l != null) prefs.unregisterOnSharedPreferenceChangeListener(l)
        stopPlayer()
        super.onDestroy()
    }
}
