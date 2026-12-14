package com.zikr.counter

import android.graphics.Color

class Pal(
    val name: String,
    val dark: Boolean,
    val bg: Int,
    val card: Int,
    val text: Int,
    val sub: Int,
    val accent: Int,
    val accent2: Int,
    val onAccent: Int,
    val gold: Int,
    val preview: Int,
    val chip: Int,
    val line: Int
)

class Fam(val name: String, val accent: Int)

object Themes {
    val fams: List<Fam> = listOf(
        Fam("Emerald", Color.parseColor("#059669")),
        Fam("Ocean", Color.parseColor("#0891B2")),
        Fam("Sapphire", Color.parseColor("#2563EB")),
        Fam("Orchid", Color.parseColor("#9333EA")),
        Fam("Rose", Color.parseColor("#E11D48")),
        Fam("Amber", Color.parseColor("#D97706")),
        Fam("Sand", Color.parseColor("#A98467")),
        Fam("Forest", Color.parseColor("#4D7C0F")),
        Fam("Ruby", Color.parseColor("#B91C1C")),
        Fam("Slate", Color.parseColor("#475569"))
    )

    private fun hsv(h: Float, s: Float, v: Float): Int {
        var hh = h % 360f
        if (hh < 0f) hh += 360f
        return Color.HSVToColor(floatArrayOf(hh, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
    }

    /** Glass palette used over the living Prayer Sky background. */
    fun skyPal(): Pal = Pal(
        "Prayer Sky", true,
        Color.parseColor("#0A1430"),
        Color.argb(148, 10, 18, 40),
        Color.parseColor("#F7F0DC"),
        Color.parseColor("#C9D4E8"),
        Color.parseColor("#E6B94A"),
        Color.parseColor("#F0A35E"),
        Color.parseColor("#231600"),
        Color.parseColor("#E6B94A"),
        Color.parseColor("#101E42"),
        Color.argb(96, 22, 36, 72),
        Color.argb(72, 255, 255, 255)
    )

    fun build(famIdx: Int, dark: Boolean, black: Boolean): Pal {
        val f = fams[famIdx.coerceIn(0, fams.size - 1)]
        val h = FloatArray(3)
        Color.colorToHSV(f.accent, h)
        val hue = h[0]
        val sat = h[1]
        val value = h[2]

        if (!dark) {
            return Pal(
                f.name, false,
                hsv(hue, 0.04f, 0.97f),
                Color.WHITE,
                hsv(hue, 0.35f, 0.13f),
                hsv(hue, 0.14f, 0.46f),
                f.accent,
                hsv(hue + 32f, sat, value * 0.85f),
                Color.WHITE,
                Color.parseColor("#C99A2E"),
                hsv(hue, 0.55f, 0.20f),
                hsv(hue, 0.07f, 0.935f),
                hsv(hue, 0.08f, 0.90f)
            )
        }
        val bg = if (black) Color.BLACK else hsv(hue, 0.30f, 0.075f)
        val card = if (black) hsv(hue, 0.18f, 0.085f) else hsv(hue, 0.24f, 0.125f)
        return Pal(
            f.name, true,
            bg,
            card,
            hsv(hue, 0.04f, 0.95f),
            hsv(hue, 0.10f, 0.66f),
            hsv(hue, sat * 0.7f, maxOf(value, 0.92f)),
            hsv(hue + 32f, sat * 0.7f, 0.75f),
            hsv(hue, 0.75f, 0.10f),
            Color.parseColor("#E6B94A"),
            if (black) Color.BLACK else hsv(hue, 0.40f, 0.05f),
            if (black) hsv(hue, 0.18f, 0.15f) else hsv(hue, 0.22f, 0.19f),
            if (black) hsv(hue, 0.15f, 0.17f) else hsv(hue, 0.20f, 0.20f)
        )
    }
}
