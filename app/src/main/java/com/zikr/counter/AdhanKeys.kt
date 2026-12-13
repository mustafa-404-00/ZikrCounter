package com.zikr.counter

import android.content.Context
import java.util.Calendar
import java.util.TimeZone

object AK {
    const val ON = "ak_on"
    const val PLACE = "ak_place"
    const val LAT = "ak_lat"
    const val LNG = "ak_lng"
    const val TZ = "ak_tz"
    const val METHOD = "ak_method"
    const val HANAFI = "ak_hanafi"
    const val PRE = "ak_pre"
    const val POST = "ak_post"
    const val VOL = "ak_vol"
    const val SEL = "ak_sel"
    const val SEL_FAJR = "ak_sel_fajr"
    const val SND_NEXT = "ak_snd_next"

    fun en(i: Int): String = "ak_en_" + i
    fun adj(i: Int): String = "ak_adj_" + i
}

object AdhanCfg {

    fun place(c: Context): Place {
        val p = Prefs.of(c)
        val lat = p.getString(AK.LAT, null)?.toDoubleOrNull()
        val lng = p.getString(AK.LNG, null)?.toDoubleOrNull()
        if (lat == null || lng == null) return Places.list[0]
        val name = p.getString(AK.PLACE, "موقعي") ?: "موقعي"
        val tz = p.getString(AK.TZ, "Africa/Cairo") ?: "Africa/Cairo"
        return Place(name, lat, lng, tz)
    }

    fun setPlace(c: Context, name: String, lat: Double, lng: Double, tz: String) {
        Prefs.of(c).edit()
            .putString(AK.PLACE, name)
            .putString(AK.LAT, lat.toString())
            .putString(AK.LNG, lng.toString())
            .putString(AK.TZ, tz)
            .apply()
    }

    fun enabled(c: Context, i: Int): Boolean = Prefs.of(c).getBoolean(AK.en(i), true)

    fun adj(c: Context, i: Int): Int = Prefs.of(c).getInt(AK.adj(i), 0)

    // times (epoch millis) of the 6 prayers, dayOff days after today (in the place's time zone)
    fun times(c: Context, dayOff: Int): LongArray {
        val pl = place(c)
        val sp = Prefs.of(c)
        val cal = Calendar.getInstance(TimeZone.getTimeZone(pl.tz))
        cal.add(Calendar.DAY_OF_YEAR, dayOff)
        val t = PrayerCalc.day(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            pl.lat, pl.lng, pl.tz,
            sp.getInt(AK.METHOD, 0),
            sp.getBoolean(AK.HANAFI, false)
        )
        for (i in 0 until 6) {
            t[i] = t[i] + adj(c, i) * 60000L
        }
        return t
    }
}
