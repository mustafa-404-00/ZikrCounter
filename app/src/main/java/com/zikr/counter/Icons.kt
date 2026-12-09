package com.zikr.counter

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

object Icons {
    const val HOME = "P 12,3 2,12 5,12 5,21 10,21 10,15 14,15 14,21 19,21 19,12 22,12"
    const val TARGET = "C 12,12 9.5;C 12,12 6.8|C 12,12 3.4"
    const val WAVE = "R 2.2,9 2.8 6 1.4|R 6.4,6 2.8 12 1.4|R 10.6,3 2.8 18 1.4|R 14.8,7 2.8 10 1.4|R 19,9.5 2.8 5 1.4"
    const val GEAR = "P 19.38,10.17 22.06,10.33 22.06,13.67 19.38,13.83 19.22,14.38 19.02,14.91 18.79,15.42 18.51,15.92 20.30,17.93 17.93,20.30 15.92,18.51 15.42,18.79 14.91,19.02 14.38,19.22 13.83,19.38 13.67,22.06 10.33,22.06 10.17,19.38 9.62,19.22 9.09,19.02 8.58,18.79 8.08,18.51 6.07,20.30 3.70,17.93 5.49,15.92 5.21,15.42 4.98,14.91 4.78,14.38 4.62,13.83 1.94,13.67 1.94,10.33 4.62,10.17 4.78,9.62 4.98,9.09 5.21,8.58 5.49,8.08 3.70,6.07 6.07,3.70 8.08,5.49 8.58,5.21 9.09,4.98 9.62,4.78 10.17,4.62 10.33,1.94 13.67,1.94 13.83,4.62 14.38,4.78 14.91,4.98 15.42,5.21 15.92,5.49 17.93,3.70 20.30,6.07 18.51,8.08 18.79,8.58 19.02,9.09 19.22,9.62;C 12,12 3.4"
    const val PLUS = "R 10.8,4.5 2.4 15 1.2|R 4.5,10.8 15 2.4 1.2"
    const val PLAY = "P 7,4.5 19.5,12 7,19.5"
    const val STOP = "R 6,6 12 12 2.2"
    const val TRASH = "P 6,9 18,9 17,20.5 7,20.5|R 4,5.5 16 2 1|R 9.5,3 5 2.5 1"
    const val CHEVRON = "P 5.2,9 6.8,7.4 12,12.6 17.2,7.4 18.8,9 12,15.8"
    const val CHECK = "P 4,12.6 5.6,11 9.5,14.9 18.4,6 20,7.6 9.5,18.1"
    const val CLOSE = "P 5.6,4 12,10.4 18.4,4 20,5.6 13.6,12 20,18.4 18.4,20 12,13.6 5.6,20 4,18.4 10.4,12 4,5.6"
    const val SHAPE = "R 3,3 10 10 2.4|C 16.5,16.5 4.6"
    const val DROP = "P 12.00,2.20 17.59,11.09 18.06,11.98 18.38,12.92 18.56,13.91 18.59,14.92 18.47,15.91 18.19,16.88 17.78,17.79 17.23,18.63 16.55,19.38 15.78,20.01 14.91,20.52 13.98,20.90 13.00,21.12 12.00,21.20 11.00,21.12 10.02,20.90 9.09,20.52 8.22,20.01 7.45,19.38 6.77,18.63 6.22,17.79 5.81,16.88 5.53,15.91 5.41,14.92 5.44,13.91 5.62,12.92 5.94,11.98 6.41,11.09"
    const val MOVE = "P 12,2 16,6.2 13,6.2 13,11 17.8,11 17.8,8 22,12 17.8,16 17.8,13 13,13 13,17.8 16,17.8 12,22 8,17.8 11,17.8 11,13 6.2,13 6.2,16 2,12 6.2,8 6.2,11 11,11 11,6.2 8,6.2"
    const val EYE = "P 1.50,12.00 2.55,9.38 3.60,8.40 4.65,7.72 5.70,7.20 6.75,6.80 7.80,6.50 8.85,6.28 9.90,6.12 10.95,6.03 12.00,6.00 13.05,6.03 14.10,6.12 15.15,6.28 16.20,6.50 17.25,6.80 18.30,7.20 19.35,7.72 20.40,8.40 21.45,9.38 22.50,12.00 21.45,14.62 20.40,15.60 19.35,16.28 18.30,16.80 17.25,17.20 16.20,17.50 15.15,17.72 14.10,17.88 13.05,17.97 12.00,18.00 10.95,17.97 9.90,17.88 8.85,17.72 7.80,17.50 6.75,17.20 5.70,16.80 4.65,16.28 3.60,15.60 2.55,14.62;C 12,12 3.4|C 12,12 1.4"
    const val NOTE = "C 7.5,17.5 3.6|R 10,4 2.2 13.5 1|P 12,4 20,6.8 20,10.6 12,7.8"
    const val INFO = "C 12,12 10;C 12,12 8.2|R 10.9,10.4 2.2 6.8 1|C 12,7.4 1.3"
    const val HEART = "P 12.00,8.00 12.09,7.48 12.28,6.90 12.65,6.19 13.20,5.45 13.95,4.76 14.88,4.22 15.94,3.91 17.08,3.86 18.24,4.10 19.32,4.62 20.26,5.38 20.98,6.33 21.44,7.43 21.60,8.60 21.44,9.80 20.98,10.99 20.26,12.14 19.32,13.24 18.24,14.30 17.08,15.31 15.94,16.29 14.88,17.23 13.95,18.12 13.20,18.95 12.65,19.70 12.28,20.33 12.09,20.80 12.00,21.20 11.91,20.80 11.72,20.33 11.35,19.70 10.80,18.95 10.05,18.12 9.12,17.23 8.06,16.29 6.92,15.31 5.76,14.30 4.68,13.24 3.74,12.14 3.02,10.99 2.56,9.80 2.40,8.60 2.56,7.43 3.02,6.33 3.74,5.38 4.68,4.62 5.76,4.10 6.92,3.86 8.06,3.91 9.12,4.22 10.05,4.76 10.80,5.45 11.35,6.19 11.72,6.90 11.91,7.48"
    const val TEXT = "P 4,5 20,5 20,8 13.6,8 13.6,19 10.4,19 10.4,8 4,8"
}

class IconView(ctx: Context, spec: String, tint: Int) : View(ctx) {

    private val paths = ArrayList<Path>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        paint.style = Paint.Style.FILL
        paint.color = tint
        for (group in spec.split("|")) {
            val path = Path()
            path.fillType = Path.FillType.EVEN_ODD
            for (el in group.split(";")) {
                val t = el.trim()
                if (t.isEmpty()) continue
                val parts = t.substring(1).trim().split(" ")
                val kind = t[0]
                if (kind == 'P') {
                    var first = true
                    for (pt in parts) {
                        val xy = pt.split(",")
                        val x = xy[0].toFloat()
                        val y = xy[1].toFloat()
                        if (first) {
                            path.moveTo(x, y)
                            first = false
                        } else {
                            path.lineTo(x, y)
                        }
                    }
                    path.close()
                } else if (kind == 'C') {
                    val xy = parts[0].split(",")
                    path.addCircle(xy[0].toFloat(), xy[1].toFloat(), parts[1].toFloat(), Path.Direction.CW)
                } else if (kind == 'R') {
                    val xy = parts[0].split(",")
                    val x = xy[0].toFloat()
                    val y = xy[1].toFloat()
                    val w = parts[1].toFloat()
                    val h = parts[2].toFloat()
                    val r = parts[3].toFloat()
                    path.addRoundRect(RectF(x, y, x + w, y + h), r, r, Path.Direction.CW)
                }
            }
            paths.add(path)
        }
    }

    fun setTint(c: Int) {
        paint.color = c
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height) / 24f
        canvas.save()
        canvas.translate((width - 24f * s) / 2f, (height - 24f * s) / 2f)
        canvas.scale(s, s)
        for (p in paths) canvas.drawPath(p, paint)
        canvas.restore()
    }
}
