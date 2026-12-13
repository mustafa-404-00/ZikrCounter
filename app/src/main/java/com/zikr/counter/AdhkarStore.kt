package com.zikr.counter

import android.content.Context
import android.os.Vibrator
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object AdhkarStore {

    private fun fmt(c: Calendar): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(c.time)

    private fun today(): String = fmt(Calendar.getInstance())

    private fun yesterday(): String {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -1)
        return fmt(c)
    }

    private fun suf(s: Int): String = if (s == 0) "m" else "e"

    fun ensureDay(a: MainActivity, s: Int) {
        val p = a.prefs
        val sf = suf(s)
        val t = today()
        if (p.getString("ad_date_" + sf, "") == t) return
        val ed = p.edit()
        val pre = "ad_c_" + sf + "_"
        for (k in p.all.keys) {
            if (k.startsWith(pre)) ed.remove(k)
        }
        ed.putString("ad_date_" + sf, t)
        ed.apply()
    }

    fun getC(a: MainActivity, s: Int, id: String): Int =
        a.prefs.getInt("ad_c_" + suf(s) + "_" + id, 0)

    fun setC(a: MainActivity, s: Int, id: String, v: Int) {
        a.prefs.edit().putInt("ad_c_" + suf(s) + "_" + id, v).apply()
    }

    fun loadCustom(a: MainActivity): List<Dhikr> {
        val out = ArrayList<Dhikr>()
        try {
            val arr = JSONArray(a.prefs.getString("ad_custom", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Dhikr(
                        o.getString("id"),
                        o.getString("title"),
                        o.optString("text", ""),
                        o.optInt("count", 1),
                        true,
                        o.optInt("when", 0)
                    )
                )
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun saveCustom(a: MainActivity, list: List<Dhikr>) {
        val arr = JSONArray()
        for (d in list) {
            val o = JSONObject()
            o.put("id", d.id)
            o.put("title", d.title)
            o.put("text", d.text)
            o.put("count", d.count)
            o.put("when", d.whenIdx)
            arr.put(o)
        }
        a.prefs.edit().putString("ad_custom", arr.toString()).apply()
    }

    fun itemsFor(a: MainActivity, s: Int): List<Dhikr> {
        val extra = loadCustom(a).filter { it.whenIdx == 0 || it.whenIdx == s + 1 }
        return AdhkarData.builtIn(s == 0) + extra
    }

    fun stat(a: MainActivity, s: Int): Pair<Int, Int> {
        ensureDay(a, s)
        val items = itemsFor(a, s)
        var done = 0
        for (d in items) {
            if (getC(a, s, d.id) >= d.count) done++
        }
        return Pair(done, items.size)
    }

    fun streak(a: MainActivity, s: Int): Int {
        val p = a.prefs
        val sf = suf(s)
        val last = p.getString("ad_last_" + sf, "") ?: ""
        if (last == today() || last == yesterday()) return p.getInt("ad_streak_" + sf, 0)
        return 0
    }

    fun markComplete(a: MainActivity, s: Int) {
        val p = a.prefs
        val sf = suf(s)
        val t = today()
        val last = p.getString("ad_last_" + sf, "") ?: ""
        if (last == t) return
        val st = if (last == yesterday()) p.getInt("ad_streak_" + sf, 0) + 1 else 1
        p.edit().putString("ad_last_" + sf, t).putInt("ad_streak_" + sf, st).apply()
    }

    @Suppress("DEPRECATION")
    fun buzz(a: MainActivity, mult: Int) {
        val ms = a.prefs.getInt(K2.VIB_MS, 20)
        if (ms <= 0) return
        try {
            val v = a.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            v?.vibrate((ms * mult).toLong())
        } catch (e: Exception) {
        }
    }

    fun message(r: Float, s: Int): String {
        val w = if (s == 0) "الصباح" else "المساء"
        return when {
            r >= 1f -> "ما شاء الله! كمّلت أذكار " + w + " 🎉 تقبّل الله منك"
            r >= 0.67f -> "قربت تخلّص، شوية كمان وتكمّل أذكار " + w
            r >= 0.34f -> "ما شاء الله، عدّيت نص الطريق تقريباً، كمّل"
            r > 0f -> "بداية موفقة، كمّل على بركة الله"
            s == 0 -> "بسم الله، ابدأ بأول ذكر وخلّي يومك يبدأ بذكر الله"
            else -> "بسم الله، ابدأ بأول ذكر واختم يومك بذكر الله"
        }
    }
}
