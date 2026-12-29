package com.zikr.counter

import android.app.AppOpsManager
import android.content.Context
import android.content.SharedPreferences

object Keys {
    const val SIZE = "size"
    const val ALPHA = "alpha"
    const val COLOR = "color"
    const val COUNT = "count"
    const val THEME = "theme"
    const val MODE = "mode"
    const val LIVING = "living_theme"
    const val THEME_CUSTOM = "theme_custom_color"
    const val UI_FONT = "ui_font"
    const val FONT_TRIED = "font_tried"
    const val SHAPE = "shape"
    const val TEXT_SCALE = "text_scale"
    const val FONT = "font"
    const val ARABIC = "arabic"
    const val GRADIENT = "gradient"
    const val BORDER_W = "border_w"
    const val BORDER_C = "border_c"
    const val CUSTOM_COLOR = "custom_color"
    const val CUSTOM_H = "custom_h"
    const val CUSTOM_V = "custom_v"
    const val SHOW_LABEL = "show_label"
    const val LABEL = "label"

    const val SNAP = "snap"
    const val PEEK = "peek"
    const val FADE = "fade"
    const val LOCK = "lock"
    const val REMEMBER = "remember"
    const val UNDO2 = "undo2"
    const val LONG_ACTION = "long_action"
    const val LONG_MS = "long_ms"
    const val POS_X = "pos_x"
    const val POS_Y = "pos_y"
    const val DRAG_DISMISS = "drag_dismiss"
    const val DISMISS_ACT = "dismiss_act"

    const val HIDE_GAMES = "hide_games"
    const val HIDE_FULL = "hide_full"
    const val HIDE_LAND = "hide_land"
    const val HIDE_LOCK = "hide_lock"
    const val HIDE_APPS = "hide_apps"
    const val SHOW_ONLY = "show_only"
    const val SHOW_APPS = "show_apps"
    const val PAUSED = "paused"

    const val R_ON = "r_on"
    const val R_TEXT = "r_text"
    const val R_MIN = "r_min"
    const val R_REPEAT = "r_repeat"
    const val R_GAP = "r_gap"
    const val R_MODE = "r_mode"
    const val R_VOL = "r_vol"
    const val R_RATE = "r_rate"
    const val R_SCREEN = "r_screen"
    const val R_QUIET = "r_quiet"
    const val R_AUTO = "r_auto"
    const val R_WIN = "r_win"
    const val R_FROM = "r_from"
    const val R_TO = "r_to"

    const val SND_NEXT = "snd_next"
    const val SND_SEL = "snd_sel"
    const val SND_ROT = "snd_rot"
}

object Prefs {
    const val FILE = "zikr"

    fun of(c: Context): SharedPreferences =
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun setBool(c: Context, key: String, v: Boolean) {
        of(c).edit().putBoolean(key, v).apply()
    }

    fun setInt(c: Context, key: String, v: Int) {
        of(c).edit().putInt(key, v).apply()
    }

    fun getSet(c: Context, key: String): Set<String> {
        val s = of(c).getStringSet(key, null)
        return if (s == null) emptySet() else HashSet<String>(s)
    }

    fun setSet(c: Context, key: String, v: Set<String>) {
        of(c).edit().putStringSet(key, HashSet<String>(v)).apply()
    }
}

@Suppress("DEPRECATION")
fun hasUsageAccess(c: Context): Boolean {
    val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = ops.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        android.os.Process.myUid(),
        c.packageName
    )
    return mode == AppOpsManager.MODE_ALLOWED
}
