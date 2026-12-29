package com.zikr.counter

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

class AdhanService : Service() {

    companion object {
        var instance: AdhanService? = null

        fun sync(c: Context) {
            try {
                val i = Intent(c, AdhanService::class.java)
                if (Prefs.of(c).getBoolean(AK.ON, false)) {
                    if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
                } else {
                    c.stopService(i)
                }
            } catch (e: Exception) {
            }
        }
    }

    private lateinit var prefs: SharedPreferences
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var lastKey = ""

    private val clockRx = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val a = intent.action
            if (a != Intent.ACTION_TIME_TICK && a != Intent.ACTION_SCREEN_ON) scheduleNext()
            refreshBar()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Prefs.of(this)
        AdhanNotif.channels(this)
        val n = AdhanNotif.bar(this)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(AdhanNotif.NID_BAR, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(AdhanNotif.NID_BAR, n)
        }

        val f = IntentFilter()
        f.addAction(Intent.ACTION_TIME_TICK)
        f.addAction(Intent.ACTION_SCREEN_ON)
        f.addAction(Intent.ACTION_TIME_CHANGED)
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED)
        f.addAction(Intent.ACTION_DATE_CHANGED)
        registerReceiver(clockRx, f)

        val l = object : SharedPreferences.OnSharedPreferenceChangeListener {
            override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
                if (key != null && key.startsWith("ak_")) {
                    if (!prefs.getBoolean(AK.ON, false)) {
                        stopSelf()
                    } else {
                        scheduleNext()
                        refreshBar()
                    }
                }
            }
        }
        listener = l
        prefs.registerOnSharedPreferenceChangeListener(l)

        if (!prefs.getBoolean(AK.ON, false)) {
            stopSelf()
            return
        }
        scheduleNext()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val a = intent?.action
        if (a == "AD_EVENT" && intent != null) {
            handle(intent)
        } else if (a == "AD_STOP") {
            AdhanPlayer.stop(this)
            AdhanNotif.cancel(this, AdhanNotif.NID_PLAY)
        }
        scheduleNext()
        refreshBar()
        return START_STICKY
    }

    private fun handle(i: Intent) {
        val type = i.getIntExtra("type", 1)
        val pr = i.getIntExtra("prayer", 0)
        val at = i.getLongExtra("at", 0L)
        val pat = i.getLongExtra("pat", 0L)
        val key = type.toString() + "_" + pr + "_" + at
        if (key == lastKey || key == prefs.getString("ak_last_event", "")) return
        lastKey = key
        prefs.edit().putString("ak_last_event", key).apply()
        val late = System.currentTimeMillis() - at
        // Pre/post alerts are worthless late; the adhan itself still plays
        // if the system delivered it late, instead of vanishing silently.
        if (type != 1 && late > 5 * 60000L) return
        if (type == 1 && late > 30 * 60000L) return
        if (!AdhanCfg.enabled(this, pr)) return
        val name = AdhanSchedule.label(this, pr, pat)
        if (type == 0) {
            val m = prefs.getInt(AK.PRE, 10)
            AdhanNotif.alert(this, "اقترب أذان " + name, "باقي " + AdhanSchedule.remain(m * 60000L))
        } else if (type == 1) {
            val vol = prefs.getInt(AK.VOL, 100) / 100f
            AdhanNotif.playing(this, name)
            AdhanPlayer.play(this, AdhanSounds.pick(this, pr), vol) {
                AdhanNotif.cancel(this, AdhanNotif.NID_PLAY)
            }
        } else {
            AdhanNotif.alert(this, "عدّى أذان " + name, "متنساش تصلّي في وقتها")
        }
    }

    private fun pi(ev: AdhanSchedule.Event?, code: Int): PendingIntent {
        val i = Intent(this, AdhanService::class.java)
        i.action = "AD_EVENT"
        if (ev != null) {
            i.putExtra("type", ev.type)
            i.putExtra("prayer", ev.prayer)
            i.putExtra("at", ev.at)
            i.putExtra("pat", ev.prayerAt)
        }
        val f = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return if (Build.VERSION.SDK_INT >= 26) {
            PendingIntent.getForegroundService(this, code, i, f)
        } else {
            PendingIntent.getService(this, code, i, f)
        }
    }

    private fun showPi(): PendingIntent {
        val f = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return PendingIntent.getActivity(this, 63, Intent(this, MainActivity::class.java), f)
    }

    /**
     * The adhan itself is scheduled as a real alarm clock: exempt from
     * Doze batching and from the exact-alarm quota that frequent dhikr
     * alarms consume (that quota is what delayed the adhan by minutes).
     * Pre/post alerts keep their own exact alarm, so one missed event
     * never breaks the chain for the next prayer.
     */
    private fun scheduleNext() {
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        if (!prefs.getBoolean(AK.ON, false)) {
            am.cancel(pi(null, 61))
            am.cancel(pi(null, 62))
            return
        }
        val events = AdhanSchedule.upcoming(this, System.currentTimeMillis() + 1000L)
        val adhan = events.firstOrNull { it.type == 1 }
        val alert = events.firstOrNull { it.type != 1 }
        try {
            if (adhan == null) {
                am.cancel(pi(null, 61))
            } else {
                am.setAlarmClock(
                    AlarmManager.AlarmClockInfo(adhan.at, showPi()), pi(adhan, 61)
                )
            }
        } catch (e: Exception) {
        }
        try {
            if (alert == null) {
                am.cancel(pi(null, 62))
            } else if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alert.at, pi(alert, 62))
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alert.at, pi(alert, 62))
            }
        } catch (e: Exception) {
        }
    }

    private fun refreshBar() {
        if (!prefs.getBoolean(AK.ON, false)) return
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(AdhanNotif.NID_BAR, AdhanNotif.bar(this))
    }

    override fun onDestroy() {
        instance = null
        try {
            unregisterReceiver(clockRx)
        } catch (e: Exception) {
        }
        val l = listener
        if (l != null) prefs.unregisterOnSharedPreferenceChangeListener(l)
        try {
            val am = getSystemService(ALARM_SERVICE) as AlarmManager
            am.cancel(pi(null, 61))
            am.cancel(pi(null, 62))
        } catch (e: Exception) {
        }
        AdhanPlayer.stop(this)
        super.onDestroy()
    }
}
