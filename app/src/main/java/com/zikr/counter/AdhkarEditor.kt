package com.zikr.counter

import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

object AdhkarEditor {

    private fun input(a: MainActivity, hint: String, init: String, multi: Boolean, num: Boolean): EditText {
        val ui = a.ui
        val pal = ui.pal
        val e = EditText(a)
        e.hint = hint
        e.setText(init)
        e.setTextColor(pal.text)
        e.setHintTextColor(pal.sub)
        e.typeface = ui.bodyFace
        e.textSize = 16f
        e.background = ui.round(pal.chip, 14)
        e.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
        if (num) {
            e.inputType = InputType.TYPE_CLASS_NUMBER
        } else if (multi) {
            e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            e.minLines = 3
            e.gravity = Gravity.TOP or Gravity.START
        } else {
            e.inputType = InputType.TYPE_CLASS_TEXT
        }
        return e
    }

    fun show(a: MainActivity, old: Dhikr?, onDone: () -> Unit) {
        val ui = a.ui
        val form = LinearLayout(a)
        form.orientation = LinearLayout.VERTICAL
        form.setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(8))

        val fName = input(a, "اسم الذكر (مثلاً: دعاء قبل النوم)", old?.title ?: "", false, false)
        val fText = input(a, "نص الذكر (اختياري)", old?.text ?: "", true, false)
        val fCount = input(a, "عدد المرات", (old?.count ?: 1).toString(), false, true)
        var w = old?.whenIdx ?: 0

        form.addView(fName)
        form.addView(fText, ui.lp(10))
        form.addView(fCount, ui.lp(10))
        ui.addChoices(form, "يظهر في", listOf("الصباح والمساء", "الصباح", "المساء"), w) { w = it }

        val sv = ScrollView(a)
        sv.addView(form)

        ui.dialog()
            .setTitle(if (old == null) "إضافة ذكر" else "تعديل الذكر")
            .setView(sv)
            .setPositiveButton("حفظ") { _, _ ->
                val name = fName.text.toString().trim()
                val text = fText.text.toString().trim()
                val cnt = (fCount.text.toString().toIntOrNull() ?: 1).coerceIn(1, 1000)
                if (name.isEmpty() && text.isEmpty()) {
                    Toast.makeText(a, "اكتب اسم الذكر أو نصه", Toast.LENGTH_SHORT).show()
                } else {
                    val title = if (name.isEmpty()) text.take(30) else name
                    val all = AdhkarStore.loadCustom(a).toMutableList()
                    if (old == null) {
                        all.add(Dhikr("c" + System.currentTimeMillis(), title, text, cnt, true, w))
                    } else {
                        val i = all.indexOfFirst { it.id == old.id }
                        if (i >= 0) all[i] = Dhikr(old.id, title, text, cnt, true, w)
                    }
                    AdhkarStore.saveCustom(a, all)
                    onDone()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    fun confirmDelete(a: MainActivity, d: Dhikr, onDone: () -> Unit) {
        a.ui.dialog()
            .setTitle("مسح الذكر؟")
            .setMessage(d.title)
            .setPositiveButton("مسح") { _, _ ->
                AdhkarStore.saveCustom(a, AdhkarStore.loadCustom(a).filter { it.id != d.id })
                onDone()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
