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
import android.media.RingtoneManager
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
    private var rotIdx = 0
    private var nextPlay: Runnable? = null
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    private val fallback = Runnable {
        fire()
        scheduleNext()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = getSharedPreferences(Prefs.FILE, MODE_PRIVATE)
        startAsForeground()

        val l = object : SharedPreferences.OnSharedPreferenceChangeListener {
            override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
                if (key != null && key.startsWith("r_")) {
                    if (!prefs.getBoolean(Keys.R_ON, false)) {
                        stopSelf()
                    } else {
                        scheduleNext()
                    }
                }
            }
        }
        listener = l
        prefs.registerOnSharedPreferenceChangeListener(l)

        if (!prefs.getBoolean(Keys.R_ON, false)) {
            stopSelf()
            return
        }
        scheduleNext()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == "FIRE") {
            fire()
            scheduleNext()
        } else if (action == "PLAY") {
            playNow()
        } else if (action == "STOP") {
            prefs.edit().putBoolean(Keys.R_ON, false).apply()
            stopSelf()
        }
        return START_STICKY
    }

    @Suppress("DEPRECATION")
    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val builder: Notification.Builder
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("zikr_rem", "التذكير الصوتي", NotificationManager.IMPORTANCE_LOW)
            )
            builder = Notification.Builder(this, "zikr_rem")
        } else {
            builder = Notification.Builder(this)
        }
        val pf = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val play = PendingIntent.getService(
            this, 21, Intent(this, ReminderService::class.java).setAction("PLAY"), pf
        )
        val stop = PendingIntent.getService(
            this, 22, Intent(this, ReminderService::class.java).setAction("STOP"), pf
        )
        val open = PendingIntent.getActivity(
            this, 23, Intent(this, MainActivity::class.java), pf
        )
        val n = builder
            .setContentTitle("التذكير الصوتي شغّال")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentIntent(open)
            .addAction(android.R.drawable.ic_media_play, "شغّل الآن", play)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف", stop)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(2, n)
        }
    }

    private fun firePi(): PendingIntent {
        val i = Intent(this, ReminderService::class.java)
        i.action = "FIRE"
        val f = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return if (Build.VERSION.SDK_INT >= 26) {
            PendingIntent.getForegroundService(this, 11, i, f)
        } else {
            PendingIntent.getService(this, 11, i, f)
        }
    }

    private fun scheduleNext() {
        handler.removeCallbacks(fallback)
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        val pi = firePi()
        am.cancel(pi)
        if (!prefs.getBoolean(Keys.R_ON, false)) return
        val ms = prefs.getInt(Keys.R_MIN, 5).coerceIn(1, 60) * 60000L
        val at = System.currentTimeMillis() + ms
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: Exception) {
            handler.postDelayed(fallback, ms)
        }
    }

    private fun inGameOrHiddenApp(): Boolean {
        val pkg = Fg.pkg(this) ?: return false
        if (pkg == packageName) return false
        if (prefs.getBoolean(Keys.HIDE_GAMES, true) && Fg.isGame(this, pkg)) return true
        val hidden = prefs.getStringSet(Keys.HIDE_APPS, null)
        return hidden != null && hidden.contains(pkg)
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
            val i = rotIdx % list.size
            rotIdx++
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
            mp.setOnCompletionListener { m ->
                m.release()
                player = null
                remaining--
                if (remaining > 0) {
                    val gap = prefs.getInt(Keys.R_GAP, 1) * 1000L
                    val r = Runnable { playOnce() }
                    nextPlay = r
                    handler.postDelayed(r, gap)
                }
            }
            mp.prepare()
            mp.start()
            player = mp
        } catch (e: Exception) {
            remaining = 0
            player = null
        }
    }

    private fun playTone() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val r = RingtoneManager.getRingtone(applicationContext, uri)
            if (r != null) r.play()
        } catch (e: Exception) {
        }
    }

    private fun playNow() {
        val times = prefs.getInt(Keys.R_REPEAT, 1)
        if (prefs.getInt(Keys.R_MODE, 0) == 1 || Sounds.list(this).isEmpty()) {
            playTone()
        } else {
            playSound(times)
        }
    }

    override fun onDestroy() {
        instance = null
        handler.removeCallbacks(fallback)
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
