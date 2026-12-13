package com.zikr.counter

import java.util.Calendar
import java.util.TimeZone

object PrayerCalc {

    val names = arrayOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")

    class Method(val name: String, val fajr: Double, val isha: Double, val ishaMin: Int)

    val methods = listOf(
        Method("الهيئة المصرية العامة للمساحة", 19.5, 17.5, 0),
        Method("رابطة العالم الإسلامي", 18.0, 17.0, 0),
        Method("أم القرى (مكة المكرمة)", 18.5, 0.0, 90),
        Method("جامعة العلوم الإسلامية بكراتشي", 18.0, 18.0, 0),
        Method("أمريكا الشمالية (ISNA)", 15.0, 15.0, 0)
    )

    private val R = Math.PI / 180.0

    private fun sin(x: Double): Double = Math.sin(x * R)
    private fun cos(x: Double): Double = Math.cos(x * R)
    private fun tan(x: Double): Double = Math.tan(x * R)
    private fun asin(x: Double): Double = Math.asin(x) / R
    private fun acos(x: Double): Double = Math.acos(x) / R
    private fun atan2(y: Double, x: Double): Double = Math.atan2(y, x) / R
    private fun acot(x: Double): Double = Math.atan(1.0 / x) / R
    private fun fixAngle(a: Double): Double = a - 360.0 * Math.floor(a / 360.0)
    private fun fixHour(h: Double): Double = h - 24.0 * Math.floor(h / 24.0)

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = Math.floor(y / 100.0)
        val b = 2 - a + Math.floor(a / 4.0)
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    // returns [declination, equation of time]
    private fun sun(jd: Double): DoubleArray {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(g) + 0.020 * sin(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = fixHour(atan2(cos(e) * sin(l), cos(l)) / 15.0)
        return doubleArrayOf(asin(sin(e) * sin(l)), q / 15.0 - ra)
    }

    // local hours for: fajr, sunrise, dhuhr, asr, maghrib, isha
    fun hours(
        y: Int, m: Int, d: Int, lat: Double, lng: Double, tz: Double,
        method: Int, hanafi: Boolean
    ): DoubleArray {
        val me = methods[method.coerceIn(0, methods.size - 1)]
        val jd = julian(y, m, d) - lng / 360.0

        fun mid(t: Double): Double = fixHour(12.0 - sun(jd + t)[1])

        fun at(angle: Double, t: Double, ccw: Boolean): Double {
            val s = sun(jd + t)
            val v = (-sin(angle) - sin(s[0]) * sin(lat)) / (cos(s[0]) * cos(lat))
            if (v.isNaN() || v < -1.0 || v > 1.0) return Double.NaN
            val dt = acos(v) / 15.0
            return if (ccw) mid(t) - dt else mid(t) + dt
        }

        fun asr(t: Double): Double {
            val s = sun(jd + t)
            val f = if (hanafi) 2.0 else 1.0
            return at(-acot(f + tan(Math.abs(lat - s[0]))), t, false)
        }

        var fa = 5.0
        var sr = 6.0
        var dh = 12.0
        var ar = 13.0
        var ss = 18.0
        var ish = 18.0
        for (k in 0 until 2) {
            fa = at(me.fajr, fa / 24.0, true)
            sr = at(0.833, sr / 24.0, true)
            dh = mid(dh / 24.0)
            ar = asr(ar / 24.0)
            ss = at(0.833, ss / 24.0, false)
            ish = at(me.isha, ish / 24.0, false)
        }

        val night = fixHour(sr - ss)
        if (me.fajr > 0.0 && (fa.isNaN() || fixHour(sr - fa) > me.fajr / 60.0 * night)) {
            fa = sr - me.fajr / 60.0 * night
        }
        if (me.ishaMin > 0) {
            ish = ss + me.ishaMin / 60.0
        } else if (ish.isNaN() || fixHour(ish - ss) > me.isha / 60.0 * night) {
            ish = ss + me.isha / 60.0 * night
        }

        val off = tz - lng / 15.0
        return doubleArrayOf(fa + off, sr + off, dh + off, ar + off, ss + off, ish + off)
    }

    // prayer times for one date, as epoch millis (rounded to the minute)
    fun day(
        y: Int, m: Int, d: Int, lat: Double, lng: Double, tzId: String,
        method: Int, hanafi: Boolean
    ): LongArray {
        val tz = TimeZone.getTimeZone(tzId)
        val cal = Calendar.getInstance(tz)
        cal.clear()
        cal.set(y, m - 1, d, 12, 0, 0)
        val off = tz.getOffset(cal.timeInMillis) / 3600000.0
        val h = hours(y, m, d, lat, lng, off, method, hanafi)
        cal.clear()
        cal.set(y, m - 1, d, 0, 0, 0)
        val base = cal.timeInMillis
        return LongArray(6) { i -> base + Math.round(h[i] * 60.0) * 60000L }
    }
}
