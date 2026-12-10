package com.zikr.counter

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

object K2 {
    const val GOAL = "goal"
    const val GOAL_RESET = "goal_reset"
    const val GOAL_TONE = "goal_tone"
    const val RING = "ring"
    const val COUNTDOWN = "countdown"
    const val ROUNDS = "rounds"
    const val STREAK_ON = "streak_on"
    const val DAILY_MIN = "daily_min"
    const val ENC_ON = "enc_on"
    const val VIB_MS = "vib_ms"
    const val TAP_SOUND = "tap_sound"
    const val BOOT = "boot"
    const val CTR_N = "ctr_n"
    const val CTR_SEL = "ctr_sel"
}

object Counters {

    val presets: List<Pair<String, Int>> = listOf(
        Pair("سبحان الله", 33),
        Pair("الحمد لله", 33),
        Pair("الله أكبر", 34),
        Pair("لا إله إلا الله", 100),
        Pair("أستغفر الله", 100),
        Pair("الصلاة على النبي", 100),
        Pair("لا حول ولا قوة إلا بالله", 100),
        Pair("سبحان الله وبحمده", 100)
    )

    class Item(val idx: Int, val name: String, val goal: Int, val count: Int)

    private fun nameK(i: Int): String = "ctr_name_" + i
    private fun goalK(i: Int): String = "ctr_goal_" + i
    private fun countK(i: Int): String = "ctr_count_" + i

    fun ensure(c: Context) {
        val p = Prefs.of(c)
        if (p.getInt(K2.CTR_N, 0) > 0) return
        val name = p.getString(Keys.LABEL, Cfg.DEFAULT_LABEL) ?: Cfg.DEFAULT_LABEL
        p.edit()
            .putString(nameK(0), name)
            .putInt(goalK(0), p.getInt(K2.GOAL, 0))
            .putInt(countK(0), p.getInt(Keys.COUNT, 0))
            .putInt(K2.CTR_N, 1)
            .putInt(K2.CTR_SEL, 0)
            .apply()
    }

    fun selected(c: Context): Int = Prefs.of(c).getInt(K2.CTR_SEL, 0)

    fun saveActive(c: Context) {
        ensure(c)
        val p = Prefs.of(c)
        val sel = p.getInt(K2.CTR_SEL, 0)
        if (p.getString(nameK(sel), null) == null) return
        p.edit()
            .putString(nameK(sel), p.getString(Keys.LABEL, Cfg.DEFAULT_LABEL) ?: Cfg.DEFAULT_LABEL)
            .putInt(goalK(sel), p.getInt(K2.GOAL, 0))
            .putInt(countK(sel), p.getInt(Keys.COUNT, 0))
            .apply()
    }

    fun list(c: Context): List<Item> {
        saveActive(c)
        val p = Prefs.of(c)
        val n = p.getInt(K2.CTR_N, 0)
        val out = ArrayList<Item>()
        for (i in 0 until n) {
            val name = p.getString(nameK(i), null) ?: continue
            out.add(Item(i, name, p.getInt(goalK(i), 0), p.getInt(countK(i), 0)))
        }
        return out
    }

    fun switchTo(c: Context, idx: Int) {
        saveActive(c)
        val p = Prefs.of(c)
        val name = p.getString(nameK(idx), null) ?: return
        p.edit()
            .putInt(K2.CTR_SEL, idx)
            .putString(Keys.LABEL, name)
            .putInt(K2.GOAL, p.getInt(goalK(idx), 0))
            .putInt(Keys.COUNT, p.getInt(countK(idx), 0))
            .apply()
    }

    fun add(c: Context, name: String, goal: Int): Int {
        ensure(c)
        val p = Prefs.of(c)
        val n = p.getInt(K2.CTR_N, 1)
        p.edit()
            .putString(nameK(n), name)
            .putInt(goalK(n), goal)
            .putInt(countK(n), 0)
            .putInt(K2.CTR_N, n + 1)
            .apply()
        return n
    }

    fun remove(c: Context, idx: Int): Boolean {
        val others = list(c).filter { it.idx != idx }
        if (others.isEmpty()) return false
        if (selected(c) == idx) switchTo(c, others[0].idx)
        Prefs.of(c).edit().remove(nameK(idx)).remove(goalK(idx)).remove(countK(idx)).apply()
        return true
    }

    fun setGoal(c: Context, g: Int) {
        Prefs.of(c).edit().putInt(K2.GOAL, g).apply()
        saveActive(c)
    }
}

class RingDrawable : Drawable() {
    var progress = 0f
    var strokePx = 12f
    private val track = Paint(Paint.ANTI_ALIAS_FLAG)
    private val prog = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    init {
        track.style = Paint.Style.STROKE
        track.color = Color.argb(70, 255, 255, 255)
        prog.style = Paint.Style.STROKE
        prog.color = Color.parseColor("#FACC15")
        prog.strokeCap = Paint.Cap.ROUND
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val half = strokePx / 2f
        rect.set(b.left + half, b.top + half, b.right - half, b.bottom - half)
        track.strokeWidth = strokePx
        prog.strokeWidth = strokePx
        canvas.drawArc(rect, -90f, 360f, false, track)
        if (progress > 0f) canvas.drawArc(rect, -90f, 360f * progress, false, prog)
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(cf: ColorFilter?) {}

    @Suppress("DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

object Fx {

    fun style(tv: TextView, p: SharedPreferences, d: Float) {
        Cfg.style(tv, p, d)
        val want = p.getBoolean(K2.RING, true) &&
                p.getInt(K2.GOAL, 0) > 0 &&
                p.getInt(Keys.SHAPE, 0) == 0
        val cur = tv.foreground
        if (want) {
            val rd = if (cur is RingDrawable) cur else RingDrawable()
            rd.strokePx = 4f * d
            if (cur !is RingDrawable) tv.foreground = rd
            rd.invalidateSelf()
        } else if (cur is RingDrawable) {
            tv.foreground = null
        }
    }

    fun render(tv: TextView, count: Int, p: SharedPreferences) {
        val goal = p.getInt(K2.GOAL, 0)
        val shown = if (p.getBoolean(K2.COUNTDOWN, false) && goal > 0) goal - (count % goal) else count
        Cfg.render(tv, shown, p)
        val cur = tv.foreground
        if (cur is RingDrawable) {
            var prog = 0f
            if (goal > 0 && count > 0) {
                prog = if (count % goal == 0) 1f else (count % goal).toFloat() / goal
            }
            cur.progress = prog
            cur.invalidateSelf()
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val p = Prefs.of(context)
        if (!p.getBoolean(K2.BOOT, false)) return
        if (!Settings.canDrawOverlays(context)) return
        try {
            val i = Intent(context, OverlayService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
        } catch (e: Exception) {
        }
    }
}

object Backup {

    private fun dump(sp: SharedPreferences): JSONObject {
        val o = JSONObject()
        for ((k, v) in sp.all) {
            val e = JSONObject()
            when (v) {
                is Int -> {
                    e.put("t", "i")
                    e.put("v", v)
                }
                is Boolean -> {
                    e.put("t", "b")
                    e.put("v", v)
                }
                is String -> {
                    e.put("t", "s")
                    e.put("v", v)
                }
                is Long -> {
                    e.put("t", "l")
                    e.put("v", v)
                }
                is Float -> {
                    e.put("t", "f")
                    e.put("v", v.toDouble())
                }
                is Set<*> -> {
                    e.put("t", "a")
                    val arr = JSONArray()
                    for (x in v) arr.put(x.toString())
                    e.put("v", arr)
                }
                else -> continue
            }
            o.put(k, e)
        }
        return o
    }

    private fun load(sp: SharedPreferences, o: JSONObject) {
        val ed = sp.edit()
        ed.clear()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val e = o.getJSONObject(k)
            val t = e.getString("t")
            if (t == "i") {
                ed.putInt(k, e.getInt("v"))
            } else if (t == "b") {
                ed.putBoolean(k, e.getBoolean("v"))
            } else if (t == "s") {
                ed.putString(k, e.getString("v"))
            } else if (t == "l") {
                ed.putLong(k, e.getLong("v"))
            } else if (t == "f") {
                ed.putFloat(k, e.getDouble("v").toFloat())
            } else if (t == "a") {
                val arr = e.getJSONArray("v")
                val s = HashSet<String>()
                for (i in 0 until arr.length()) s.add(arr.getString(i))
                ed.putStringSet(k, s)
            }
        }
        ed.apply()
    }

    fun toJson(c: Context): String {
        val root = JSONObject()
        root.put("app", "zikr")
        root.put("prefs", dump(Prefs.of(c)))
        root.put("stats", dump(c.getSharedPreferences("zikr_stats", Context.MODE_PRIVATE)))
        return root.toString()
    }

    fun restore(c: Context, text: String): Boolean {
        return try {
            val root = JSONObject(text)
            if (root.optString("app") != "zikr") {
                false
            } else {
                load(Prefs.of(c), root.getJSONObject("prefs"))
                load(
                    c.getSharedPreferences("zikr_stats", Context.MODE_PRIVATE),
                    root.getJSONObject("stats")
                )
                true
            }
        } catch (e: Exception) {
            false
        }
    }
}
