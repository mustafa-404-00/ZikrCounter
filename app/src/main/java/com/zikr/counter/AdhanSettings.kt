package com.zikr.counter

import android.widget.LinearLayout

object AdhanSettings {

    fun location(a: MainActivity, refresh: () -> Unit): LinearLayout {
        val ui = a.ui
        val pl = AdhanCfg.place(a)
        return ui.group(null, "الموقع", pl.name, false) { box ->
            val gps = ui.btn("تحديد موقعي تلقائياً", 0)
            gps.setOnClickListener { AdhanGps.locate(a) { refresh() } }
            box.addView(gps, ui.lp(8, ui.dp(50)))

            val city = ui.btn("اختيار مدينة", 1)
            city.setOnClickListener {
                val names = Array<CharSequence>(Places.list.size) { Places.list[it].name }
                ui.dialog().setTitle("اختار المدينة").setItems(names) { _, w ->
                    val c = Places.list[w]
                    AdhanCfg.setPlace(a, c.name, c.lat, c.lng, c.tz)
                    refresh()
                }.show()
            }
            box.addView(city, ui.lp(8, ui.dp(50)))
        }
    }

    fun calc(a: MainActivity, refresh: () -> Unit): LinearLayout {
        val ui = a.ui
        val p = a.prefs
        val ms = PrayerCalc.methods
        val cur = ms[p.getInt(AK.METHOD, 0).coerceIn(0, ms.size - 1)]
        return ui.group(null, "طريقة الحساب", cur.name, false) { box ->
            val b = ui.btn(cur.name, 1)
            b.setOnClickListener {
                val names = Array<CharSequence>(ms.size) { ms[it].name }
                ui.dialog().setTitle("طريقة الحساب").setItems(names) { _, w ->
                    p.edit().putInt(AK.METHOD, w).apply()
                    refresh()
                }.show()
            }
            box.addView(b, ui.lp(8, ui.dp(50)))
            val sel = if (p.getBoolean(AK.HANAFI, false)) 1 else 0
            ui.addChoices(box, "المذهب (وقت العصر)", listOf("الجمهور", "الحنفي"), sel) { i ->
                p.edit().putBoolean(AK.HANAFI, i == 1).apply()
                refresh()
            }
            val start = p.getInt(Hijri.KEY, 0) + 2
            ui.addSlider(box, "ضبط التاريخ الهجري", 4, start, { v -> (v - 2).toString() + " يوم" }) { v ->
                p.edit().putInt(Hijri.KEY, v - 2).apply()
            }
        }
    }
}
