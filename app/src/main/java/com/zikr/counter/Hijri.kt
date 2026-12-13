package com.zikr.counter

import android.content.Context
import java.util.Calendar
import java.util.TimeZone

object Hijri {

    const val KEY = "ak_hijri"

    private val months = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )

    private fun jdn(y: Int, m: Int, d: Int): Long {
        val a = (14 - m) / 12
        val yy = y + 4800 - a
        val mm = m + 12 * a - 3
        return (d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045).toLong()
    }

    private fun fromJdn(j: Long): IntArray {
        var l = j - 1948440L + 10632L
        val n = (l - 1L) / 10631L
        l = l - 10631L * n + 354L
        val jj = ((10985L - l) / 5316L) * ((50L * l) / 17719L) + (l / 5670L) * ((43L * l) / 15238L)
        l = l - ((30L - jj) / 15L) * ((17719L * jj) / 50L) - (jj / 16L) * ((15238L * jj) / 43L) + 29L
        val m = (24L * l) / 709L
        val d = l - (709L * m) / 24L
        val y = 30L * n + jj - 30L
        return intArrayOf(y.toInt(), m.toInt(), d.toInt())
    }

    // Hijri date; the day changes at Maghrib; KEY = manual adjustment in days
    fun today(c: Context): String {
        val pl = AdhanCfg.place(c)
        val cal = Calendar.getInstance(TimeZone.getTimeZone(pl.tz))
        var off = Prefs.of(c).getInt(KEY, 0)
        if (cal.timeInMillis >= AdhanCfg.times(c, 0)[4]) off += 1
        val j = jdn(
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)
        ) + off
        val r = fromJdn(j)
        val mi = (r[1] - 1).coerceIn(0, 11)
        return r[2].toString() + " " + months[mi] + " " + r[0] + " هـ"
    }
}
