package com.zikr.counter

import android.content.Context
import java.util.Calendar
import java.util.TimeZone

object Hijri {

    const val KEY = "ak_hijri"

    val months = arrayOf(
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

    // tabular (arithmetic) Hijri <-> Julian day number; verified against
    // known dates (1 Ramadan 1447 = 18 Feb 2026, 6 Rajab 1448 = 16 Dec 2026).
    // Real sighting can differ by a day; KEY is the manual adjustment.
    fun hijriJdn(y: Int, m: Int, d: Int): Long =
        d + 29L * (m - 1) + m / 2 + 354L * (y - 1) + (3L + 11L * y) / 30L + 1948439L

    fun monthLength(y: Int, m: Int): Int {
        val ny = if (m == 12) y + 1 else y
        val nm = if (m == 12) 1 else m + 1
        return (hijriJdn(ny, nm, 1) - hijriJdn(y, m, 1)).toInt()
    }

    // 0 = Sunday .. 6 = Saturday for a Julian day number
    fun weekday(j: Long): Int = ((j + 1L) % 7L).toInt()

    fun gregorian(j: Long): IntArray {
        var l = j + 68569L
        val n = 4L * l / 146097L
        l -= (146097L * n + 3L) / 4L
        val i = 4000L * (l + 1L) / 1461001L
        l = l - 1461L * i / 4L + 31L
        val k = 80L * l / 2447L
        val d = l - 2447L * k / 80L
        l = k / 11L
        val m = k + 2L - 12L * l
        val y = 100L * (n - 49L) + i + l
        return intArrayOf(y.toInt(), m.toInt(), d.toInt())
    }

    // today's Hijri [year, month, day]; day changes at Maghrib
    fun todayParts(c: Context): IntArray {
        val pl = AdhanCfg.place(c)
        val cal = Calendar.getInstance(TimeZone.getTimeZone(pl.tz))
        var off = Prefs.of(c).getInt(KEY, 0)
        if (cal.timeInMillis >= AdhanCfg.times(c, 0)[4]) off += 1
        val j = jdn(
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)
        ) + off
        return fromJdn(j)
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
