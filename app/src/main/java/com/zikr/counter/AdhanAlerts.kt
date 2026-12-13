package com.zikr.counter

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.Toast

object AdhanAlerts {

    private fun mins(v: Int): String = if (v == 0) "مغلق" else v.toString() + " دقيقة"

    fun alerts(a: MainActivity): LinearLayout {
        val ui = a.ui
        val p = a.prefs
        return ui.group(null, "التنبيهات والصوت", "قبل الأذان وبعده ومستوى الصوت", false) { box ->
            ui.addSlider(box, "تذكير قبل الأذان", 30, p.getInt(AK.PRE, 10), { v -> mins(v) }) { v ->
                p.edit().putInt(AK.PRE, v).apply()
            }
            ui.addSlider(box, "تذكير بعد الأذان", 60, p.getInt(AK.POST, 0), { v -> mins(v) }) { v ->
                p.edit().putInt(AK.POST, v).apply()
            }
            ui.addSlider(box, "مستوى صوت الأذان", 100, p.getInt(AK.VOL, 100), { v -> v.toString() + "%" }) { v ->
                p.edit().putInt(AK.VOL, v).apply()
            }
            val bat = ui.btn("استثناء التطبيق من توفير البطارية", 1)
            bat.setOnClickListener {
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
            box.addView(bat, ui.lp(14, ui.dp(50)))
        }
    }

    private fun signed(v: Int): String {
        val d = v - 10
        return if (d > 0) "+" + d + " د" else d.toString() + " د"
    }

    fun adjust(a: MainActivity): LinearLayout {
        val ui = a.ui
        val p = a.prefs
        return ui.group(null, "ضبط الدقايق", "لو عاوز توافق تقويم مسجدك", false) { box ->
            for (i in 0 until 6) {
                val start = p.getInt(AK.adj(i), 0) + 10
                ui.addSlider(box, PrayerCalc.names[i], 20, start, { v -> signed(v) }) { v ->
                    p.edit().putInt(AK.adj(i), v - 10).apply()
                }
            }
            box.addView(ui.note("التعديل يظهر في الجدول لما تفتح الصفحة تاني."), ui.lp(10))
        }
    }
}
