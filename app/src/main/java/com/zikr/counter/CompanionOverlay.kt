package com.zikr.counter

import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

/**
 * Companion layer over the existing app: avatar only (no frame) at the top
 * centre, a small speech bubble under it when it has something to say, and a
 * panel on tap. It never changes the app's layout, cards or themes, and it
 * disappears completely when switched off in Settings / its own panel.
 */
class CompanionOverlay(private val a: MainActivity) {

    val root = FrameLayout(a)
    private val ui get() = a.ui
    private val handler = Handler(Looper.getMainLooper())
    private var avatar: CompanionView? = null
    private var bubble: TextView? = null
    private var panel: LinearLayout? = null
    private var panelOpen = false
    private var lastDecision: CompanionDecision? = null
    private var bubbleShownAt = 0L

    private val hideBubble = Runnable {
        if (!panelOpen) {
            bubble?.animate()?.alpha(0f)?.setDuration(250)?.withEndAction {
                bubble?.visibility = View.GONE
            }?.start()
            // bubble faded without the user acting on it
            if (bubbleShownAt > 0) CompanionMemory.recordResponse(a, false)
            bubbleShownAt = 0L
        }
    }

    init {
        root.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        )
        // let touches pass through everywhere except the companion itself
        root.isClickable = false
        root.isFocusable = false
        build()
    }

    private fun build() {
        root.removeAllViews()
        panelOpen = false
        if (!CompanionPrefs.enabled(a)) {
            root.visibility = View.GONE
            return
        }
        root.visibility = View.VISIBLE
        val elderly = ui.elderly
        val size = ui.dp(if (elderly) 84 else 66)

        val column = LinearLayout(a)
        column.orientation = LinearLayout.VERTICAL
        column.gravity = Gravity.CENTER_HORIZONTAL

        val av = CompanionView(a)
        av.character = CompanionPrefs.character(a)
        av.contentDescription = "رفيق يقين: " + CompanionPrefs.name(a)
        av.setOnClickListener { onAvatarTap() }
        column.addView(av, LinearLayout.LayoutParams(size, size))
        avatar = av

        val bb = TextView(a)
        bb.textSize = if (elderly) 16f else 13.5f
        bb.typeface = ui.bodyFace
        bb.setTextColor(Color.parseColor("#16213A"))
        bb.background = ui.round(Color.WHITE, 16)
        bb.elevation = ui.dp(6).toFloat()
        bb.gravity = Gravity.CENTER
        bb.setPadding(ui.dp(14), ui.dp(9), ui.dp(14), ui.dp(9))
        bb.maxWidth = ui.dp(if (elderly) 320 else 280)
        bb.visibility = View.GONE
        val blp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        blp.topMargin = ui.dp(2)
        column.addView(bb, blp)
        bubble = bb

        val pn = LinearLayout(a)
        pn.orientation = LinearLayout.VERTICAL
        pn.background = ui.round(ui.pal.card, 22)
        pn.elevation = ui.dp(10).toFloat()
        pn.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14))
        pn.visibility = View.GONE
        val plp = LinearLayout.LayoutParams(
            ui.dp(if (elderly) 340 else 308), LinearLayout.LayoutParams.WRAP_CONTENT
        )
        plp.topMargin = ui.dp(6)
        column.addView(pn, plp)
        panel = pn

        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        )
        lp.topMargin = ui.dp(2)
        root.addView(column, lp)
    }

    /** Rebuild after settings/character changes (also the off switch). */
    fun rebuild() {
        handler.removeCallbacks(hideBubble)
        build()
        refresh(userTapped = false)
    }

    private fun gatherInput(userTapped: Boolean): CompanionInput {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val nx = AdhanSchedule.next(a, now)
        val cur = AdhanSchedule.current(a, now)
        val min = maxOf(1, a.prefs.getInt(K2.DAILY_MIN, 33))
        val morning = AdhkarStore.stat(a, 0)
        val evening = AdhkarStore.stat(a, 1)
        val hijri = Hijri.todayParts(a)
        val p = CompanionPrefs.of(a)
        return CompanionInput(
            nowMs = now,
            hour = cal.get(Calendar.HOUR_OF_DAY),
            nextPrayerName = AdhanSchedule.label(a, nx.first, nx.second),
            minsToNext = ((nx.second - now) / 60000L).toInt(),
            elapsedPrayerName = cur?.let { AdhanSchedule.label(a, it.first, it.second) },
            minsSinceElapsed = if (cur != null) ((now - cur.second) / 60000L).toInt() else -1,
            wirdToday = Stats.today(a),
            wirdMin = min,
            streak = Stats.streak(a, min),
            morningDone = morning.first, morningTotal = morning.second,
            eveningDone = evening.first, eveningTotal = evening.second,
            isFriday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY,
            hijriMonth = hijri[1], hijriDay = hijri[2],
            mutedToday = CompanionPrefs.mutedToday(a),
            lastSpokeMs = p.getLong("last_spoke", 0L),
            speaksToday = CompanionMemory.speaksToday(a),
            ignoredStreak = p.getInt("ignored_streak", 0),
            temperament = CompanionPrefs.temperament(a),
            companionName = CompanionPrefs.name(a),
            usualWirdHour = CompanionMemory.usualWirdHour(a),
            userTapped = userTapped
        )
    }

    /** Evaluate the brain and update face / bubble. Safe to call on resume. */
    fun refresh(userTapped: Boolean) {
        if (!CompanionPrefs.enabled(a)) { root.visibility = View.GONE; return }
        root.visibility = View.VISIBLE
        CompanionMemory.recordOpen(a)
        val min = maxOf(1, a.prefs.getInt(K2.DAILY_MIN, 33))
        CompanionMemory.recordWirdProgress(a, Stats.today(a), min)
        val decision = CompanionBrain.decide(gatherInput(userTapped))
        lastDecision = decision
        avatar?.character = CompanionPrefs.character(a)
        avatar?.mood = decision.mood
        if (decision.speak && decision.message.isNotEmpty() && !panelOpen) {
            showBubble(decision, countAsSpoke = !userTapped)
        }
    }

    private fun showBubble(decision: CompanionDecision, countAsSpoke: Boolean) {
        val bb = bubble ?: return
        bb.text = decision.message
        playDecisionSound(decision)
        bb.visibility = View.VISIBLE
        bb.alpha = 0f
        bb.translationY = -ui.dp(6).toFloat()
        bb.animate().alpha(1f).translationY(0f).setDuration(260).start()
        bubbleShownAt = System.currentTimeMillis()
        if (countAsSpoke) CompanionMemory.recordSpoke(a, decision.key)
        handler.removeCallbacks(hideBubble)
        handler.postDelayed(hideBubble, 14_000)
    }

    /**
     * Companion sound for a spoken bubble. Silent when muted today, late at
     * night, or in the first minutes after the adhan; Sfx itself also
     * respects silent/vibrate and never plays over adhan/reminder audio.
     */
    private fun playDecisionSound(decision: CompanionDecision) {
        if (CompanionPrefs.mutedToday(a)) return
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour >= 23 || hour < 4) return
        val cur = AdhanSchedule.current(a, System.currentTimeMillis())
        if (cur != null && (System.currentTimeMillis() - cur.second) / 60000L in 0..9) return
        when (decision.mood) {
            CompanionMood.CELEBRATE -> Sfx.companionCelebrate(a)
            CompanionMood.HAPPY -> Sfx.companionHappy(a)
            CompanionMood.WORRIED -> Sfx.companionPrayerSoon(a)
            CompanionMood.SLEEPY -> Sfx.companionSleep(a)
            else -> Sfx.companionBubble(a)
        }
    }

    private fun onAvatarTap() {
        if (!CompanionPrefs.mutedToday(a)) Sfx.companionTap(a)
        if (panelOpen) {
            closePanel()
            return
        }
        handler.removeCallbacks(hideBubble)
        bubble?.visibility = View.GONE
        bubbleShownAt = 0L
        refresh(userTapped = true)
        openPanel()
    }

    private fun closePanel() {
        panelOpen = false
        panel?.animate()?.alpha(0f)?.setDuration(200)?.withEndAction {
            panel?.visibility = View.GONE
        }?.start()
    }

    private fun openPanel() {
        val pn = panel ?: return
        val decision = lastDecision
        pn.removeAllViews()
        val name = CompanionPrefs.name(a)
        val charLabel = CompanionChars.list[CompanionPrefs.character(a)].label
        val tempLabel = arrayOf("هادي", "مرح", "حازم")[CompanionPrefs.temperament(a)]

        val title = ui.tv(name, 20f, ui.pal.text, true)
        title.gravity = Gravity.CENTER
        pn.addView(title)
        val sub = ui.note(charLabel + " • طبعه " + tempLabel +
            " • معاك من " + CompanionMemory.activeDays(a) + " يوم")
        sub.gravity = Gravity.CENTER
        pn.addView(sub, ui.lp(2))

        val msg = decision?.message?.takeIf { it.isNotEmpty() }
            ?: "أنا هنا معاك، دوس عليّا أي وقت"
        val msgTv = ui.tv(msg, 15.5f, ui.pal.text, false)
        msgTv.gravity = Gravity.CENTER
        pn.addView(msgTv, ui.lp(10))

        if (decision != null && decision.action != CompanionAction.NONE &&
            decision.actionLabel.isNotEmpty()
        ) {
            val act = ui.btn(decision.actionLabel, 0)
            act.setOnClickListener {
                CompanionMemory.recordResponse(a, true)
                closePanel()
                runAction(decision.action)
            }
            pn.addView(act, ui.lp(12))
        }

        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        val gallery = ui.btn("غيّر الرفيق", 1)
        gallery.setOnClickListener {
            closePanel()
            a.openSub(CompanionPage.build(a))
        }
        row.addView(gallery, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val mute = ui.btn("اسكت النهارده", 1)
        mute.setOnClickListener {
            CompanionPrefs.muteToday(a)
            closePanel()
            Toast.makeText(a, name + " هيسكت لآخر النهارده", Toast.LENGTH_SHORT).show()
        }
        val mlp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        mlp.marginStart = ui.dp(8)
        row.addView(mute, mlp)
        pn.addView(row, ui.lp(8))

        val off = ui.btn("إيقاف الرفيق", 2)
        off.setOnClickListener {
            CompanionPrefs.setEnabled(a, false)
            rebuild()
            Toast.makeText(
                a, "الرفيق اتقفل، تقدر ترجعه من الإعدادات",
                Toast.LENGTH_SHORT
            ).show()
        }
        pn.addView(off, ui.lp(8))

        pn.visibility = View.VISIBLE
        pn.alpha = 0f
        pn.translationY = -ui.dp(8).toFloat()
        pn.animate().alpha(1f).translationY(0f).setDuration(240).start()
        panelOpen = true
    }

    private fun runAction(action: CompanionAction) {
        when (action) {
            CompanionAction.WIRD -> a.openTab(1)
            CompanionAction.GOALS -> a.openTab(2)
            CompanionAction.ADHKAR -> a.openSub(AdhkarPage.build(a))
            CompanionAction.PRAYER -> a.openSub(AdhanPage.build(a))
            CompanionAction.GALLERY -> a.openSub(CompanionPage.build(a))
            CompanionAction.NONE -> {}
        }
    }
}
