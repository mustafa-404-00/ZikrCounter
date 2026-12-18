package com.zikr.counter

import android.content.Context
import android.content.SharedPreferences
import java.util.Calendar

/**
 * «رفيق يقين» — a fully offline companion brain.
 *
 * All companion data lives in its own SharedPreferences file ("yaqeen_companion"),
 * completely separate from the app's data: turning the companion off or clearing
 * its memory never touches counters, settings, prayer times or adhkar.
 * No network, no new permissions, no tracking.
 */
object CompanionPrefs {
    const val FILE = "yaqeen_companion"
    fun of(c: Context): SharedPreferences = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun enabled(c: Context): Boolean = of(c).getBoolean("on", true)
    fun setEnabled(c: Context, v: Boolean) = of(c).edit().putBoolean("on", v).apply()
    fun character(c: Context): Int = of(c).getInt("char", 0).coerceIn(0, CompanionChars.list.size - 1)
    fun setCharacter(c: Context, i: Int) = of(c).edit().putInt("char", i).apply()
    fun name(c: Context): String = of(c).getString("name", null)?.takeIf { it.isNotBlank() }
        ?: CompanionChars.list[character(c)].defaultName
    fun setName(c: Context, n: String) = of(c).edit().putString("name", n.trim()).apply()
    /** 0 = هادي, 1 = مرح, 2 = حازم */
    fun temperament(c: Context): Int = of(c).getInt("temp", 0).coerceIn(0, 2)
    fun setTemperament(c: Context, i: Int) = of(c).edit().putInt("temp", i).apply()
    /** companion sound effects, on by default at low volume */
    fun soundEnabled(c: Context): Boolean = of(c).getBoolean("snd_on", true)
    fun setSoundEnabled(c: Context, v: Boolean) = of(c).edit().putBoolean("snd_on", v).apply()
    /** roaming around the screen (genie-style), on by default */
    fun roamEnabled(c: Context): Boolean = of(c).getBoolean("roam_on", true)
    fun setRoamEnabled(c: Context, v: Boolean) = of(c).edit().putBoolean("roam_on", v).apply()

    fun mutedToday(c: Context): Boolean =
        of(c).getString("mute_day", "") == dayKey(System.currentTimeMillis())
    fun muteToday(c: Context) =
        of(c).edit().putString("mute_day", dayKey(System.currentTimeMillis())).apply()

    fun clearMemory(c: Context) {
        val p = of(c)
        val keepChar = p.getInt("char", 0)
        val keepName = p.getString("name", null)
        val keepTemp = p.getInt("temp", 0)
        val keepOn = p.getBoolean("on", true)
        val keepSnd = p.getBoolean("snd_on", true)
        val keepRoam = p.getBoolean("roam_on", true)
        val e = p.edit().clear()
        e.putInt("char", keepChar).putInt("temp", keepTemp).putBoolean("on", keepOn)
            .putBoolean("snd_on", keepSnd).putBoolean("roam_on", keepRoam)
        if (keepName != null) e.putString("name", keepName)
        e.apply()
    }

    fun dayKey(ms: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = ms
        return cal.get(Calendar.YEAR).toString() + "-" + (cal.get(Calendar.MONTH) + 1) +
            "-" + cal.get(Calendar.DAY_OF_MONTH)
    }
}

enum class CompanionMood { NORMAL, HAPPY, SLEEPY, WORRIED, CELEBRATE, THINKING }
enum class CompanionAction { NONE, WIRD, ADHKAR, PRAYER, GOALS, GALLERY }

data class CompanionInput(
    val nowMs: Long,
    val hour: Int,
    val nextPrayerName: String,
    val minsToNext: Int,
    val elapsedPrayerName: String?,
    val minsSinceElapsed: Int,
    val wirdToday: Int,
    val wirdMin: Int,
    val streak: Int,
    val morningDone: Int,
    val morningTotal: Int,
    val eveningDone: Int,
    val eveningTotal: Int,
    val isFriday: Boolean,
    val hijriMonth: Int,
    val hijriDay: Int,
    val mutedToday: Boolean,
    val lastSpokeMs: Long,
    val speaksToday: Int,
    val ignoredStreak: Int,
    val temperament: Int,
    val companionName: String,
    val usualWirdHour: Int,
    val userTapped: Boolean
)

data class CompanionDecision(
    val speak: Boolean,
    val mood: CompanionMood,
    val message: String,
    val action: CompanionAction,
    val actionLabel: String,
    val key: String,
    val priority: Int,
    val question: CompanionContent.Question? = null
)

object CompanionBrain {

    const val MAX_SPEAKS_PER_DAY = 16
    const val COOLDOWN_MS = 12L * 60_000L

    private fun tone(temp: Int, calm: String, playful: String, firm: String): String =
        when (temp) { 1 -> playful; 2 -> firm; else -> calm }

    /**
     * Pure decision logic (no Android), so priorities / silence / throttling
     * can be reasoned about and tested in isolation.
     * Priority: prayer soon > streak at risk > wird nearly done > adhkar time > gentle encouragement.
     * Silence: first minutes after the adhan, late night, muted, cooldown, daily cap.
     */
    fun decide(inp: CompanionInput): CompanionDecision {
        fun quiet(mood: CompanionMood, msg: String, key: String) =
            CompanionDecision(false, mood, msg, CompanionAction.NONE, "", key, 0)

        val wirdDone = inp.wirdToday >= inp.wirdMin && inp.wirdMin > 0
        val wirdLeft = maxOf(0, inp.wirdMin - inp.wirdToday)
        val wirdFrac = if (inp.wirdMin > 0) inp.wirdToday.toFloat() / inp.wirdMin else 0f
        val lateNight = inp.hour >= 23 || inp.hour < 4
        val justAfterAdhan = inp.elapsedPrayerName != null && inp.minsSinceElapsed in 0..9
        val prayerSoon = inp.minsToNext in 1..15

        // Ambient mood even when silent (drives the avatar's face).
        val ambient = when {
            justAfterAdhan -> CompanionMood.THINKING
            prayerSoon -> CompanionMood.WORRIED
            wirdDone -> CompanionMood.HAPPY
            lateNight -> CompanionMood.SLEEPY
            else -> CompanionMood.NORMAL
        }

        if (!inp.userTapped) {
            if (inp.mutedToday) return quiet(ambient, "", "muted")
            if (justAfterAdhan) return quiet(ambient, "", "prayer_quiet")
            if (lateNight && !prayerSoon) return quiet(ambient, "", "night_quiet")
            if (inp.speaksToday >= MAX_SPEAKS_PER_DAY) return quiet(ambient, "", "daily_cap")
            val cooldown = COOLDOWN_MS * if (inp.ignoredStreak >= 3) 2 else 1
            if (inp.lastSpokeMs > 0 && inp.nowMs - inp.lastSpokeMs < cooldown && !prayerSoon)
                return quiet(ambient, "", "cooldown")
        }

        val t = inp.temperament

        // 1) Prayer soon — highest priority.
        if (prayerSoon) {
            val msg = tone(t,
                "صلاة " + inp.nextPrayerName + " بعد " + inp.minsToNext + " دقيقة، استعد على مهلك",
                "يلا بينا، " + inp.nextPrayerName + " بعد " + inp.minsToNext + " دقيقة بس",
                inp.nextPrayerName + " بعد " + inp.minsToNext + " دقيقة. سيب اللي في إيدك واستعد")
            return CompanionDecision(true, CompanionMood.WORRIED, msg,
                CompanionAction.PRAYER, "مواقيت الصلاة", "prayer_soon", 100)
        }

        // Just prayed window (after the quiet minutes): gentle post-prayer nudge.
        if (inp.elapsedPrayerName != null && inp.minsSinceElapsed in 10..59) {
            val msg = tone(t,
                "فات على " + inp.elapsedPrayerName + " " + inp.minsSinceElapsed + " دقيقة، تقبل الله",
                "فات على " + inp.elapsedPrayerName + " " + inp.minsSinceElapsed + " دقيقة، أذكار بعد الصلاة؟",
                "فات على " + inp.elapsedPrayerName + " " + inp.minsSinceElapsed + " دقيقة، ما تنساش الأذكار")
            return CompanionDecision(true, CompanionMood.THINKING, msg,
                CompanionAction.ADHKAR, "الأذكار", "post_prayer", 80)
        }

        // 2) Streak at risk: evening, wird not done, streak worth saving.
        if (!wirdDone && inp.streak >= 3 && inp.hour >= 20) {
            val msg = tone(t,
                "سلسلتك " + inp.streak + " أيام، فاضل " + wirdLeft + " عدّة وتحافظ عليها",
                "سلسلة " + inp.streak + " أيام على المحك، " + wirdLeft + " عدّة بس ونكمل",
                "سلسلتك " + inp.streak + " أيام هتتقطع لو ما كملتش " + wirdLeft + " عدّة")
            return CompanionDecision(true, CompanionMood.WORRIED, msg,
                CompanionAction.WIRD, "كمّل الورد", "streak_risk", 90)
        }

        // 3) Wird nearly done / done.
        if (wirdDone) {
            val msg = tone(t,
                "ما شاء الله، كمّلت وردك النهارده",
                "وردك خلص، أنا فخور بيك",
                "وردك كمل. ثبّت على كده بكره كمان")
            return CompanionDecision(true, CompanionMood.CELEBRATE, msg,
                CompanionAction.GOALS, "أهدافك", "wird_done", 60)
        }
        if (wirdFrac >= 0.7f && wirdLeft > 0) {
            val msg = tone(t,
                "قربت تخلص، فاضل " + wirdLeft + " عدّة وتكمل وردك",
                "فاضل " + wirdLeft + " عدّة بس، يلا آخر دفعة",
                "فاضل " + wirdLeft + " عدّة. خلّصهم دلوقتي")
            return CompanionDecision(true, CompanionMood.HAPPY, msg,
                CompanionAction.WIRD, "كمّل الورد", "wird_near", 70)
        }

        // 4) Adhkar in their time.
        val morningTime = inp.hour in 4..10
        val eveningTime = inp.hour in 15..21
        if (morningTime && inp.morningTotal > 0 && inp.morningDone < inp.morningTotal) {
            val msg = tone(t,
                "أذكار الصباح في وقتها، " + inp.morningDone + " من " + inp.morningTotal,
                "صباح الخير، نبدأ بأذكار الصباح؟",
                "أذكار الصباح لسه ما كملتش، ابدأها دلوقتي")
            return CompanionDecision(true, CompanionMood.NORMAL, msg,
                CompanionAction.ADHKAR, "أذكار الصباح", "adhkar_morning", 65)
        }
        if (eveningTime && inp.eveningTotal > 0 && inp.eveningDone < inp.eveningTotal) {
            val msg = tone(t,
                "أذكار المساء في وقتها، " + inp.eveningDone + " من " + inp.eveningTotal,
                "وقت أذكار المساء، نخلصها سوا؟",
                "أذكار المساء لسه ما كملتش، خلّصها قبل ما اليوم يعدي")
            return CompanionDecision(true, CompanionMood.NORMAL, msg,
                CompanionAction.ADHKAR, "أذكار المساء", "adhkar_evening", 65)
        }

        // 5) Special days.
        if (inp.hijriMonth == 9) {
            val msg = tone(t,
                "رمضان كريم، يوم " + inp.hijriDay + " من الشهر الفضيل",
                "رمضان كريم، يوم " + inp.hijriDay + "، الهمة عالية",
                "يوم " + inp.hijriDay + " من رمضان، ما تضيعش اليوم")
            return CompanionDecision(true, CompanionMood.HAPPY, msg,
                CompanionAction.WIRD, "كمّل الورد", "ramadan", 55)
        }
        if (inp.hijriDay in 13..15) {
            val msg = tone(t,
                "النهارده من الأيام البيض، فرصة حلوة للذكر",
                "أيام بيض، القمر منور وإحنا كمان",
                "النهارده من الأيام البيض، اغتنمها")
            return CompanionDecision(true, CompanionMood.HAPPY, msg,
                CompanionAction.WIRD, "كمّل الورد", "white_days", 55)
        }
        if (inp.isFriday) {
            val msg = tone(t,
                "جمعة مباركة، أكتر من الصلاة على النبي ﷺ",
                "جمعة مباركة، يوم الصلاة على النبي ﷺ",
                "الجمعة، ما تنساش الصلاة على النبي ﷺ وسورة الكهف")
            return CompanionDecision(true, CompanionMood.HAPPY, msg,
                CompanionAction.ADHKAR, "الأذكار", "friday", 55)
        }

        // 6) Habit-aware gentle encouragement: only near the user's usual wird hour,
        //    or when tapped. Otherwise stay silent instead of nagging.
        val nearUsual = inp.usualWirdHour >= 0 &&
            kotlin.math.abs(inp.hour - inp.usualWirdHour) <= 1
        if (inp.userTapped && inp.wirdToday > 0 && !wirdDone) {
            val q = CompanionContent.questions[
                ((inp.nowMs / 60000) % CompanionContent.questions.size).toInt()
                    .coerceIn(0, CompanionContent.questions.size - 1)]
            return CompanionDecision(true, CompanionMood.THINKING, q.text,
                CompanionAction.NONE, "", "question", 45, q)
        }
        // Present and cheerful while browsing: once the (short) cooldown has
        // passed, encouragement/greeting is welcome instead of long silence.
        if (true) {
            val msg = when {
                inp.wirdToday == 0 -> tone(t,
                    "أنا " + inp.companionName + "، معاك خطوة بخطوة. نبدأ الورد؟",
                    "أنا " + inp.companionName + "، يلا نبدأ الورد ونكسر الصفر",
                    "أنا " + inp.companionName + ". الورد لسه ما بدأش، ابدأ دلوقتي")
                else -> tone(t,
                    "وردك " + inp.wirdToday + " من " + inp.wirdMin + "، كمّل على مهلك",
                    "عملت " + inp.wirdToday + "، فاضل " + wirdLeft + " ونحتفل",
                    "وردك " + inp.wirdToday + " من " + inp.wirdMin + "، كمّل للآخر")
            }
            return CompanionDecision(true, ambient, msg,
                CompanionAction.WIRD, "كمّل الورد", "encourage", 40)
        }

        return quiet(ambient, "", "idle")
    }
}

/** Local habit learning: when the wird usually gets done, activity, and how
 *  the user responds to the companion. Stored only in companion prefs. */
object CompanionMemory {

    fun recordOpen(c: Context) {
        val p = CompanionPrefs.of(c)
        val today = CompanionPrefs.dayKey(System.currentTimeMillis())
        val e = p.edit()
        if (p.getString("last_open_day", "") != today) {
            e.putString("last_open_day", today)
            e.putInt("active_days", p.getInt("active_days", 0) + 1)
            e.putInt("speaks_today", 0)
            e.putString("speaks_day", today)
        }
        e.apply()
    }

    fun recordWirdProgress(c: Context, todayCount: Int, min: Int) {
        if (min <= 0 || todayCount < min) return
        val p = CompanionPrefs.of(c)
        val today = CompanionPrefs.dayKey(System.currentTimeMillis())
        if (p.getString("wird_done_day", "") == today) return
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val hist = (p.getString("wird_hours", "") ?: "")
            .split(",").mapNotNull { it.toIntOrNull() }.toMutableList()
        hist.add(hour)
        val trimmed = hist.takeLast(30)
        p.edit()
            .putString("wird_done_day", today)
            .putString("wird_hours", trimmed.joinToString(","))
            .apply()
    }

    /** Most common wird-completion hour, or -1 while still learning. */
    fun usualWirdHour(c: Context): Int {
        val hist = (CompanionPrefs.of(c).getString("wird_hours", "") ?: "")
            .split(",").mapNotNull { it.toIntOrNull() }
        if (hist.size < 3) return -1
        return hist.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: -1
    }

    fun activeDays(c: Context): Int = CompanionPrefs.of(c).getInt("active_days", 0)

    fun recordSpoke(c: Context, key: String) {
        val p = CompanionPrefs.of(c)
        val today = CompanionPrefs.dayKey(System.currentTimeMillis())
        val speaks = if (p.getString("speaks_day", "") == today) p.getInt("speaks_today", 0) else 0
        p.edit()
            .putLong("last_spoke", System.currentTimeMillis())
            .putString("last_key", key)
            .putString("speaks_day", today)
            .putInt("speaks_today", speaks + 1)
            .apply()
    }

    fun recordResponse(c: Context, acted: Boolean) {
        val p = CompanionPrefs.of(c)
        if (acted) {
            p.edit().putInt("ignored_streak", 0)
                .putInt("responses", p.getInt("responses", 0) + 1).apply()
        } else {
            p.edit().putInt("ignored_streak", p.getInt("ignored_streak", 0) + 1).apply()
        }
    }

    fun speaksToday(c: Context): Int {
        val p = CompanionPrefs.of(c)
        return if (p.getString("speaks_day", "") ==
            CompanionPrefs.dayKey(System.currentTimeMillis())
        ) p.getInt("speaks_today", 0) else 0
    }
}
