package com.zikr.counter

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Vibrator
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object AdhkarPage {

    class Dhikr(
        val id: String,
        val title: String,
        val text: String,
        val count: Int,
        val custom: Boolean,
        val whenIdx: Int
    )

    fun build(a: MainActivity): View = Screen(a).view()

    fun summary(a: MainActivity): String {
        val m = stat(a, 0)
        val e = stat(a, 1)
        return "الصباح " + m.first + "/" + m.second + "  •  المساء " + e.first + "/" + e.second
    }

    // ------------------------------------------------ storage

    private fun fmt(c: Calendar): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(c.time)

    private fun today(): String = fmt(Calendar.getInstance())

    private fun yesterday(): String {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -1)
        return fmt(c)
    }

    private fun suf(s: Int): String = if (s == 0) "m" else "e"

    private fun ensureDay(a: MainActivity, s: Int) {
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

    private fun getC(a: MainActivity, s: Int, id: String): Int =
        a.prefs.getInt("ad_c_" + suf(s) + "_" + id, 0)

    private fun setC(a: MainActivity, s: Int, id: String, v: Int) {
        a.prefs.edit().putInt("ad_c_" + suf(s) + "_" + id, v).apply()
    }

    private fun loadCustom(a: MainActivity): List<Dhikr> {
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

    private fun saveCustom(a: MainActivity, list: List<Dhikr>) {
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

    private fun itemsFor(a: MainActivity, s: Int): List<Dhikr> {
        val extra = loadCustom(a).filter { it.whenIdx == 0 || it.whenIdx == s + 1 }
        return builtIn(s == 0) + extra
    }

    private fun stat(a: MainActivity, s: Int): Pair<Int, Int> {
        ensureDay(a, s)
        val items = itemsFor(a, s)
        var done = 0
        for (d in items) {
            if (getC(a, s, d.id) >= d.count) done++
        }
        return Pair(done, items.size)
    }

    private fun streak(a: MainActivity, s: Int): Int {
        val p = a.prefs
        val sf = suf(s)
        val last = p.getString("ad_last_" + sf, "") ?: ""
        if (last == today() || last == yesterday()) return p.getInt("ad_streak_" + sf, 0)
        return 0
    }

    private fun markComplete(a: MainActivity, s: Int) {
        val p = a.prefs
        val sf = suf(s)
        val t = today()
        val last = p.getString("ad_last_" + sf, "") ?: ""
        if (last == t) return
        val st = if (last == yesterday()) p.getInt("ad_streak_" + sf, 0) + 1 else 1
        p.edit().putString("ad_last_" + sf, t).putInt("ad_streak_" + sf, st).apply()
    }

    @Suppress("DEPRECATION")
    private fun buzz(a: MainActivity, mult: Int) {
        val ms = a.prefs.getInt(K2.VIB_MS, 20)
        if (ms <= 0) return
        try {
            val v = a.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            v?.vibrate((ms * mult).toLong())
        } catch (e: Exception) {
        }
    }

    private fun message(r: Float, s: Int): String {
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

    // ------------------------------------------------ built-in adhkar

    private fun builtIn(morning: Boolean): List<Dhikr> {
        fun d(id: String, title: String, text: String, n: Int) = Dhikr(id, title, text, n, false, 0)
        val out = ArrayList<Dhikr>()

        out.add(
            d(
                "kursi", "آية الكرسي",
                "اللَّهُ لَا إِلَهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ لَهُ مَا فِي السَّمَاوَاتِ وَمَا فِي الْأَرْضِ مَنْ ذَا الَّذِي يَشْفَعُ عِنْدَهُ إِلَّا بِإِذْنِهِ يَعْلَمُ مَا بَيْنَ أَيْدِيهِمْ وَمَا خَلْفَهُمْ وَلَا يُحِيطُونَ بِشَيْءٍ مِنْ عِلْمِهِ إِلَّا بِمَا شَاءَ وَسِعَ كُرْسِيُّهُ السَّمَاوَاتِ وَالْأَرْضَ وَلَا يَئُودُهُ حِفْظُهُمَا وَهُوَ الْعَلِيُّ الْعَظِيمُ",
                1
