package com.zikr.counter

import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.Toast

/** Single place that answers: can adhan/dhikr actually fire on time? */
object Reliability {

    fun exactAllowed(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    fun batteryExempt(c: Context): Boolean {
        val pm = c.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(c.packageName)
    }

    fun nextDhikrText(c: Context): String {
        val p = Prefs.of(c)
        if (!p.getBoolean(Keys.R_ON, false)) return "الذكر مقفول — دوس الأيقونة لتشغيله"
        val at = p.getLong("r_next_at", 0L)
        val left = at - System.currentTimeMillis()
        if (at <= 0L || left <= 0L) return "الذكر الجاي: دلوقتي"
        val s = (left + 999L) / 1000L
        val m = s / 60
        val ss = s % 60
        return if (m > 0) "الذكر الجاي بعد " + m + " دقيقة و" + ss + " ثانية"
        else "الذكر الجاي بعد " + ss + " ثانية"
    }

    /** Status card with one-tap fixes; shown on adhan and dhikr pages. */
    fun card(a: MainActivity): LinearLayout {
        val ui = a.ui
        val exact = exactAllowed(a)
        val batt = batteryExempt(a)
        val ok = exact && batt
        return ui.group(
            null, "دقة التوقيت",
            if (ok) "✅ المنبهات الدقيقة والبطارية مظبوطين" else "⚠️ في حاجة ممكن تأخّر الأذان والذكر",
            false
        ) { box ->
            box.addView(
                ui.note(
                    (if (exact) "✅ المنبهات الدقيقة مسموحة" else "❌ المنبهات الدقيقة مش مسموحة — ممكن التأخير يوصل دقايق") +
                        "\n" +
                        (if (batt) "✅ التطبيق مستثنى من توفير البطارية"
                        else "❌ توفير البطارية شغّال على التطبيق — على أوبو ممكن يأخّر أو يوقف الشغل في الخلفية")
                ), ui.lp(4)
            )
            if (!exact && Build.VERSION.SDK_INT >= 31) {
                val b = ui.btn("السماح بالمنبهات الدقيقة", 0)
                b.setOnClickListener {
                    try {
                        a.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:" + a.packageName)
                            )
                        )
                    } catch (e: Exception) {
                        Toast.makeText(a, "مقدرتش أفتح الإعداد", Toast.LENGTH_SHORT).show()
                    }
                }
                box.addView(b, ui.lp(10, ui.dp(50)))
            }
            if (!batt) {
                val b = ui.btn("استثناء التطبيق من توفير البطارية", 0)
                b.setOnClickListener {
                    try {
                        a.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:" + a.packageName)
                            )
                        )
                    } catch (e: Exception) {
                        Toast.makeText(a, "مقدرتش أفتح الإعداد", Toast.LENGTH_SHORT).show()
                    }
                }
                box.addView(b, ui.lp(10, ui.dp(50)))
            }
        }
    }
}
