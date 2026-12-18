package com.zikr.counter

import android.content.Context
import java.util.Calendar
import java.util.TimeZone

object AdhanSchedule {

    // indexes of real prayers (without sunrise)
    val prayers = intArrayOf(0, 2, 3, 4, 5)

    // type: 0 = before, 1 = adhan, 2 = after
    class Event(val type: Int, val prayer: Int, val at: Long, val prayerAt: Long)

    fun next(c: Context, now: Long): Pair<Int, Long> {
        for (off in 0..2) {
            val t = AdhanCfg.times(c, off)
            for (i in prayers) {
                if (t[i] > now) return Pair(i, t[i])
            }
        }
        return Pair(0, now)
    }

    // how long after a prayer the card/notification keep showing elapsed time
    const val ELAPSED_MS = 3600000L

    // latest prayer at or before now (yesterday's isha before fajr), or null
    fun prev(c: Context, now: Long): Pair<Int, Long>? {
        var best: Pair<Int, Long>? = null
        for (off in -1..0) {
            val t = AdhanCfg.times(c, off)
            for (i in prayers) {
                if (t[i] <= now && (best == null || t[i] > best!!.second)) best = Pair(i, t[i])
            }
        }
        return best
    }

    // the prayer whose first hour we are in, or null
    fun current(c: Context, now: Long): Pair<Int, Long>? {
        val p = prev(c, now) ?: return null
        return if (now - p.second < ELAPSED_MS) p else null
    }

    fun upcoming(c: Context, from: Long): List<Event> {
        val p = Prefs.of(c)
        val pre = p.getInt(AK.PRE, 10)
        val post = p.getInt(AK.POST, 0)
        val out = ArrayList<Event>()
        for (off in 0..2) {
            val t = AdhanCfg.times(c, off)
            for (i in prayers) {
                if (!AdhanCfg.enabled(c, i)) continue
                val at = t[i]
                if (pre > 0) out.add(Event(0, i, at - pre * 60000L, at))
                out.add(Event(1, i, at, at))
                if (post > 0) out.add(Event(2, i, at + post * 60000L, at))
            }
        }
        return out.filter { it.at > from }.sortedBy { it.at }
    }

    private fun cal(c: Context, at: Long): Calendar {
        val cl = Calendar.getInstance(TimeZone.getTimeZone(AdhanCfg.place(c).tz))
        cl.timeInMillis = at
        return cl
    }

    fun label(c: Context, i: Int, at: Long): String {
        if (i == 2 && cal(c, at).get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) return "الجمعة"
        return PrayerCalc.names[i]
    }

    fun clock(c: Context, at: Long): String {
        val cl = cal(c, at)
        return Fmt.t12(cl.get(Calendar.HOUR_OF_DAY) * 60 + cl.get(Calendar.MINUTE))
    }

    fun remain(ms: Long): String {
        if (ms <= 0L) return "الآن"
        val m = ((ms + 59999L) / 60000L).toInt()
        val h = m / 60
        val mm = m % 60
        if (h == 0) return if (mm == 1) "دقيقة" else mm.toString() + " دقيقة"
        if (mm == 0) return h.toString() + " ساعة"
        return h.toString() + " ساعة و" + mm.toString() + " دقيقة"
    }
}
