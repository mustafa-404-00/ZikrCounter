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
    val line: Int,
    /** Card corner radius of this theme's identity (dp). */
    val radius: Int = 24,
    /** One-line mood of the theme, shown in the showcase. */
    val tagline: String = ""
)

/**
 * One complete theme identity — not just a colour. Beyond the accent
 * pair, each theme carries its own surface saturation/depth (how warm
 * or cool, how deep its backgrounds and cards feel), its own gold,
 * its own card corner radius and a mood line, so background, cards,
 * chips, icons and text all belong to one personality.
 * [sat] scales how strongly neutrals are tinted toward [tintHue];
 * [deep] scales dark-mode surface depth (lower = deeper).
 */
class Fam(
    val name: String,
    val accent: Int,
    val accent2: Int,
    val tintHue: Float,
    val tagline: String = "",
    val sat: Float = 1f,
    val deep: Float = 1f,
    val goldHex: String = "#C9A24B",
    val radius: Int = 24
)

object Themes {

    // Stored index order is stable forever: 0..11 are the original
    // families, 12 is CUSTOM (see below), and the delicious families
    // appended later live at 13..17 so no saved choice ever changes
    // meaning. [famAt] resolves a stored index to its family.
    val fams: List<Fam> = listOf(
        Fam("Emerald", c("#0E7C5B"), c("#C9A24B"), 162f, "زمرد ودهب، هيبة المسجد", 1f, 1f, "#C9A24B", 24),
        Fam("Ocean", c("#0E7490"), c("#14B8A6"), 193f, "موج هادي ونسيم بحر", 1f, 0.95f, "#D9B45B", 26),
        Fam("Sapphire", c("#1D4ED8"), c("#7C9EFF"), 224f, "ليل صافي ونجوم بعيدة", 1.05f, 0.9f, "#E3C878", 20),
        Fam("Orchid", c("#7C3AED"), c("#D977C5"), 262f, "بنفسج ناعم وحلم هادي", 1f, 0.95f, "#E0B45C", 28),
        Fam("Rose", c("#BE3455"), c("#E879A6"), 343f, "وردي دافي ولمسة حنية", 1.05f, 1f, "#DFA94E", 28),
        Fam("Amber", c("#B45309"), c("#D9A404"), 32f, "كهرمان ودفا شمس العصر", 1.15f, 1f, "#E8B33C", 22),
        Fam("Sand", c("#8A6D4B"), c("#C9A24B"), 36f, "رمل هادي وبيوت طين", 0.85f, 1.05f, "#C9A24B", 18),
        Fam("Forest", c("#3F7A1E"), c("#A3B81C"), 96f, "غابة خضرا بعد المطر", 1.1f, 0.95f, "#D9B45B", 24),
        Fam("Ruby", c("#B91C1C"), c("#EA7A28"), 4f, "ياقوت ونار دافية", 1.1f, 0.92f, "#E8A83C", 20),
        Fam("Slate", c("#475569"), c("#38A3C7"), 215f, "رمادي راقي وهدوء تام", 0.7f, 0.95f, "#C9A24B", 16),
        Fam("Gold Night", c("#A87E14"), c("#31517D"), 222f, "دهب على كحلي، ليلة فخمة", 1f, 0.85f, "#E6B94A", 22),
        Fam("Mint", c("#0F766E"), c("#E0A81C"), 174f, "نعناع منعش وصباح جديد", 0.95f, 1f, "#DFA94E", 26),
        // Delicious families (stored indices 13..17).
        Fam("Chocolate", c("#9A5A30"), c("#D98E4A"), 24f,
            "شوكولاتة دافية ونحاس وكراميل", 1.55f, 1.5f, "#E0A458", 26),
        Fam("Olive", c("#6B7A2A"), c("#A8B545"), 72f,
            "زيتي هادي وبركة الزيتون", 1.3f, 1.3f, "#D9B45B", 22),
        Fam("Pistachio", c("#5E8C4A"), c("#C4D66B"), 88f,
            "فستقي فاتح وحلاوة خفيفة", 1.15f, 1.35f, "#DDB84E", 28),
        Fam("Honey", c("#B97A12"), c("#E8B33C"), 40f,
            "عسل صافي ودفا دهبي", 1.35f, 1.35f, "#EFC04A", 24),
        Fam("Plum", c("#7A2E52"), c("#C05A7E"), 330f,
            "برقوقي غني وليل ناعم", 1.3f, 1.25f, "#E0A458", 26)
    )

    /** Index of the fully custom colour family (unchanged, saved). */
    const val CUSTOM = 12

    /** Stored indices in showcase order (custom sits outside the grid). */
    val displayIndices: List<Int> =
        (0 until CUSTOM).toList() + (CUSTOM + 1..fams.size).toList()

    /** Resolve a stored theme index to its family. */
    fun famAt(idx: Int): Fam = when {
        idx < CUSTOM -> fams[idx.coerceAtLeast(0)]
        idx > CUSTOM -> fams[(idx - 1).coerceIn(0, fams.size - 1)]
        else -> fams[0]
    }

    private fun c(hex: String): Int = Color.parseColor(hex)

    private fun hsv(h: Float, s: Float, v: Float): Int {
        var hh = h % 360f
        if (hh < 0f) hh += 360f
        return Color.HSVToColor(
            floatArrayOf(hh, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
        )
    }

    /** Blend [col] toward [target] by [f] (0 = col, 1 = target). */
    fun mix(col: Int, target: Int, f: Float): Int = Color.rgb(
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

    /** Glass palette over a living scene, tinted by the family so the
     *  scene, cards, icons and text stay one identity. */
    fun livingPal(famIdx: Int): Pal = livingPalFam(famAt(famIdx))

    fun livingPalCustom(accent: Int): Pal = livingPalFam(customFam(accent))

    fun livingPalFam(f: Fam): Pal {
        val accent = mix(f.accent, Color.WHITE, 0.38f)
        val cardBase = hsv(f.tintHue, (0.45f * f.sat).coerceAtMost(0.72f), 0.16f * f.deep)
        val chipBase = hsv(f.tintHue, (0.40f * f.sat).coerceAtMost(0.66f), 0.24f * f.deep)
        return Pal(
            f.name, true,
            hsv(f.tintHue, (0.55f * f.sat).coerceAtMost(0.8f), 0.13f * f.deep),
            Color.argb(172, Color.red(cardBase), Color.green(cardBase),
                Color.blue(cardBase)),
            c("#F8F3E4"),
            hsv(f.tintHue, 0.14f, 0.84f),
            accent,
            mix(f.accent2, Color.WHITE, 0.30f),
            onAccentFor(accent),
            mix(c(f.goldHex), Color.WHITE, 0.12f),
            hsv(f.tintHue, (0.50f * f.sat).coerceAtMost(0.75f), 0.18f * f.deep),
            Color.argb(118, Color.red(chipBase), Color.green(chipBase),
                Color.blue(chipBase)),
            Color.argb(84, 255, 255, 255),
            f.radius, f.tagline
        )
    }

    fun skyPal(famIdx: Int): Pal = livingPal(famIdx)

    /**
     * Build the full token set for one family. Every neutral is the
     * family hue at the family's own saturation/depth steps, so light,
     * dark and black are the same identity at three depths — and
     * Chocolate stays warm brown, Olive stays olive, in all three.
     */
    fun build(famIdx: Int, dark: Boolean, black: Boolean): Pal =
        buildFam(famAt(famIdx), dark, black)

    fun buildFam(f: Fam, dark: Boolean, black: Boolean): Pal {
        val h = f.tintHue
        val s = f.sat
        if (!dark) {
            return Pal(
                f.name, false,
                hsv(h, 0.055f * s, 0.968f),
                mix(Color.WHITE, hsv(h, 0.35f * s, 0.96f), 0.35f),
                hsv(h, 0.32f * s, 0.115f),
                hsv(h, 0.16f * s, 0.40f),
                f.accent,
                f.accent2,
                onAccentFor(f.accent),
                mix(c(f.goldHex), Color.BLACK, 0.18f),
                hsv(h, 0.10f * s, 0.93f),
                hsv(h, 0.085f * s, 0.925f),
                hsv(h, 0.10f * s, 0.875f),
                f.radius, f.tagline
            )
        }
        val accent = mix(f.accent, Color.WHITE, 0.30f)
        val accent2 = mix(f.accent2, Color.WHITE, 0.22f)
        val dp = f.deep
        return Pal(
            f.name, true,
            if (black) Color.BLACK else hsv(h, (0.34f * s).coerceAtMost(0.62f), 0.070f * dp + 0.012f),
            if (black) hsv(h, (0.22f * s).coerceAtMost(0.45f), 0.080f * dp + 0.014f)
            else hsv(h, (0.27f * s).coerceAtMost(0.55f), 0.115f * dp + 0.018f),
            hsv(h, 0.05f * s, 0.96f),
            hsv(h, 0.11f * s, 0.70f),
            accent,
            accent2,
            onAccentFor(accent),
            mix(c(f.goldHex), Color.WHITE, 0.12f),
            if (black) hsv(h, (0.24f * s).coerceAtMost(0.48f), 0.105f * dp + 0.016f)
            else hsv(h, (0.30f * s).coerceAtMost(0.58f), 0.15f * dp + 0.02f),
            if (black) hsv(h, (0.20f * s).coerceAtMost(0.42f), 0.13f * dp + 0.018f)
            else hsv(h, (0.24f * s).coerceAtMost(0.5f), 0.17f * dp + 0.022f),
            if (black) hsv(h, (0.18f * s).coerceAtMost(0.4f), 0.175f * dp + 0.02f)
            else hsv(h, (0.20f * s).coerceAtMost(0.45f), 0.215f * dp + 0.025f),
            f.radius, f.tagline
        )
    }

    /** A family built from any colour the user picks: the partner
     *  colour is a harmonious neighbour, neutrals tint to its hue,
     *  and richer colours get richer surfaces. */
    fun customFam(accent: Int): Fam {
        val hsvArr = FloatArray(3)
        Color.colorToHSV(accent, hsvArr)
        val partner = hsv(hsvArr[0] + 36f, (hsvArr[1] * 0.85f).coerceIn(0.25f, 0.9f),
            (hsvArr[2] * 0.92f).coerceIn(0.35f, 0.95f))
        return Fam(
            "Custom", accent, partner, hsvArr[0], "لونك انت، على ذوقك",
            sat = (0.7f + hsvArr[1] * 0.9f).coerceIn(0.7f, 1.6f),
            deep = 0.95f, goldHex = "#D9A94E", radius = 24
        )
    }

    fun buildCustom(accent: Int, dark: Boolean, black: Boolean): Pal =
        buildFam(customFam(accent), dark, black)
}
