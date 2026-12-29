package com.zikr.counter

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.provider.Settings

object K4 {
    const val W_FROM = "r_wfrom"
    const val W_TO = "r_wto"
    const val SLEEP = "r_sleep"
    const val S_FROM = "r_sfrom"
    const val S_TO = "r_sto"
}

object Counting {
    const val GOAL = 1
    const val DAILY = 2

    fun bump(c: Context, n: Int): Int {
        val p = Prefs.of(c)
        val before = p.getInt(Keys.COUNT, 0)
        val after = maxOf(0, before + n)
        val delta = after - before
        if (delta == 0) return 0
        p.edit().putInt(Keys.COUNT, after).apply()
        Stats.add(c, delta)
        WidgetProvider.refresh(c)
        var flags = 0
        if (delta > 0) {
            val goal = p.getInt(K2.GOAL, 0)
            if (goal > 0 && after / goal > before / goal) flags = flags or GOAL
            val min = p.getInt(K2.DAILY_MIN, 33)
            if (p.getBoolean(K2.STREAK_ON, true) && min > 0) {
                val today = Stats.today(c)
                if (today >= min && today - delta < min) flags = flags or DAILY
            }
        }
        return flags
    }
}

object Fmt {

    fun t12(min: Int): String {
        val m = ((min % 1440) + 1440) % 1440
        val h24 = m / 60
        val mm = m % 60
        val ap = if (h24 < 12) "AM" else "PM"
        var h = h24 % 12
        if (h == 0) h = 12
        val ms = if (mm < 10) "0" + mm else mm.toString()
        return h.toString() + ":" + ms + " " + ap
    }

    fun inRange(now: Int, from: Int, to: Int): Boolean {
        if (from == to) return false
        return if (from < to) {
            now >= from && now < to
        } else {
            now >= from || now < to
        }
    }
}

object Fg {

    @Suppress("DEPRECATION")
    fun pkg(c: Context): String? {
        if (!hasUsageAccess(c)) return null
        val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val ev = usm.queryEvents(now - 3L * 3600000L, now)
        val e = UsageEvents.Event()
        var last: String? = null
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                last = e.packageName
            }
        }
        return last
    }

    @Suppress("DEPRECATION")
    fun isGame(c: Context, pkg: String): Boolean {
        return try {
            val ai = c.packageManager.getApplicationInfo(pkg, 0)
            val byCat = Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME
            val byFlag = (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            byCat || byFlag
        } catch (e: Exception) {
            false
        }
    }
}

class BootReceiver2 : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Boot, app update, clock/timezone/date change, or the exact-alarm
        // permission flipping: re-sync both schedules from saved state.
        val act = intent.action
        val known = act == Intent.ACTION_BOOT_COMPLETED ||
            act == Intent.ACTION_MY_PACKAGE_REPLACED ||
            act == Intent.ACTION_TIME_CHANGED ||
            act == Intent.ACTION_TIMEZONE_CHANGED ||
            act == Intent.ACTION_DATE_CHANGED ||
            act == "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        if (!known) return
        val p = Prefs.of(context)
        try {
            if (p.getBoolean(Keys.R_ON, false)) {
                startSvc(context, ReminderService::class.java)
            }
            if (p.getBoolean(AK.ON, false)) {
                startSvc(context, AdhanService::class.java)
            }
            if (p.getBoolean(K2.BOOT, false) && Settings.canDrawOverlays(context)) {
                startSvc(context, OverlayService::class.java)
            }
        } catch (e: Exception) {
        }
    }

    private fun startSvc(c: Context, cls: Class<*>) {
        val i = Intent(c, cls)
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
    }
}
