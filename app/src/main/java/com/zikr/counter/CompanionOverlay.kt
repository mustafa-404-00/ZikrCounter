package com.zikr.counter

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar
import kotlin.math.abs

/**
 * Companion layer over the existing app. The companion (exact approved 3D
 * artwork, no frame) roams gently around the screen like a genie while the
 * user browses — moving between safe spots that never cover content for
 * long, peeking from edges, returning to top-centre when idle or on long
 * press. It can be dragged anywhere and pinned, or told to roam / stay put.
 * Speech bubble and panel pop in/out with a soft spring from the avatar.
 * Dialogue comes from the large local CompanionContent library with
 * anti-repeat memory and interactive quick replies. Switching it off
 * removes the layer completely; the app layout underneath is untouched.
 */
class CompanionOverlay(private val a: MainActivity) {

    val root = FrameLayout(a)
    private val ui get() = a.ui
    private val handler = Handler(Looper.getMainLooper())
    private var column: LinearLayout? = null
    private var avatar: CompanionView? = null
    private var bubbleBox: LinearLayout? = null
    private var bubbleText: TextView? = null
    private var replyRow: LinearLayout? = null
    private var panel: LinearLayout? = null
    private var panelOpen = false
    private var lastDecision: CompanionDecision? = null
    private var lastInput: CompanionInput? = null
    private var bubbleShownAt = 0L
    private var wanderCount = 0
    private var tapStreak = 0
    private var lastTapMs = 0L

    private val reduceMotion: Boolean = try {
        Settings.Global.getFloat(
            a.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    } catch (e: Exception) { false }

    private val hideBubble = Runnable {
        if (!panelOpen) {
            popOut(bubbleBox)
            if (bubbleShownAt > 0) CompanionMemory.recordResponse(a, false)
            bubbleShownAt = 0L
        }
    }

    private val wanderTick = object : Runnable {
        override fun run() {
            maybeWander()
            handler.postDelayed(this, 26_000)
        }
    }

    init {
        root.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        )
        root.isClickable = false
        root.isFocusable = false
        build()
        handler.postDelayed(wanderTick, 18_000)
    }

    private fun colWidth() = ui.dp(if (ui.elderly) 352 else 320)

    private fun build() {
        root.removeAllViews()
        panelOpen = false
        if (!CompanionPrefs.enabled(a)) {
            root.visibility = View.GONE
            return
        }
        root.visibility = View.VISIBLE
        val elderly = ui.elderly
        val size = ui.dp(if (elderly) 88 else 70)

        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.isClickable = false

        val av = CompanionView(a)
        av.character = CompanionPrefs.character(a)
        av.contentDescription = "رفيق يقين: " + CompanionPrefs.name(a)
        attachAvatarTouch(av)
        col.addView(av, LinearLayout.LayoutParams(size, size))
        avatar = av

        val bb = LinearLayout(a)
        bb.orientation = LinearLayout.VERTICAL
        bb.gravity = Gravity.CENTER_HORIZONTAL
        bb.background = ui.round(Color.WHITE, 18)
        bb.elevation = ui.dp(6).toFloat()
        bb.setPadding(ui.dp(14), ui.dp(9), ui.dp(14), ui.dp(9))
        bb.visibility = View.GONE
        val bt = TextView(a)
        bt.textSize = if (elderly) 16f else 13.5f
        bt.typeface = ui.bodyFace
        bt.setTextColor(Color.parseColor("#16213A"))
        bt.gravity = Gravity.CENTER
        bb.addView(bt)
        val rr = LinearLayout(a)
        rr.orientation = LinearLayout.HORIZONTAL
        rr.gravity = Gravity.CENTER
        rr.visibility = View.GONE
        bb.addView(rr, ui.lp(8))
        val blp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        blp.topMargin = ui.dp(2)
        col.addView(bb, blp)
        bubbleBox = bb; bubbleText = bt; replyRow = rr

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
        col.addView(pn, plp)
        panel = pn

        val lp = FrameLayout.LayoutParams(colWidth(), FrameLayout.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.TOP or Gravity.START
        lp.topMargin = ui.dp(2)
        root.addView(col, lp)
        column = col
        root.post { placeHome(instant = true) }
    }

    fun rebuild() {
        handler.removeCallbacks(hideBubble)
        build()
        refresh(userTapped = false)
    }

    // ---------- positioning / roaming ----------

    private fun maxX(): Float = maxOf(0f, (root.width - colWidth()).toFloat())
    private fun maxY(): Float = maxOf(0f, (root.height - ui.dp(190)).toFloat())

    private fun placeHome(instant: Boolean) {
        val col = column ?: return
        if (root.width == 0) return
        moveTo(maxX() / 2f, 0f, instant)
    }

    private fun moveTo(x: Float, y: Float, instant: Boolean) {
        val col = column ?: return
        val tx = x.coerceIn(-colWidth() * 0.35f, maxX() + colWidth() * 0.35f)
        val ty = y.coerceIn(0f, maxY())
        if (instant || reduceMotion) {
            col.translationX = tx; col.translationY = ty
        } else {
            col.animate().translationX(tx).translationY(ty)
                .setDuration(1500).setInterpolator(DecelerateInterpolator()).start()
            avatar?.animate()?.rotation(if (tx > col.translationX) 7f else -7f)
                ?.setDuration(700)?.withEndAction {
                    avatar?.animate()?.rotation(0f)?.setDuration(600)?.start()
                }?.start()
        }
    }

    private fun maybeWander() {
        if (!CompanionPrefs.enabled(a) || !CompanionPrefs.roamEnabled(a)) return
        if (panelOpen || bubbleBox?.visibility == View.VISIBLE) return
        if (root.width == 0 || !root.isAttachedToWindow) return
        wanderCount++
        if (wanderCount >= 4) { // drift back home after a few stops
            wanderCount = 0
            placeHome(instant = false)
            return
        }
        val spots = listOf(
            0.04f to 0.06f, 0.92f to 0.06f, 0.02f to 0.34f,
            0.94f to 0.34f, 0.08f to 0.66f, 0.86f to 0.66f, 0.5f to 0f
        )
        val spot = spots[(System.currentTimeMillis() / 26000 % spots.size).toInt()]
        // occasional peek from the edge, then settle back in
        if (wanderCount == 2 && spot.first < 0.1f) {
            moveTo(-colWidth() * 0.30f, maxY() * spot.second, instant = false)
            handler.postDelayed({
                if (!panelOpen) moveTo(maxX() * spot.first, maxY() * spot.second, false)
            }, 2600)
        } else {
            moveTo(maxX() * spot.first, maxY() * spot.second, instant = false)
        }
    }

    /** Called when the user switches tabs: drift to a new spot, maybe comment. */
    fun onTab(i: Int) {
        if (!CompanionPrefs.enabled(a)) return
        if (CompanionPrefs.roamEnabled(a) && !panelOpen) {
            val spots = listOf(0.9f to 0.1f, 0.05f to 0.3f, 0.88f to 0.55f, 0.5f to 0f, 0.06f to 0.62f)
            val spot = spots[i.coerceIn(0, spots.size - 1)]
            root.post { moveTo(maxX() * spot.first, maxY() * spot.second, false) }
        }
        // tab-aware line, heavily throttled so it never nags
        val p = CompanionPrefs.of(a)
        val now = System.currentTimeMillis()
        if (CompanionPrefs.mutedToday(a) || panelOpen) return
        if (now - p.getLong("last_tab_speak", 0L) < 10 * 60_000L) return
        if (CompanionMemory.speaksToday(a) >= CompanionBrain.MAX_SPEAKS_PER_DAY) return
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour >= 23 || hour < 4) return
        val keys = listOf("tab_home", "tab_circle", "tab_goals", "tab_dhikr", "tab_settings")
        p.edit().putLong("last_tab_speak", now).apply()
        val msg = CompanionContent.pick(a, keys[i.coerceIn(0, 4)],
            CompanionPrefs.temperament(a), vars())
        showRawBubble(msg, CompanionMood.NORMAL, null)
        CompanionMemory.recordSpoke(a, keys[i.coerceIn(0, 4)])
    }

    private fun attachAvatarTouch(av: CompanionView) {
        var downX = 0f; var downY = 0f; var startTx = 0f; var startTy = 0f
        var dragging = false; var downAt = 0L
        av.setOnTouchListener { _, ev ->
            val col = column ?: return@setOnTouchListener false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY
                    startTx = col.translationX; startTy = col.translationY
                    dragging = false; downAt = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX; val dy = ev.rawY - downY
                    if (abs(dx) + abs(dy) > ui.dp(14)) dragging = true
                    if (dragging) {
                        col.animate().cancel()
                        col.translationX = (startTx + dx).coerceIn(0f, maxX())
                        col.translationY = (startTy + dy).coerceIn(0f, maxY())
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val held = System.currentTimeMillis() - downAt
                    when {
                        dragging -> {
                            // dropped: stay here, roaming pauses until re-enabled
                            CompanionPrefs.setRoamEnabled(a, false)
                            Toast.makeText(a, "ثبّتّ الرفيق هنا، شغّل التجول من لوحته لو عاوزه يتحرك",
                                Toast.LENGTH_SHORT).show()
                        }
                        held > 550 -> { // long press: back home
                            placeHome(instant = false)
                            Toast.makeText(a, "الرفيق رجع فوق في النص", Toast.LENGTH_SHORT).show()
                        }
                        else -> onAvatarTap()
                    }
                    true
                }
                else -> false
            }
        }
    }

    // ---------- brain / dialogue ----------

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

    private fun vars(): Map<String, String> {
        val inp = lastInput ?: gatherInput(false).also { lastInput = it }
        return mapOf(
            "name" to CompanionPrefs.name(a),
            "prayer" to (inp.elapsedPrayerName ?: inp.nextPrayerName),
            "mins" to (if (inp.elapsedPrayerName != null) inp.minsSinceElapsed else inp.minsToNext).toString(),
            "today" to inp.wirdToday.toString(),
            "min" to inp.wirdMin.toString(),
            "left" to maxOf(0, inp.wirdMin - inp.wirdToday).toString(),
            "streak" to inp.streak.toString(),
            "hday" to inp.hijriDay.toString()
        )
    }

    /** Map a brain decision to a rich content category. */
    private fun contentKey(d: CompanionDecision): String = when (d.key) {
        "post_prayer" -> "after_prayer"
        "encourage" -> {
            val inp = lastInput
            when {
                inp == null || inp.wirdToday == 0 -> "wird_zero"
                else -> "wird_progress"
            }
        }
        else -> d.key
    }

    fun refresh(userTapped: Boolean) {
        if (!CompanionPrefs.enabled(a)) { root.visibility = View.GONE; return }
        root.visibility = View.VISIBLE
        CompanionMemory.recordOpen(a)
        val min = maxOf(1, a.prefs.getInt(K2.DAILY_MIN, 33))
        CompanionMemory.recordWirdProgress(a, Stats.today(a), min)
        val input = gatherInput(userTapped)
        lastInput = input
        val decision = CompanionBrain.decide(input)
        lastDecision = decision
        avatar?.character = CompanionPrefs.character(a)
        avatar?.mood = decision.mood
        if (decision.speak && decision.message.isNotEmpty() && !panelOpen) {
            val msg = if (decision.question != null) decision.message
            else CompanionContent.pick(a, contentKey(decision),
                CompanionPrefs.temperament(a), vars())
            showRawBubble(msg, decision.mood, decision.question)
            if (!userTapped) CompanionMemory.recordSpoke(a, decision.key)
            playDecisionSound(decision)
        }
    }

    private fun showRawBubble(
        msg: String, mood: CompanionMood, question: CompanionContent.Question?
    ) {
        val bb = bubbleBox ?: return
        bubbleText?.text = msg
        avatar?.mood = mood
        val rr = replyRow
        rr?.removeAllViews()
        if (question != null && rr != null) {
            rr.visibility = View.VISIBLE
            for ((label, replyKey, action) in question.options) {
                val chip = ui.btn(label, 1)
                chip.textSize = 13f
                chip.minimumHeight = ui.dp(40)
                chip.setOnClickListener {
                    CompanionMemory.recordResponse(a, true)
                    showRawBubble(CompanionContent.reply(replyKey),
                        CompanionMood.HAPPY, null)
                    if (action != CompanionAction.NONE) {
                        handler.postDelayed({ runAction(action) }, 900)
                    }
                }
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                lp.marginStart = ui.dp(4); lp.marginEnd = ui.dp(4)
                rr.addView(chip, lp)
            }
        } else {
            rr?.visibility = View.GONE
        }
        popIn(bb)
        bubbleShownAt = System.currentTimeMillis()
        handler.removeCallbacks(hideBubble)
        handler.postDelayed(hideBubble, if (question != null) 25_000 else 14_000)
    }

    // ---------- pop animations ----------

    private fun popIn(v: View?) {
        v ?: return
        v.visibility = View.VISIBLE
        if (reduceMotion) { v.alpha = 1f; v.scaleX = 1f; v.scaleY = 1f; return }
        v.pivotX = v.width / 2f; v.pivotY = 0f
        v.alpha = 0f; v.scaleX = 0.55f; v.scaleY = 0.55f
        v.translationY = -ui.dp(10).toFloat()
        v.post {
            v.pivotX = v.width / 2f; v.pivotY = 0f
            v.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(340).setInterpolator(OvershootInterpolator(1.6f)).start()
        }
    }

    private fun popOut(v: View?) {
        v ?: return
        if (v.visibility != View.VISIBLE) return
        if (reduceMotion) { v.visibility = View.GONE; return }
        v.pivotX = v.width / 2f; v.pivotY = 0f
        v.animate().alpha(0f).scaleX(0.7f).scaleY(0.7f)
            .translationY(-ui.dp(8).toFloat()).setDuration(210)
            .setInterpolator(DecelerateInterpolator())
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    v.visibility = View.GONE
                    v.alpha = 1f; v.scaleX = 1f; v.scaleY = 1f; v.translationY = 0f
                    v.animate().setListener(null)
                }
            }).start()
    }

    // ---------- sound ----------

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

    // ---------- tap / panel ----------

    private fun onAvatarTap() {
        if (!CompanionPrefs.mutedToday(a)) Sfx.companionTap(a)
        val now = System.currentTimeMillis()
        tapStreak = if (now - lastTapMs < 4000) tapStreak + 1 else 1
        lastTapMs = now
        if (panelOpen) { closePanel(); return }
        handler.removeCallbacks(hideBubble)
        bubbleBox?.visibility = View.GONE
        bubbleShownAt = 0L
        refresh(userTapped = true)
        // playful teasing on repeated taps, instead of the panel every time
        if (tapStreak >= 3) {
            tapStreak = 0
            showRawBubble(
                CompanionContent.pick(a, "tap_tease", CompanionPrefs.temperament(a), vars()),
                CompanionMood.HAPPY, null
            )
            return
        }
        openPanel()
    }

    private fun closePanel() {
        panelOpen = false
        popOut(panel)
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
            ?: CompanionContent.pick(a, "encourage", CompanionPrefs.temperament(a), vars())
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

        val row2 = LinearLayout(a)
        row2.orientation = LinearLayout.HORIZONTAL
        val roam = ui.btn(
            if (CompanionPrefs.roamEnabled(a)) "ثبّته فوق" else "خلّيه يتجول", 1
        )
        roam.setOnClickListener {
            val nowRoam = !CompanionPrefs.roamEnabled(a)
            CompanionPrefs.setRoamEnabled(a, nowRoam)
            if (!nowRoam) placeHome(instant = false)
            Toast.makeText(a,
                if (nowRoam) "الرفيق هيتجول حواليك" else "الرفيق ثابت فوق في النص",
                Toast.LENGTH_SHORT).show()
            closePanel()
        }
        row2.addView(roam, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val off = ui.btn("إيقاف الرفيق", 2)
        off.setOnClickListener {
            CompanionPrefs.setEnabled(a, false)
            rebuild()
            Toast.makeText(a, "الرفيق اتقفل، تقدر ترجعه من الإعدادات",
                Toast.LENGTH_SHORT).show()
        }
        val olp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        olp.marginStart = ui.dp(8)
        row2.addView(off, olp)
        pn.addView(row2, ui.lp(8))

        popIn(pn)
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
