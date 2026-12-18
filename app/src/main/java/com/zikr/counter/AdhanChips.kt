package com.zikr.counter

import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

class AdhanChips(private val a: MainActivity) {

    private val ui = a.ui
    private val navy = Color.parseColor("#0F2A52")
    val row = LinearLayout(a)
    private val boxes = ArrayList<LinearLayout>()
    private val nm = ArrayList<TextView>()
    private val tm = ArrayList<TextView>()
    private val ap = ArrayList<TextView>()

    init {
        row.orientation = LinearLayout.HORIZONTAL
        for (k in AdhanSchedule.prayers.indices) {
            val c = LinearLayout(a)
            c.orientation = LinearLayout.VERTICAL
            c.gravity = Gravity.CENTER
            c.setPadding(ui.dp(2), ui.dp(10), ui.dp(2), ui.dp(10))
            val n = ui.tv("", 12f, Color.WHITE, false)
            val t = ui.tv("", 14.5f, Color.WHITE, true)
            val p = ui.tv("", 10.5f, Color.WHITE, false)
            n.gravity = Gravity.CENTER
            t.gravity = Gravity.CENTER
            p.gravity = Gravity.CENTER
            c.addView(n)
            c.addView(t)
            c.addView(p)
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp.marginStart = ui.dp(3)
            lp.marginEnd = ui.dp(3)
            c.layoutParams = lp
            boxes.add(c)
            nm.add(n)
            tm.add(t)
            ap.add(p)
        }
        for (k in boxes.indices.reversed()) {
            row.addView(boxes[k])
        }
    }

    fun paint(nxIdx: Int, nxAt: Long, now: Long, curIdx: Int = -1) {
        val t = AdhanCfg.times(a, 0)
        for (k in AdhanSchedule.prayers.indices) {
            val i = AdhanSchedule.prayers[k]
            val isNext = i == nxIdx
            val isCur = i == curIdx
            val at = if (isNext) nxAt else t[i]
            val parts = AdhanSchedule.clock(a, at).split(" ")
            nm[k].text = AdhanSchedule.label(a, i, at)
            tm[k].text = parts[0]
            ap[k].text = if (parts.size > 1) parts[1] else ""
            val past = !isNext && !isCur && t[i] <= now
            val fg = when {
                isNext || isCur -> navy
                past -> ui.withAlpha(Color.WHITE, 150)
                else -> Color.WHITE
            }
            nm[k].setTextColor(fg)
            tm[k].setTextColor(fg)
            ap[k].setTextColor(fg)
            val bg = when {
                isCur -> Color.parseColor("#E6B94A")
                isNext -> Color.WHITE
                else -> ui.withAlpha(Color.WHITE, if (past) 22 else 40)
            }
            boxes[k].background = ui.round(bg, 16)
        }
    }
}
