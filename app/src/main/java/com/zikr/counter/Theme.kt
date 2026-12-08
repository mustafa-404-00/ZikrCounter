package com.zikr.counter

import android.graphics.Color

class Pal(
    val name: String,
    val bg: Int,
    val card: Int,
    val text: Int,
    val sub: Int,
    val accent: Int,
    val gold: Int,
    val preview: Int,
    val chip: Int
)

object Themes {
    private fun p(h: String): Int = Color.parseColor(h)

    val all: List<Pal> = listOf(
        Pal("الواحة", p("#F4F1E8"), p("#FFFFFF"), p("#1E2A24"), p("#6B7A71"),
            p("#1B7F5C"), p("#C9A24B"), p("#1F3D33"), p("#E7EEE9")),
        Pal("الليل", p("#0E1916"), p("#17261F"), p("#E8F0EC"), p("#93A79D"),
            p("#2FBF8A"), p("#E0B95A"), p("#0A1210"), p("#223630")),
        Pal("الفيروز", p("#EAF4F4"), p("#FFFFFF"), p("#12302F"), p("#5E7C7B"),
            p("#0F8B8D"), p("#D9A441"), p("#134E4F"), p("#DDECEC")),
        Pal("الرمال", p("#F6EFE4"), p("#FFFDF8"), p("#3B2F20"), p("#8A7A66"),
            p("#A9722F"), p("#C9A24B"), p("#4A3B28"), p("#EFE5D4")),
        Pal("الورد", p("#F9EEF1"), p("#FFFFFF"), p("#3A1F29"), p("#8A6A76"),
            p("#A63A5B"), p("#D4A24C"), p("#4A1F2E"), p("#F3E1E7"))
    )

    fun get(i: Int): Pal = all[i.coerceIn(0, all.size - 1)]
}
