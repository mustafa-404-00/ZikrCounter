package com.zikr.counter

import android.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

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

/**
 * One curated theme family. [accent]/[accent2] are a hand-picked pair
 * (never a hue rotation — that is what made the old colours look
 * random), and [tintHue] is the hue every neutral surface is tinted
 * toward, so background, cards, chips, lines and text always belong
 * to the same family as the accent.
 */
class Fam(
    val name: String,
    val accent: Int,
    val accent2: Int,
    val tintHue: Float
)

object Themes {

    // Index order is stable: an existing saved choice keeps its hue
    // family (0 emerald … 9 slate), the two new families are appended.
    val fams: List<Fam> = listOf(
        Fam("Emerald", c("#0E7C5B"), c("#C9A24B"), 162f),
        Fam("Ocean", c("#0E7490"), c("#14B8A6"), 193f),
        Fam("Sapphire", c("#1D4ED8"), c("#7C9EFF"), 224f),
        Fam("Orchid", c("#7C3AED"), c("#D977C5"), 262f),
        Fam("Rose", c("#BE3455"), c("#E879A6"), 343f),
        Fam("Amber", c("#B45309"), c("#D9A404"), 32f),
        Fam("Sand", c("#8A6D4B"), c("#C9A24B"), 36f),
        Fam("Forest", c("#3F7A1E"), c("#A3B81C"), 96f),
        Fam("Ruby", c("#B91C1C"), c("#EA7A28"), 4f),
        Fam("Slate", c("#475569"), c("#38A3C7"), 215f),
        Fam("Gold Night", c("#A87E14"), c("#31517D"), 222f),
        Fam("Mint", c("#0F766E"), c("#E0A81C"), 174f)
    )

    private fun c(hex: String): Int = Color.parseColor(hex)

    private fun hsv(h: Float, s: Float, v: Float): Int {
        var hh = h % 360f
        if (hh < 0f) hh += 360f
        return Color.HSVToColor(
            floatArrayOf(hh, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
        )
    }

    /** Blend [col] toward [target] by [f] (0 = col, 1 = target). */
    private fun mix(col: Int, target: Int, f: Float): Int = Color.rgb(
        (Color.red(col) + (Color.red(target) - Color.red(col)) * f).toInt(),
        (Color.green(col) + (Color.green(target) - Color.green(col)) * f).toInt(),
        (Color.blue(col) + (Color.blue(target) - Color.blue(col)) * f).toInt()
    )

    private fun luminance(col: Int): Double {
        fun lin(v: Int): Double {
            val x = v / 255.0
            return if (x <= 0.03928) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(Color.red(col)) +
            0.7152 * lin(Color.green(col)) +
            0.0722 * lin(Color.blue(col))
    }

    private fun contrast(a: Int, b: Int): Double {
        val la = luminance(a); val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** Readable ink on top of [accent]: whichever of white / deep ink
     *  actually contrasts more, computed — never guessed. */
    private fun onAccentFor(accent: Int): Int {
        val ink = c("#171106")
        return if (contrast(accent, Color.WHITE) >= contrast(accent, ink))
            Color.WHITE else ink
    }

    /**
     * Prayer Sky glass palette, now tinted by the chosen theme: the
     * living sky stays, but accent, buttons, navigation and card tint
     * follow the theme the user picked instead of ignoring it.
     */
    fun skyPal(famIdx: Int): Pal {
        val f = fams[famIdx.coerceIn(0, fams.size - 1)]
        val accent = mix(f.accent, Color.WHITE, 0.38f)
        val cardBase = hsv(f.tintHue, 0.45f, 0.16f)
        val chipBase = hsv(f.tintHue, 0.40f, 0.24f)
        return Pal(
            f.name, true,
            hsv(f.tintHue, 0.55f, 0.13f),
            Color.argb(168, Color.red(cardBase), Color.green(cardBase),
                Color.blue(cardBase)),
            c("#F8F3E4"),
            hsv(f.tintHue, 0.14f, 0.84f),
            accent,
            mix(f.accent2, Color.WHITE, 0.30f),
            onAccentFor(accent),
            c("#E6B94A"),
            hsv(f.tintHue, 0.50f, 0.18f),
            Color.argb(110, Color.red(chipBase), Color.green(chipBase),
                Color.blue(chipBase)),
            Color.argb(80, 255, 255, 255)
        )
    }

    /**
     * Build the full token set for one family. Every neutral is the
     * family hue at a fixed, quiet saturation/value step, so light,
     * dark and black modes are the same theme at three depths — not
     * three unrelated colour schemes.
     */
    fun build(famIdx: Int, dark: Boolean, black: Boolean): Pal =
        buildFam(fams[famIdx.coerceIn(0, fams.size - 1)], dark, black)

    fun buildFam(f: Fam, dark: Boolean, black: Boolean): Pal {
        val h = f.tintHue
        if (!dark) {
            return Pal(
                f.name, false,
                hsv(h, 0.055f, 0.968f),          // bg: whisper of the hue
                Color.WHITE,                     // card
                hsv(h, 0.32f, 0.115f),           // text
                hsv(h, 0.16f, 0.40f),            // sub
                f.accent,
                f.accent2,
                onAccentFor(f.accent),
                c("#B98A1E"),                    // gold
                hsv(h, 0.10f, 0.93f),            // preview surface
                hsv(h, 0.085f, 0.925f),          // chip
                hsv(h, 0.10f, 0.875f)            // line
            )
        }
        // Dark accents are lifted toward white so they stay readable
        // on deep surfaces without turning neon.
        val accent = mix(f.accent, Color.WHITE, 0.30f)
        val accent2 = mix(f.accent2, Color.WHITE, 0.22f)
        return Pal(
            f.name, true,
            if (black) Color.BLACK else hsv(h, 0.34f, 0.070f),
            if (black) hsv(h, 0.20f, 0.075f) else hsv(h, 0.27f, 0.115f),
            hsv(h, 0.05f, 0.96f),
            hsv(h, 0.11f, 0.70f),
            accent,
            accent2,
            onAccentFor(accent),
            c("#E6B94A"),
            if (black) hsv(h, 0.22f, 0.10f) else hsv(h, 0.30f, 0.15f),
            if (black) hsv(h, 0.18f, 0.125f) else hsv(h, 0.24f, 0.17f),
            if (black) hsv(h, 0.16f, 0.17f) else hsv(h, 0.20f, 0.215f)
        )
    }

    /** Index of the fully custom colour family. */
    const val CUSTOM = 12

    /** A family built from any colour the user picks: the partner
     *  colour is a harmonious neighbour, neutrals tint to its hue. */
    fun customFam(accent: Int): Fam {
        val hsvArr = FloatArray(3)
        Color.colorToHSV(accent, hsvArr)
        val partner = hsv(hsvArr[0] + 36f, (hsvArr[1] * 0.85f).coerceIn(0.25f, 0.9f),
            (hsvArr[2] * 0.92f).coerceIn(0.35f, 0.95f))
        return Fam("Custom", accent, partner, hsvArr[0])
    }

    fun buildCustom(accent: Int, dark: Boolean, black: Boolean): Pal =
        buildFam(customFam(accent), dark, black)

    fun livingPalCustom(accent: Int): Pal = livingPalFam(customFam(accent))

    /** Glass palette over any living theme, tinted by the family. */
    fun livingPal(famIdx: Int): Pal =
        livingPalFam(fams[famIdx.coerceIn(0, fams.size - 1)])

    fun livingPalFam(f: Fam): Pal {
        val accent = mix(f.accent, Color.WHITE, 0.38f)
        val cardBase = hsv(f.tintHue, 0.45f, 0.16f)
        val chipBase = hsv(f.tintHue, 0.40f, 0.24f)
        return Pal(
            f.name, true,
            hsv(f.tintHue, 0.55f, 0.13f),
            Color.argb(168, Color.red(cardBase), Color.green(cardBase), Color.blue(cardBase)),
            c("#F8F3E4"),
            hsv(f.tintHue, 0.14f, 0.84f),
            accent,
            mix(f.accent2, Color.WHITE, 0.30f),
            onAccentFor(accent),
            c("#E6B94A"),
            hsv(f.tintHue, 0.50f, 0.18f),
            Color.argb(110, Color.red(chipBase), Color.green(chipBase), Color.blue(chipBase)),
            Color.argb(80, 255, 255, 255)
        )
    }
}
