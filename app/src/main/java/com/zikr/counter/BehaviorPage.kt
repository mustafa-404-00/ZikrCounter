package com.zikr.counter

import android.content.Intent
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout

object BehaviorSection {

    fun addTo(a: MainActivity, root: LinearLayout) {
        val ui = a.ui
        val prefs = a.prefs

        root.addView(
            ui.group(Icons.MOVE, "الحركة", "التصاق، تبهيت، قفل المكان", false) { b ->
                ui.addSwitch(
                    b, "تلتصق بحافة الشاشة", "بعد ما تسيبها بتروح لأقرب حافة",
                    prefs.getBoolean(Keys.SNAP, false)
                ) { v -> Prefs.setBool(a, Keys.SNAP, v) }
                ui.addSwitch(
                    b, "نصها يدخل في الحافة", "مع الالتصاق، نص الدايرة بس هو اللي يبان",
                    prefs.getBoolean(Keys.PEEK, false)
                ) { v -> Prefs.setBool(a, Keys.PEEK, v) }
                ui.addSwitch(
                    b, "تبهت لما متستخدمهاش", "بعد 3 ثواني من آخر لمسة بتبقى أشفّ",
                    prefs.getBoolean(Keys.FADE, false)
                ) { v -> Prefs.setBool(a, Keys.FADE, v) }
                ui.addSwitch(
                    b, "قفل مكانها", "عشان متتحركش بالغلط",
                    prefs.getBoolean(Keys.LOCK, false)
                ) { v -> Prefs.setBool(a, Keys.LOCK, v) }
                ui.addSwitch(
                    b, "تفتكر آخر مكان", null,
                    prefs.getBoolean(Keys.REMEMBER, true)
                ) { v -> Prefs.setBool(a, Keys.REMEMBER, v) }
            }, ui.lp(12)
        )

        root.addView(
            ui.group(Icons.CLOSE, "الرمي والضغط", "رمي الدايرة لإخفائها، والضغطة الطويلة", false) { b ->
                ui.addSwitch(
                    b, "رمي الدايرة للإخفاء", "اسحبها لتحت لحد علامة ✕ زي ماسنجر",
                    prefs.getBoolean(Keys.DRAG_DISMISS, true)
                ) { v -> Prefs.setBool(a, Keys.DRAG_DISMISS, v) }
                ui.addChoices(
                    b, "لما أرميها", listOf("إخفاء (ترجع من الإشعار)", "إيقاف تام"),
                    prefs.getInt(Keys.DISMISS_ACT, 0).coerceIn(0, 1)
                ) { i -> Prefs.setInt(a, Keys.DISMISS_ACT, i) }
                ui.addSwitch(
                    b, "ضغطتين سريعتين = تراجع عدّة", "بيبطّأ العد السريع شوية",
                    prefs.getBoolean(Keys.UNDO2, false)
                ) { v -> Prefs.setBool(a, Keys.UNDO2, v) }
                ui.addChoices(
                    b, "الضغطة الطويلة", listOf("تصفير", "قائمة", "لا شيء"),
                    prefs.getInt(Keys.LONG_ACTION, 0).coerceIn(0, 2)
                ) { i -> Prefs.setInt(a, Keys.LONG_ACTION, i) }
                ui.addSlider(
                    b, "مدة الضغطة الطويلة", 32,
                    ((prefs.getInt(Keys.LONG_MS, 800) - 400) / 50).coerceIn(0, 32),
                    { p -> (400 + p * 50).toString() + " ms" }
                ) { p -> Prefs.setInt(a, Keys.LONG_MS, 400 + p * 50) }
            }, ui.lp(12)
        )

        root.addView(
            ui.group(Icons.EYE, "الإخفاء التلقائي", "في الألعاب والتطبيقات", false) { b ->
                val ut = ui.note(a.usageStatus())
                ut.textSize = 13f
                a.usageText = ut
                b.addView(ut, ui.lp(4))

                val grant = ui.btn("فتح صلاحية الوصول لاستخدام التطبيقات", 1)
                grant.setOnClickListener {
                    a.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
                b.addView(grant, ui.lp(10, ui.dp(48)))

                ui.addSwitch(
                    b, "إخفاء مؤقت الآن", "ترجع تظهر لما تقفله أو من الإشعار",
                    prefs.getBoolean(Keys.PAUSED, false)
                ) { v -> Prefs.setBool(a, Keys.PAUSED, v) }
                ui.addSwitch(
                    b, "تختفي في الألعاب", "بتتعرف على الألعاب تلقائياً (بعضها ممكن متتعرفش)",
                    prefs.getBoolean(Keys.HIDE_GAMES, true)
                ) { v -> Prefs.setBool(a, Keys.HIDE_GAMES, v) }
                ui.addSwitch(
                    b, "تختفي لما تتقفل الشاشة", null,
                    prefs.getBoolean(Keys.HIDE_LOCK, true)
                ) { v -> Prefs.setBool(a, Keys.HIDE_LOCK, v) }
                ui.addSwitch(
                    b, "تختفي في الوضع العرضي", "لما الموبايل يبقى مقلوب بالعرض",
                    prefs.getBoolean(Keys.HIDE_LAND, false)
                ) { v -> Prefs.setBool(a, Keys.HIDE_LAND, v) }
                ui.addSwitch(
                    b, "تختفي في الشاشة الكاملة (تجريبي)", "أي تطبيق أو فيديو مخبّي شريط الحالة",
                    prefs.getBoolean(Keys.HIDE_FULL, false)
                ) { v -> Prefs.setBool(a, Keys.HIDE_FULL, v) }

                b.addView(pickerButton(a, "تطبيقات تختفي فيها", Keys.HIDE_APPS), ui.lp(12, ui.dp(48)))

                ui.addSwitch(
                    b, "العكس: تظهر في تطبيقات محددة بس", "لما تفعّله بتختفي في أي تطبيق مش في القائمة",
                    prefs.getBoolean(Keys.SHOW_ONLY, false)
                ) { v -> Prefs.setBool(a, Keys.SHOW_ONLY, v) }
                b.addView(pickerButton(a, "تطبيقات تظهر فيها بس", Keys.SHOW_APPS), ui.lp(8, ui.dp(48)))
            }, ui.lp(12)
        )
    }

    private fun pickerButton(a: MainActivity, title: String, key: String): Button {
        val btn = a.ui.btn("", 1)

        fun refresh() {
            btn.text = title + " (" + Prefs.getSet(a, key).size + ")"
        }

        refresh()
        btn.setOnClickListener {
            pickApps(a, title, key) { refresh() }
        }
        return btn
    }

    private fun pickApps(a: MainActivity, title: String, key: String, onSaved: () -> Unit) {
        val pm = a.packageManager
        val intent = Intent(Intent.ACTION_MAIN)
        intent.addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = pm.queryIntentActivities(intent, 0)

        val seen = HashSet<String>()
        val items = ArrayList<Pair<String, String>>()
        for (ri in infos) {
            val pkg = ri.activityInfo.packageName
            if (pkg == a.packageName) continue
            if (!seen.add(pkg)) continue
            items.add(Pair(ri.loadLabel(pm).toString(), pkg))
        }
        items.sortBy { it.first.lowercase() }

        val chosen = HashSet<String>(Prefs.getSet(a, key))
        val labels = Array(items.size) { items[it].first }
        val checked = BooleanArray(items.size) { chosen.contains(items[it].second) }

        a.ui.dialog()
            .setTitle(title)
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                if (isChecked) {
                    chosen.add(items[which].second)
                } else {
                    chosen.remove(items[which].second)
                }
            }
            .setPositiveButton("حفظ") { _, _ ->
                Prefs.setSet(a, key, chosen)
                onSaved()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
