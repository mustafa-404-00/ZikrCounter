package com.zikr.counter

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar
import kotlin.math.abs
import kotlin.random.Random

/**
 * Companion layer over the existing app — the app's signature feature.
 *
 * The companion (exact approved 3D artwork, no frame) has a CALM,
 * organised presence (rebuilt 2026-12-29 after the user reported shaking,
 * covering the speech text and hiding behind cards):
 *  - at rest it stands still (CompanionView breathing is a few px, slow);
 *  - it moves only on a slow schedule, along a shallow calculated path to
 *    a safe edge spot, fully on screen, never peeking half-out;
 *  - dance/somersault are rare scheduled moments, not an ambient loop;
 *  - while speaking it is frozen at a safe speaking stage beside the
 *    cloud, and the cloud geometry guarantees zero overlap with the
 *    character, so the text is always fully visible;
 *  - the whole layer sits above the app content; the cloud sits above
 *    the character, so words can never be covered.
 * It can be dragged anywhere and pinned there.
 *
 * Tapping it NEVER opens a panel: a tap is a playful reaction plus speech
 * in a cartoon thought bubble — small dots growing out of the companion
 * into the main bubble, following it wherever it roams, with small elegant
 * quick-reply chips inside the bubble when it asks a question. All
 * companion settings live in Settings ← رفيق يقين only.
 *
 * Dialogue comes from the large local CompanionContent library with
 * anti-repeat memory; the brain decides timing (quiet after adhan, at
 * night, when muted, daily cap). Switching the companion off removes the
 * layer completely; the app layout underneath is untouched and companion
 * data stays in its own preferences file.
 */

/**
 * Cartoon thought-cloud speech bubble: big round puffs all the way
 * around the perimeter (classic cartoon cloud silhouette, unmistakable
 * even at small size), soft outline and shadow. Drawn as a union of
 * large circles over a core: an outline-colour pass grown by a few px,
 * then the fill pass on top, so the outline is clean with no internal
 * arcs. Square bounds (the thought dots) draw as plain circles.
 */
class CloudDrawable(private val fill: Int = Color.WHITE) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C7D3E8")
    }

    /**
     * Puffs in normalised bounds coordinates, traced from the user's
     * reference thought cloud: one big central lobe, large irregular
     * round lobes all around the perimeter, no straight edge anywhere.
     * (centreX, centreY, radius) as fractions of width/height.
     */
    private val puffs = listOf(
        Triple(0.50f, 0.46f, 0.34f),  // big central body
        Triple(0.30f, 0.30f, 0.24f),  // top-left crown
        Triple(0.55f, 0.22f, 0.26f),  // top crown (tallest)
        Triple(0.76f, 0.34f, 0.22f),  // top-right lobe
        Triple(0.88f, 0.55f, 0.19f),  // right lobe
        Triple(0.74f, 0.74f, 0.23f),  // bottom-right lobe
        Triple(0.48f, 0.80f, 0.25f),  // bottom lobe
        Triple(0.24f, 0.72f, 0.22f),  // bottom-left lobe
        Triple(0.12f, 0.52f, 0.20f)   // left lobe
    )

    private fun drawUnion(canvas: Canvas, b: Rect, grow: Float, p: Paint) {
        val w = b.width().toFloat(); val h = b.height().toFloat()
        val cx = b.exactCenterX(); val cy = b.exactCenterY()
        if (w < 72f && h < 72f) { // thought dot only: plain round circle
            canvas.drawCircle(cx, cy, minOf(w, h) / 2f - 2f + grow, p)
            return
        }
        // puff scale follows the width so a taller question bubble
        // keeps the same cloud silhouette instead of ballooning
        val puffScale = minOf(h, w / 1.45f)
        // core ellipse so no gap can open between lobes
        canvas.drawOval(
            RectF(b.left + w * 0.16f - grow, b.top + h * 0.20f - grow,
                b.left + w * 0.84f + grow, b.top + h * 0.82f + grow), p
        )
        for ((fx, fy, fr) in puffs) {
            canvas.drawCircle(
                b.left + fx * w, b.top + fy * h,
                fr * puffScale + grow, p
            )
        }
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return
        drawUnion(canvas, b, 3f, outlinePaint)
        drawUnion(canvas, b, 0f, paint)
    }

    override fun getOutline(outline: Outline) {
        val b = bounds
        val insetX = (b.width() * 0.16f).toInt()
        val insetY = (b.height() * 0.20f).toInt()
        outline.setRoundRect(b.left + insetX, b.top + insetY,
            b.right - insetX, b.bottom - insetY, b.height() * 0.4f)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha; outlinePaint.alpha = alpha
    }
    override fun setColorFilter(cf: ColorFilter?) {
        paint.colorFilter = cf; outlinePaint.colorFilter = cf
    }
    @Deprecated("deprecated") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}


/** 42 distinct companion animations, chosen by situation/dialogue. */
enum class CompanionAnim {
    FLOAT, BREATHE, BLINK, TILT_RIGHT, TILT_LEFT, SPIN, SPIN_REVERSE,
    HOP_SMALL, HOP_CELEBRATE, LAND_SQUASH, BOUNCE_BACK, WORRY_SHAKE,
    SLEEPY_SINK, YAWN, THINK_TILT, TALK_PULSE, LAUGH, HEARTS_JOY,
    STARS_CELEBRATE, ROAM_LAUNCH, ROAM_ARRIVE, PEEK_RIGHT, PEEK_LEFT,
    HIDE_PEEK, DRAG_TILT, DROP_SETTLE, TAP_BOUNCE, TAP_RAPID, GREET_BOW,
    FAREWELL_DRIFT, RETURN_JOY, PRAYER_ATTENTION, COUNT_CHEER, QUESTION_BOB,
    DANCE, DANCE_TWIST, SOMERSAULT, SOMERSAULT_REVERSE, DIVE_DOWN, RISE_UP,
    SIDE_SHUFFLE, BOUNCE_DANCE
}

class CompanionOverlay(private val a: MainActivity) {

    val root = FrameLayout(a)
    private val ui get() = a.ui
    private val handler = Handler(Looper.getMainLooper())
    private var avatar: CompanionView? = null
    private var bubbleWrap: FrameLayout? = null
    private var bubbleBox: LinearLayout? = null
    private var bubbleText: TextView? = null
    private var bubbleHearts: TextView? = null
    private var replyRow: LinearLayout? = null
    private var dot0: View? = null
    private var dot1: View? = null
    private var dot2: View? = null
    private var cheerView: TextView? = null
    private var lastCheerMs = 0L
    private var tapTotal = 0
    private var bubbleColorIdx = 0

    /** Full very-light pastel palette for the thought cloud: every
     *  colour is pale enough that the dark text stays perfectly
     *  readable. Rotates by mood so the bubble changes colour from
     *  time to time; thought dots always match the cloud. */
    private fun pastelFor(mood: CompanionMood): Int {
        val palette = when (mood) {
            CompanionMood.HAPPY -> listOf(
                "#FFF0F5", "#FFF1E6", "#FFEDEA", "#FFF9DB", "#FFEAF3")
            CompanionMood.CELEBRATE -> listOf(
                "#FFF6D8", "#FFF9DB", "#E9FAF1", "#FFF0F5", "#FFF3D6")
            CompanionMood.THINKING -> listOf(
                "#EAF6FF", "#EEF7FF", "#F2EEFF", "#E8FBFF")
            CompanionMood.SLEEPY -> listOf(
                "#F3EFFF", "#F5EFFF", "#EEF2FF", "#F7EEFF")
            CompanionMood.WORRIED -> listOf(
                "#EDFAF3", "#EAF6FF", "#FFFFFF", "#EFFAF0")
            CompanionMood.NORMAL -> listOf(
                "#FFFFFF", "#FFF0F5", "#FFF6D8", "#EAF6FF", "#F3EFFF",
                "#E9FAF1", "#FFF1E6", "#F2EEFF", "#FFF9DB", "#EEF7FF",
                "#FFEDEA", "#EFFAF0")
        }
        bubbleColorIdx++
        return Color.parseColor(palette[bubbleColorIdx % palette.size])
    }
    private var lastDecision: CompanionDecision? = null
    private var lastInput: CompanionInput? = null
    private var bubbleShownAt = 0L
    private var bubbleAbove = false
    private var bubbleOnRight = true
    private var speechRelocating = false
    private var pinned = false          // user dragged it to a spot
    private var speechReturnHome = false // roam off: return after speaking
    private var animBaseX = 0f
    private var animBaseY = 0f
    @Volatile private var foreground = false
    private var welcomedOnce = false
    private var wanderCount = 0
    private var tapStreak = 0
    private var lastTapMs = 0L
    private var moveAnim: ValueAnimator? = null
    private var currentTab = 0
    /** Option-dense page (settings / any sub-page): the companion
     *  shrinks, docks in the bottom corner above the navigation, stops
     *  roaming and unsolicited speech, and steps aside entirely while
     *  the user touches the page — it must never cover an option, a
     *  button or a word there (the «تلقائي» screenshot bug). */
    private var densePage = false
    private var speechFromTap = false
    private var curAvatarPx = 0
    private val rnd = Random(System.nanoTime())

    private val reduceMotion: Boolean = try {
        Settings.Global.getFloat(
            a.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    } catch (e: Exception) { false }

    private val hideBubble = Runnable {
        hideThought()
        if (bubbleShownAt > 0) CompanionMemory.recordResponse(a, false)
        bubbleShownAt = 0L
    }

    /** While browsing, check in regularly so speech/encouragement is
     *  actually seen (brain throttles to a cheerful, non-nagging rhythm). */
    private val speakTick = object : Runnable {
        override fun run() {
            if (foreground && !densePage && CompanionPrefs.enabled(a) &&
                root.isAttachedToWindow &&
                bubbleWrap?.visibility != View.VISIBLE
            ) refresh(userTapped = false)
            handler.postDelayed(this, 3 * 60_000L + rnd.nextLong(2 * 60_000L))
        }
    }

    private var lastSeenCount = -1
    private var countAtLastCheer = -1
    private var lastLiveCheerMs = 0L

    /** Watches the wird count live while browsing and cheers during the
     *  counting itself (not only after), throttled so it never nags. */
    private val countTick = object : Runnable {
        override fun run() {
            if (foreground && !densePage && CompanionPrefs.enabled(a) && root.isAttachedToWindow) {
                val today = Stats.today(a)
                if (lastSeenCount < 0) {
                    lastSeenCount = today; countAtLastCheer = today
                } else if (today > lastSeenCount) {
                    val gained = today - countAtLastCheer
                    val now = System.currentTimeMillis()
                    val crossed33 = today / 33 > countAtLastCheer / 33
                    if ((gained >= 10 || crossed33) &&
                        bubbleWrap?.visibility != View.VISIBLE &&
                        !CompanionPrefs.mutedToday(a) && !quietHours() &&
                        now - lastLiveCheerMs > 100_000L &&
                        CompanionMemory.speaksToday(a) < CompanionBrain.MAX_SPEAKS_PER_DAY
                    ) {
                        lastLiveCheerMs = now; countAtLastCheer = today
                        lastInput = gatherInput(false)
                        val key = if (crossed33) "small_win" else "live_count"
                        showThought(
                            CompanionContent.pick(a, key,
                                CompanionPrefs.temperament(a), vars()),
                            CompanionMood.HAPPY, null
                        )
                        CompanionMemory.recordSpoke(a, key)
                        // stands still while speaking; no hop into the cloud
                        if (!quietHours()) Sfx.companionHappy(a)
                    }
                    lastSeenCount = today
                } else {
                    lastSeenCount = today
                    if (today < countAtLastCheer) countAtLastCheer = today
                }
            }
            handler.postDelayed(this, 6_000)
        }
    }

    /** Ambient life, calm edition: one gentle, silent gesture every
     *  ~15 seconds (breathing, a small tilt, a blink) — never while the
     *  speech cloud is showing, never a dance/flip, never a sound. The
     *  old every-3-seconds cycle through all 42 animations (dance,
     *  somersault, dive…) is what read as constant shaking. */
    private val GENTLE_ANIMS = listOf(
        CompanionAnim.BREATHE, CompanionAnim.TILT_RIGHT, CompanionAnim.BLINK,
        CompanionAnim.TILT_LEFT, CompanionAnim.THINK_TILT, CompanionAnim.BREATHE,
        CompanionAnim.GREET_BOW, CompanionAnim.TILT_LEFT, CompanionAnim.BLINK
    )
    private var gentleIdx = 0
    private val ambientTick = object : Runnable {
        override fun run() {
            if (foreground && CompanionPrefs.enabled(a) &&
                root.isAttachedToWindow &&
                !quietHours() && !reduceMotion &&
                bubbleWrap?.visibility != View.VISIBLE &&
                moveAnim?.isRunning != true && !animRunning
            ) {
                playAnim(GENTLE_ANIMS[gentleIdx % GENTLE_ANIMS.size], sound = false)
                gentleIdx++
            }
            handler.postDelayed(this, 13_000 + rnd.nextLong(6_000))
        }
    }

    /** Lively moments are rare and calculated: one dance or somersault
     *  roughly every two minutes, only when not speaking/quiet/muted,
     *  with its two-word cheer beside it. */
    private val LIVELY_CYCLE = listOf(
        CompanionAnim.DANCE, CompanionAnim.SOMERSAULT,
        CompanionAnim.DANCE_TWIST, CompanionAnim.BOUNCE_DANCE,
        CompanionAnim.SOMERSAULT_REVERSE, CompanionAnim.HOP_CELEBRATE
    )
    private var livelyIdx = 0
    private val livelyTick = object : Runnable {
        override fun run() {
            if (foreground && !densePage && CompanionPrefs.enabled(a) &&
                root.isAttachedToWindow &&
                !quietHours() && !reduceMotion &&
                !CompanionPrefs.mutedToday(a) &&
                bubbleWrap?.visibility != View.VISIBLE &&
                moveAnim?.isRunning != true && !animRunning
            ) {
                playAnim(LIVELY_CYCLE[livelyIdx % LIVELY_CYCLE.size])
                livelyIdx++
                showCheerWord()
            }
            handler.postDelayed(this, 95_000 + rnd.nextLong(45_000))
        }
    }

    private val wanderTick = object : Runnable {
        override fun run() {
            maybeWander()
            handler.postDelayed(this, 38_000 + rnd.nextLong(18_000))
        }
    }

    init {
        root.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        )
        root.isClickable = false
        root.isFocusable = false
        build()
        // Ticks start only in onForeground(): outside the app the
        // companion is completely silent and still.
    }

    /** App came to the foreground: companion wakes up. */
    fun onForeground() {
        foreground = true
        Sfx.setForeground(true)
        handler.removeCallbacksAndMessages(null)
        root.bringToFront()
        handler.postDelayed(wanderTick, 30_000)
        handler.postDelayed(countTick, 6_000)
        handler.postDelayed(ambientTick, 9_000)
        handler.postDelayed(livelyTick, 55_000)
        scheduleShowcase()
        handler.postDelayed(speakTick, 45_000)
        if (!welcomedOnce) {
            welcomedOnce = true
            handler.postDelayed({ if (foreground) welcomeIfNeeded() }, 1650)
        }
    }


    private var lastShowcaseMs = 0L

    /** First presence, calm edition: after settling in, ONE dance with
     *  its cheer, then ONE library message — no barrage of flips/dives.
     *  Respects mute and quiet hours; at most once per 25 minutes. */
    private fun scheduleShowcase() {
        if (densePage) return
        val now = System.currentTimeMillis()
        if (now - lastShowcaseMs < 25 * 60_000L) return
        if (CompanionPrefs.mutedToday(a) || quietHours()) return
        lastShowcaseMs = now
        handler.postDelayed({
            if (foreground && CompanionPrefs.enabled(a) &&
                !quietHours() && !CompanionPrefs.mutedToday(a) &&
                bubbleWrap?.visibility != View.VISIBLE &&
                moveAnim?.isRunning != true && !animRunning
            ) { playAnim(CompanionAnim.DANCE); showCheerWord() }
        }, 20_000)
        handler.postDelayed({
            if (foreground && CompanionPrefs.enabled(a) &&
                !quietHours() && !CompanionPrefs.mutedToday(a) &&
                bubbleWrap?.visibility != View.VISIBLE
            ) {
                lastInput = gatherInput(false)
                val keys = listOf("encourage", "joy_general", "dua_user",
                    "wird_progress", "celebrate")
                val key = keys[rnd.nextInt(keys.size)]
                showThought(
                    CompanionContent.pick(a, key,
                        CompanionPrefs.temperament(a), vars()),
                    CompanionMood.HAPPY, null)
                CompanionMemory.recordSpoke(a, key)
            }
        }, 45_000)
    }

    /** App left the foreground: stop ALL companion sound, animation,
     *  roaming and periodic checks immediately. Adhan/reminder are
     *  separate services and keep working as intended. */
    fun onBackground() {
        foreground = false
        Sfx.setForeground(false) // stops + releases every AudioTrack
        handler.removeCallbacksAndMessages(null)
        moveAnim?.cancel()
        cancelGesture()
        speechRelocating = false
        avatar?.animate()?.cancel()
        avatar?.still = false
        speechReturnHome = false
        bubbleWrap?.visibility = View.GONE
        cheerView?.visibility = View.GONE
        avatar?.alpha = 1f
        bubbleShownAt = 0L
    }

    private fun normalAvatarPx() = ui.dp(if (ui.elderly) 82 else 64)
    // 32dp at x=2dp ends at 34dp, before the 37dp where option cards
    // start (16 page + 16 group + 5 card margin): never touches a card
    private fun denseAvatarPx() = ui.dp(if (ui.elderly) 34 else 32)
    private fun avatarSize() =
        if (curAvatarPx > 0) curAvatarPx else normalAvatarPx()

    private fun setAvatarPx(px: Int) {
        curAvatarPx = px
        val av = avatar ?: return
        val lp = av.layoutParams ?: return
        lp.width = px; lp.height = px
        av.layoutParams = lp
    }

    /** Bottom corner above the navigation, in the page margin. */
    private fun dockX() = ui.dp(2).toFloat()
    private fun dockY() = maxY() - ui.dp(4)

    fun setDensePage(dense: Boolean) {
        if (densePage == dense) return
        densePage = dense
        if (!CompanionPrefs.enabled(a) || avatar == null) return
        handler.removeCallbacks(restoreAfterTouch)
        avatar?.alpha = 1f
        avatar?.scaleX = 1f; avatar?.scaleY = 1f
        if (dense) {
            // no unsolicited cloud over the options
            if (bubbleWrap?.visibility == View.VISIBLE) hideThought()
            cheerView?.visibility = View.GONE
            setAvatarPx(denseAvatarPx())
            root.post { moveTo(dockX(), dockY(), instant = false, spin = false) }
        } else {
            setAvatarPx(normalAvatarPx())
            root.post { placeHome(instant = false) }
        }
    }

    private val restoreAfterTouch = Runnable {
        val av = avatar ?: return@Runnable
        av.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).start()
    }

    /** Any touch on the page itself (not on the companion) makes the
     *  docked companion fade away until the user is done interacting,
     *  so it can never block the control underneath it. */
    fun onUserTouch(ev: MotionEvent) {
        if (!densePage || !foreground) return
        if (bubbleWrap?.visibility == View.VISIBLE) return
        val av = avatar ?: return
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val loc = IntArray(2)
                av.getLocationOnScreen(loc)
                val onAvatar = ev.rawX >= loc[0] && ev.rawX <= loc[0] + av.width &&
                    ev.rawY >= loc[1] && ev.rawY <= loc[1] + av.height
                if (onAvatar) return
                handler.removeCallbacks(restoreAfterTouch)
                if (av.alpha > 0.05f) {
                    av.animate().alpha(0f).scaleX(0.7f).scaleY(0.7f)
                        .setDuration(150).start()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(restoreAfterTouch)
                handler.postDelayed(restoreAfterTouch, 2000)
            }
        }
    }

    // Bubble size is MEASURED from the words first (comic-lettering rule:
    // write the words, then draw the cloud around them). Width grows with
    // message length, height with the real wrapped line count, so the
    // full text always shows — truncation is impossible by construction.
    private var curBubbleW = 0
    private var curBubbleH = 0
    private fun bubbleWidth() = if (curBubbleW > 0) curBubbleW else ui.dp(168)
    private fun bubbleHeight(question: Boolean) =
        if (curBubbleH > 0) curBubbleH else ui.dp(if (question) 128 else 104)

    // Cloud inner geometry, shared by measuring and building so the
    // measured size is exactly the drawn size: side padding keeps text
    // inside the cloud puffs, hearts reserve a fixed column beside it.
    private fun bubblePadX() = ui.dp(if (ui.elderly) 24 else 21)
    private fun bubblePadTop() = ui.dp(if (ui.elderly) 20 else 17)
    private fun bubblePadBottom() = ui.dp(if (ui.elderly) 18 else 15)
    private fun heartsW() = ui.dp(if (ui.elderly) 34 else 30)
    private fun bubbleTextSp() = if (ui.elderly) 16.5f else 14f

    private fun measureBubble(msg: String, question: Boolean) {
        val elderly = ui.elderly
        // The cloud must fit BESIDE the character at the speaking stage:
        // screen - avatar - dot gap - margins. Never wider than that,
        // so side placement never has to clamp over the character.
        val fitBeside = if (root.width > 0)
            root.width - avatarSize() - ui.dp(26) - ui.dp(14)
        else ui.dp(228)
        val maxW = minOf(ui.dp(if (elderly) 238 else 228), fitBeside)
            .coerceAtLeast(ui.dp(150))
        val minW = ui.dp(if (elderly) 164 else 152)
        val chrome = bubblePadX() * 2 + heartsW() + ui.dp(5)
        val paint = android.text.TextPaint()
        paint.textSize = bubbleTextSp() * a.resources.displayMetrics.scaledDensity
        paint.typeface = android.graphics.Typeface.create(
            ui.bodyFace, android.graphics.Typeface.BOLD)
        fun layoutFor(w: Int) = android.text.StaticLayout.Builder
            .obtain(msg, 0, msg.length, paint,
                (w - chrome).coerceAtLeast(ui.dp(72)))
            .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.12f)
            .setIncludePad(false)
            .build()
        // Start from a width that suits the message length, then widen
        // until it reads in at most 4 lines. Height comes from the real
        // layout height — no cap that could clip a line.
        var w = ui.dp(118 + (msg.length * 2.6f).toInt()).coerceIn(minW, maxW)
        var layout = layoutFor(w)
        while (layout.lineCount > 4 && w < maxW) {
            w = minOf(maxW, w + ui.dp(18))
            layout = layoutFor(w)
        }
        var h = layout.height + bubblePadTop() + bubblePadBottom()
        if (question) h += ui.dp(if (elderly) 42 else 38)
        curBubbleW = w
        curBubbleH = h.coerceAtLeast(ui.dp(if (elderly) 88 else 80))
    }

    private fun build() {
        root.removeAllViews()
        moveAnim?.cancel()
        if (!CompanionPrefs.enabled(a)) {
            root.visibility = View.GONE
            return
        }
        root.visibility = View.VISIBLE
        val elderly = ui.elderly
        curAvatarPx = if (densePage) denseAvatarPx() else normalAvatarPx()
        val size = avatarSize()

        // ---- thought bubble: dots growing into the main bubble ----
        val wrap = FrameLayout(a)
        wrap.isClickable = false
        wrap.visibility = View.GONE

        val bb = LinearLayout(a)
        bb.orientation = LinearLayout.VERTICAL
        bb.gravity = Gravity.CENTER
        bb.background = CloudDrawable(Color.WHITE)
        // The cloud (and its words) always draws ABOVE the character:
        // even a transient overlap can never cover the text.
        bb.elevation = ui.dp(22).toFloat()
        // Safe inner zone: text, hearts and chips live entirely inside
        // this padding — the same numbers measureBubble() used.
        bb.setPadding(bubblePadX(), bubblePadTop(), bubblePadX(), bubblePadBottom())
        val msgRow = LinearLayout(a)
        msgRow.orientation = LinearLayout.HORIZONTAL
        msgRow.gravity = Gravity.CENTER
        val hearts = TextView(a)
        hearts.textSize = if (elderly) 13f else 12f
        hearts.gravity = Gravity.CENTER
        hearts.maxLines = 1
        hearts.includeFontPadding = false
        // fixed column beside the text, exactly as measured
        msgRow.addView(hearts, LinearLayout.LayoutParams(
            heartsW(), LinearLayout.LayoutParams.WRAP_CONTENT))
        val bt = TextView(a)
        bt.textSize = bubbleTextSp()
        bt.typeface = android.graphics.Typeface.create(
            ui.bodyFace, android.graphics.Typeface.BOLD)
        bt.setTextColor(Color.parseColor("#16213A"))
        bt.gravity = Gravity.CENTER
        bt.maxLines = 8
        bt.ellipsize = null // full text always; bubble is measured to fit
        bt.includeFontPadding = false
        bt.setLineSpacing(0f, 1.12f)
        val btLp = LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        )
        btLp.marginStart = ui.dp(5)
        msgRow.addView(bt, btLp)
        bb.addView(
            msgRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        val rr = LinearLayout(a)
        rr.orientation = LinearLayout.HORIZONTAL
        rr.gravity = Gravity.CENTER
        rr.visibility = View.GONE
        bb.addView(rr, ui.lp(6))
        wrap.addView(
            bb,
            FrameLayout.LayoutParams(bubbleWidth(), bubbleHeight(false))
        )

        fun dot(dpSize: Int): View {
            val d = View(a)
            d.background = CloudDrawable(Color.WHITE)
            d.elevation = ui.dp(21).toFloat()
            wrap.addView(d, FrameLayout.LayoutParams(ui.dp(dpSize), ui.dp(dpSize)))
            return d
        }
        val d2 = dot(17)   // biggest dot, nearest the bubble
        val d1 = dot(11)   // middle dot
        val d0 = dot(6)    // smallest dot, nearest the companion

        root.addView(
            wrap,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        bubbleWrap = wrap; bubbleBox = bb; bubbleText = bt; replyRow = rr
        bubbleHearts = hearts
        dot0 = d0; dot1 = d1; dot2 = d2

        // ---- avatar (no frame) ----
        val av = CompanionView(a)
        av.elevation = ui.dp(16).toFloat() // above app cards, below the cloud
        av.character = CompanionPrefs.character(a)
        av.contentDescription = "رفيق يقين: " + CompanionPrefs.name(a)
        attachAvatarTouch(av)
        val alp = FrameLayout.LayoutParams(size, size)
        alp.gravity = Gravity.TOP or Gravity.START
        root.addView(av, alp)
        avatar = av

        // floating two-word cheer that pops out while it dances/flips
        val cheer = TextView(a)
        cheer.background = CloudDrawable(Color.WHITE)
        cheer.elevation = ui.dp(20).toFloat()
        cheer.setPadding(ui.dp(17), ui.dp(12), ui.dp(17), ui.dp(12))
        cheer.maxWidth = ui.dp(196)
        cheer.textSize = if (elderly) 14.5f else 13f
        cheer.typeface = android.graphics.Typeface.create(
            ui.bodyFace, android.graphics.Typeface.BOLD)
        cheer.setTextColor(Color.parseColor("#16213A"))
        cheer.gravity = Gravity.CENTER
        cheer.visibility = View.GONE
        cheer.isClickable = false
        root.addView(
            cheer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        cheerView = cheer

        root.post {
            if (densePage) moveTo(dockX(), dockY(), instant = true, spin = false)
            else placeHome(instant = true)
        }
    }

    fun rebuild() {
        handler.removeCallbacks(hideBubble)
        bubbleShownAt = 0L
        build()
        refresh(userTapped = false)
    }

    // ---------- positioning / roaming ----------

    private fun maxX(): Float = maxOf(0f, (root.width - avatarSize()).toFloat())
    private fun maxY(): Float = maxOf(0f, (root.height - avatarSize() - ui.dp(86)).toFloat())

    private fun placeHome(instant: Boolean) {
        if (root.width == 0) return
        if (densePage) {
            moveTo(dockX(), dockY(), instant, spin = false)
            return
        }
        moveTo(maxX() / 2f, ui.dp(2).toFloat(), instant, spin = false)
    }

    /**
     * One calm, calculated move: shallow arc to an exact safe spot,
     * fully on screen (never half-out, never peeking from behind the
     * edge), slight lean into travel, soft landing, no random spin.
     * [onDone] fires only when the move truly finishes — speech waits
     * for it instead of appearing mid-flight over the prayer card.
     */
    private fun moveTo(
        x: Float, y: Float, instant: Boolean, spin: Boolean,
        onDone: (() -> Unit)? = null
    ) {
        val av = avatar ?: return
        val tx = x.coerceIn(0f, maxX())
        val ty = y.coerceIn(0f, maxY())
        moveAnim?.cancel()
        cancelGesture() // no competing animation on the same view
        if (instant || reduceMotion) {
            av.translationX = tx; av.translationY = ty
            av.rotation = 0f; av.scaleX = 1f; av.scaleY = 1f
            positionBubble()
            onDone?.invoke()
            return
        }
        val sx = av.translationX; val sy = av.translationY
        val dist = kotlin.math.hypot(tx - sx, ty - sy)
        if (dist < ui.dp(6)) {
            av.translationX = tx; av.translationY = ty
            positionBubble(); onDone?.invoke(); return
        }
        // shallow arc: control point lifted a little, never a big hop
        val cx = (sx + tx) / 2f
        val cy = minOf(sy, ty) - minOf(ui.dp(16).toFloat(), dist * 0.06f)
        val dur = (520 + dist * 0.85f).toLong().coerceIn(620, 1600)
        val dir = if (tx > sx) 1f else -1f
        if (!quietHours() && !CompanionPrefs.mutedToday(a)) {
            if (spin) Sfx.companionSpin(a) else Sfx.companionRoamLaunch(a)
            Sfx.delayed(dur - 90) {
                if (!quietHours() && !CompanionPrefs.mutedToday(a))
                    Sfx.companionRoamArrive(a)
            }
        }
        var cancelled = false
        val anim = ValueAnimator.ofFloat(0f, 1f)
        anim.duration = dur
        anim.interpolator = AccelerateDecelerateInterpolator()
        anim.addUpdateListener { va ->
            val t = va.animatedValue as Float
            val u = 1f - t
            av.translationX = (u * u * sx + 2 * u * t * cx + t * t * tx)
                .coerceIn(0f, maxX())
            av.translationY = (u * u * sy + 2 * u * t * cy + t * t * ty)
                .coerceIn(0f, maxY())
            val lean = kotlin.math.sin(t * Math.PI).toFloat() * 6f * dir
            av.rotation = if (spin) t * 360f * dir else lean
            positionBubble()
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationCancel(animation: Animator) {
                cancelled = true
            }
            override fun onAnimationEnd(animation: Animator) {
                av.rotation = 0f; av.scaleX = 1f; av.scaleY = 1f
                if (!cancelled) {
                    av.translationX = tx; av.translationY = ty
                }
                positionBubble()
                if (!cancelled) onDone?.invoke()
            }
        })
        moveAnim = anim
        anim.start()
    }

    /**
     * Cloud placement, deterministic and guaranteed: the cloud rect
     * NEVER intersects the character rect (that intersection is exactly
     * the screenshot bug — bee standing on its own words).
     *  - character at a side edge (the speaking stage): cloud beside it,
     *    toward screen centre, separated by the thought-dot gap.
     *    measureBubble() caps the cloud width so this always fits.
     *  - character elsewhere (pinned by the user): cloud below it, or
     *    above it when there is no room below — vertical separation
     *    makes overlap impossible regardless of horizontal clamping.
     * Thought dots grow from the head to the nearest cloud edge point.
     */
    private fun positionBubble() {
        val av = avatar ?: return
        val wrap = bubbleWrap ?: return
        if (wrap.visibility != View.VISIBLE || root.width == 0) return
        val bb = bubbleBox ?: return
        val d0 = dot0 ?: return
        val d1 = dot1 ?: return
        val d2 = dot2 ?: return
        val size = avatarSize().toFloat()
        val bw = bubbleWidth().toFloat()
        val bh = (bb.layoutParams?.height ?: bubbleHeight(false)).toFloat()
        val avX = av.translationX; val avY = av.translationY
        val avCx = avX + size / 2f
        val avCy = avY + size / 2f
        val headX = avCx
        val headY = avY + size * 0.14f
        val gap = ui.dp(26).toFloat() // room for the three thought dots
        val margin = ui.dp(8).toFloat()
        val bottomLimit = root.height - ui.dp(92).toFloat()
        val atLeftEdge = avX < root.width * 0.16f
        val atRightEdge = avX > root.width * 0.68f
        var bestX: Float
        var bestY: Float
        when {
            atLeftEdge && avX + size + gap + bw <= root.width - margin -> {
                bestX = avX + size + gap
                bestY = (avCy - bh / 2f).coerceIn(margin, maxOf(margin, bottomLimit - bh))
            }
            atRightEdge && avX - gap - bw >= margin -> {
                bestX = avX - gap - bw
                bestY = (avCy - bh / 2f).coerceIn(margin, maxOf(margin, bottomLimit - bh))
            }
            avY + size + gap + bh <= bottomLimit -> {
                bestX = (avCx - bw / 2f)
                    .coerceIn(margin, maxOf(margin, root.width - bw - margin))
                bestY = avY + size + gap
            }
            else -> {
                bestX = (avCx - bw / 2f)
                    .coerceIn(margin, maxOf(margin, root.width - bw - margin))
                bestY = (avY - gap - bh).coerceAtLeast(margin)
            }
        }
        bubbleOnRight = bestX + bw / 2f >= avCx
        wrap.translationX = 0f; wrap.translationY = 0f
        bb.translationX = bestX; bb.translationY = bestY
        bubbleAbove = bestY + bh / 2f < avCy
        // dots from the head to the nearest cloud edge point, in the gap
        val edgeX = if (headX < bestX) bestX
            else if (headX > bestX + bw) bestX + bw else headX
        val edgeY = if (headY < bestY) bestY
            else if (headY > bestY + bh) bestY + bh
            else bestY + bh * 0.5f
        fun placeDot(d: View, dpSize: Int, f: Float) {
            val px = headX + (edgeX - headX) * f
            val py = headY + (edgeY - headY) * f
            d.translationX = px - ui.dp(dpSize) / 2f
            d.translationY = py - ui.dp(dpSize) / 2f
        }
        placeDot(d0, 6, 0.24f)
        placeDot(d1, 11, 0.52f)
        placeDot(d2, 17, 0.80f)
    }

    private fun quietHours(): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour >= 23 || hour < 4) return true
        val cur = AdhanSchedule.current(a, System.currentTimeMillis())
        if (cur != null && (System.currentTimeMillis() - cur.second) / 60000L in 0..9) return true
        return false
    }

    private fun maybeWander() {
        if (!foreground || densePage) return
        if (!CompanionPrefs.enabled(a) || !CompanionPrefs.roamEnabled(a)) return
        if (bubbleWrap?.visibility == View.VISIBLE) return
        if (root.width == 0 || !root.isAttachedToWindow) return
        if (quietHours()) return
        wanderCount++
        if (wanderCount >= 4) { // drift back home after a few stops
            wanderCount = 0
            placeHome(instant = false)
            return
        }
        // Safe edge spots only, fully on screen, clear of the reading /
        // counting centre and of the bottom navigation.
        val spots = listOf(
            0f to 0.05f, 1f to 0.05f, 0f to 0.30f, 1f to 0.30f,
            0f to 0.56f, 1f to 0.56f
        )
        val spot = spots[rnd.nextInt(spots.size)]
        moveTo(maxX() * spot.first, maxY() * spot.second,
            instant = false, spin = false)
    }

    /** Tab switch: drift to a new edge spot, maybe a throttled comment. */
    fun onTab(i: Int) {
        currentTab = i
        root.bringToFront() // layer stays above every tab's cards
        if (!CompanionPrefs.enabled(a)) return
        if (densePage) {
            root.post { moveTo(dockX(), dockY(), false, spin = false) }
            return
        }
        if (CompanionPrefs.roamEnabled(a) && bubbleWrap?.visibility != View.VISIBLE) {
            val spots = listOf(1f to 0.06f, 0f to 0.28f, 1f to 0.48f,
                0.5f to 0f, 0f to 0.54f)
            val spot = spots[i.coerceIn(0, spots.size - 1)]
            root.post { moveTo(maxX() * spot.first, maxY() * spot.second, false, spin = false) }
        }
        val p = CompanionPrefs.of(a)
        val now = System.currentTimeMillis()
        if (CompanionPrefs.mutedToday(a)) return
        if (now - p.getLong("last_tab_speak", 0L) < 90_000L) return
        if (CompanionMemory.speaksToday(a) >= CompanionBrain.MAX_SPEAKS_PER_DAY) return
        if (quietHours()) return
        val keys = listOf("tab_home", "tab_circle", "tab_goals", "tab_dhikr", "tab_settings")
        p.edit().putLong("last_tab_speak", now).apply()
        val msg = CompanionContent.pick(a, keys[i.coerceIn(0, 4)],
            CompanionPrefs.temperament(a), vars())
        showThought(msg, CompanionMood.NORMAL, null)
        CompanionMemory.recordSpoke(a, keys[i.coerceIn(0, 4)])
    }

    private fun attachAvatarTouch(av: CompanionView) {
        var downX = 0f; var downY = 0f; var startTx = 0f; var startTy = 0f
        var dragging = false; var downAt = 0L
        av.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY
                    startTx = av.translationX; startTy = av.translationY
                    dragging = false; downAt = System.currentTimeMillis()
                    moveAnim?.cancel()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX; val dy = ev.rawY - downY
                    if (abs(dx) + abs(dy) > ui.dp(14) && !dragging) {
                        dragging = true
                        if (!quietHours() && !CompanionPrefs.mutedToday(a))
                            Sfx.companionDragStart(a)
                    }
                    if (dragging) {
                        // words never chase a dragged character
                        if (bubbleWrap?.visibility == View.VISIBLE) hideThought()
                        av.translationX = (startTx + dx).coerceIn(0f, maxX())
                        av.translationY = (startTy + dy).coerceIn(0f, maxY())
                        av.rotation = (dx * 0.03f).coerceIn(-10f, 10f)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val held = System.currentTimeMillis() - downAt
                    av.animate().rotation(0f).setDuration(220).start()
                    when {
                        dragging -> {
                            if (!quietHours() && !CompanionPrefs.mutedToday(a))
                                Sfx.companionDrop(a)
                            if (densePage) {
                                moveTo(dockX(), dockY(), instant = false, spin = false)
                                Toast.makeText(a,
                                    "الرفيق بيقف على جنب هنا عشان ميغطيش الخيارات",
                                    Toast.LENGTH_SHORT).show()
                            } else {
                            pinned = true
                            CompanionPrefs.setRoamEnabled(a, false)
                            Toast.makeText(a,
                                "ثبّتّ الرفيق هنا، شغّل التجول من الإعدادات ← رفيق يقين",
                                Toast.LENGTH_SHORT).show()
                            }
                        }
                        held > 550 -> {
                            pinned = false
                            placeHome(instant = false)
                        }
                        else -> onAvatarTap()
                    }
                    true
                }
                else -> false
            }
        }
    }

    /** Playful hop (+ optional full spin) used on tap / long press. */
    private fun hop(spin: Boolean) {
        val av = avatar ?: return
        if (reduceMotion) return
        if (!quietHours() && !CompanionPrefs.mutedToday(a)) {
            if (spin) Sfx.companionSpin(a) else Sfx.companionHopUp(a)
            Sfx.delayed(if (spin) 640 else 450) {
                if (!quietHours() && !CompanionPrefs.mutedToday(a))
                    Sfx.companionLand(a)
            }
        }
        av.animate().cancel()
        cancelGesture()
        val baseY = av.translationY
        val anim = ValueAnimator.ofFloat(0f, 1f)
        anim.duration = if (spin) 680 else 460
        anim.interpolator = AccelerateDecelerateInterpolator()
        anim.addUpdateListener { va ->
            val t = va.animatedValue as Float
            val arc = kotlin.math.sin(t * Math.PI).toFloat()
            av.translationY = (baseY - arc * ui.dp(if (spin) 28 else 20))
                .coerceIn(0f, maxY())
            av.rotation = if (spin) t * 360f
                else kotlin.math.sin(t * Math.PI).toFloat() * 5f
            av.scaleX = 1f - arc * 0.03f
            av.scaleY = 1f + arc * 0.04f
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                av.translationY = baseY; av.rotation = 0f
                av.scaleX = 1f; av.scaleY = 1f
            }
        })
        anim.start()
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
            userTapped = userTapped,
            recentTopics = CompanionMemory.recentTopics(a),
            adhkarMorningSaidToday = CompanionMemory.adhkarSaidToday(a, "adhkar_morning"),
            adhkarEveningSaidToday = CompanionMemory.adhkarSaidToday(a, "adhkar_evening"),
            predictedWeakDay = CompanionMemory.predictedWeakToday(a),
            suggestedLightWird = maxOf(33, min / 3),
            bestSpeakHour = CompanionMemory.bestSpeakHour(a)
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

    private fun contentKey(d: CompanionDecision): String = when (d.key) {
        "post_prayer" -> "after_prayer"
        "encourage" -> {
            val inp = lastInput
            if (inp == null || inp.wirdToday == 0) "wird_zero" else "wird_progress"
        }
        else -> d.key
    }

    /** First open after install/update: the companion introduces itself
     *  immediately so the feature is seen; later opens greet by time of
     *  day when a few hours have passed. Respects mute/quiet hours. */
    private fun welcomeIfNeeded() {
        if (densePage) return
        if (!CompanionPrefs.enabled(a) || CompanionPrefs.mutedToday(a)) return
        val p = CompanionPrefs.of(a)
        val now = System.currentTimeMillis()
        if (!p.getBoolean("welcomed_v2", false)) {
            p.edit().putBoolean("welcomed_v2", true)
                .putLong("last_greet", now).apply()
            val msg = "أهلًا بيك، أنا " + CompanionPrefs.name(a) +
                " رفيقك في يقين، دوس عليّا أي وقت"
            showThought(msg, CompanionMood.CELEBRATE, null)
            CompanionMemory.recordSpoke(a, "welcome")
            if (!quietHours()) Sfx.companionGreet(a)
            return
        }
        val prevSeen = CompanionMemory.touchSeen(a)
        if (quietHours()) return
        // Long absence: he notices, and says so warmly.
        if (prevSeen > 0 && now - prevSeen > 48 * 3600_000L) {
            p.edit().putLong("last_greet", now).apply()
            lastInput = gatherInput(false)
            showThought(
                CompanionContent.pick(a, "return_long",
                    CompanionPrefs.temperament(a), vars()),
                CompanionMood.CELEBRATE, null
            )
            CompanionMemory.recordSpoke(a, "return_long")
            Sfx.companionGreet(a)
            return
        }
        if (now - p.getLong("last_greet", 0L) < 3 * 3600_000L) return
        p.edit().putLong("last_greet", now).apply()
        // Continue the last conversation instead of starting cold.
        val lastReply = CompanionMemory.lastReplyKey(a)
        val followKey = when (lastReply) {
            "reply_tired" -> "followup_tired"
            "reply_fine", "reply_prayed", "reply_wird_done" -> "followup_fine"
            else -> null
        }
        if (followKey != null) {
            lastInput = gatherInput(false)
            showThought(
                CompanionContent.pick(a, followKey,
                    CompanionPrefs.temperament(a), vars()),
                CompanionMood.THINKING, null
            )
            CompanionMemory.recordSpoke(a, followKey)
            Sfx.companionGreet(a)
            return
        }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val key = when (hour) {
            in 4..10 -> "greet_morning"
            in 11..14 -> "greet_afternoon"
            in 15..21 -> "greet_evening"
            else -> "greet_night"
        }
        lastInput = gatherInput(false)
        showThought(
            CompanionContent.pick(a, key, CompanionPrefs.temperament(a), vars()),
            CompanionMood.HAPPY, null
        )
        CompanionMemory.recordSpoke(a, key)
        Sfx.companionGreet(a)
    }

    /** Celebrate wird milestones (25/50/75/100%) the moment they cross. */
    private fun checkMilestone(): Boolean {
        if (densePage) return false
        val min = maxOf(1, a.prefs.getInt(K2.DAILY_MIN, 33))
        val today = Stats.today(a)
        val frac = today.toFloat() / min
        val level = when {
            frac >= 1f -> 4; frac >= 0.75f -> 3; frac >= 0.5f -> 2; frac >= 0.25f -> 1
            else -> 0
        }
        if (level == 0) return false
        val p = CompanionPrefs.of(a)
        val day = CompanionPrefs.dayKey(System.currentTimeMillis())
        val seen = if (p.getString("milestone_day", "") == day)
            p.getInt("milestone_level", 0) else 0
        if (level <= seen) return false
        p.edit().putString("milestone_day", day).putInt("milestone_level", level).apply()
        if (CompanionPrefs.mutedToday(a) || quietHours()) return false
        lastInput = gatherInput(false)
        val key = if (level == 4) "wird_done" else "wird_progress"
        showThought(
            CompanionContent.pick(a, key, CompanionPrefs.temperament(a), vars()),
            if (level == 4) CompanionMood.CELEBRATE else CompanionMood.HAPPY, null
        )
        CompanionMemory.recordSpoke(a, "milestone")
        // still while speaking; hearts carry the celebration
        if (level == 4) { burstHearts(big = true); Sfx.companionCelebrate(a) }
        else Sfx.companionHappy(a)
        return true
    }

    fun refresh(userTapped: Boolean) {
        if (CompanionPrefs.roamEnabled(a)) pinned = false
        if (!CompanionPrefs.enabled(a)) { root.visibility = View.GONE; return }
        root.visibility = View.VISIBLE
        CompanionMemory.recordOpen(a)
        val min = maxOf(1, a.prefs.getInt(K2.DAILY_MIN, 33))
        CompanionMemory.recordWirdProgress(a, Stats.today(a), min)
        if (!userTapped && checkMilestone()) return
        val input = gatherInput(userTapped)
        lastInput = input
        val decision = CompanionBrain.decide(input)
        lastDecision = decision
        avatar?.character = CompanionPrefs.character(a)
        avatar?.mood = decision.mood
        if (decision.speak && decision.message.isNotEmpty()) {
            val msg = if (decision.question != null) decision.message
            else CompanionContent.pick(a, contentKey(decision),
                CompanionPrefs.temperament(a), vars())
            showThought(msg, decision.mood, decision.question)
            CompanionMemory.recordSpoke(a, decision.key)
        }
    }

    /** Coloured hearts (and a star or two) float up from the companion
     *  on joy/celebration — pure delight, removed after the animation. */
    private fun burstHearts(big: Boolean) {
        if (reduceMotion) return
        val av = avatar ?: return
        val hearts = listOf("❤️", "🧡", "💛", "💚", "💙", "💜", "🤍", "✨", "🌟")
        val count = if (big) 14 else 7
        val cx = av.translationX + avatarSize() / 2f
        val cy = av.translationY + avatarSize() * 0.25f
        repeat(count) { i ->
            val tv = TextView(a)
            tv.text = hearts[rnd.nextInt(hearts.size)]
            tv.textSize = if (big) 17f + rnd.nextInt(9) else 14f + rnd.nextInt(7)
            val lp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            lp.gravity = Gravity.TOP or Gravity.START
            root.addView(tv, lp)
            tv.translationX = cx + (rnd.nextInt(61) - 30)
            tv.translationY = cy
            tv.alpha = 0f
            val driftX = (rnd.nextInt(141) - 70).toFloat()
            val rise = ui.dp(90 + rnd.nextInt(80)).toFloat()
            tv.animate().alpha(1f).setStartDelay(i * 55L).setDuration(220)
                .withEndAction {
                    tv.animate().alpha(0f)
                        .translationX(tv.translationX + driftX)
                        .translationY(cy - rise)
                        .rotation((rnd.nextInt(61) - 30).toFloat())
                        .setDuration(1250 + rnd.nextInt(500).toLong())
                        .setInterpolator(DecelerateInterpolator())
                        .withEndAction { root.removeView(tv) }
                        .start()
                }.start()
        }
    }


    private var animRunning = false
    private var animAnimator: ValueAnimator? = null

    /** Cancel a running gesture only; its listener restores the exact
     *  base spot. Cancelling a finished animator is a no-op here so a
     *  stale base can never teleport the character. */
    private fun cancelGesture() {
        val va = animAnimator ?: return
        animAnimator = null
        if (va.isRunning) va.cancel()
        animRunning = false
    }

    /** Play one named animation, calm edition: smaller hops, gentler
     *  tilt/squash, side-to-side only for dance/shuffle, exact return
     *  to the base spot, always fully on screen. NEVER while speaking —
     *  the character stands still and the words stay steady. Gentle
     *  ambient gestures pass sound=false (presence, not chirping). */
    fun playAnim(anim: CompanionAnim, sound: Boolean = true) {
        val av = avatar ?: return
        if (!foreground || reduceMotion) return
        if (bubbleWrap?.visibility == View.VISIBLE) return
        cancelGesture() // a new animation always takes over
        if (sound && !quietHours() && !CompanionPrefs.mutedToday(a))
            Sfx.companionAnim(a, anim.name.lowercase())
        // duration, hopPx, rotDeg, squash, wiggleCycles, spinTurns
        val p = when (anim) {
            CompanionAnim.FLOAT -> floatArrayOf(2600f, 0f, 2f, 0.015f, 1f, 0f)
            CompanionAnim.BREATHE -> floatArrayOf(3200f, 0f, 0f, 0.03f, 1f, 0f)
            CompanionAnim.BLINK -> floatArrayOf(650f, 0f, 0f, 0.08f, 1f, 0f)
            CompanionAnim.TILT_RIGHT -> floatArrayOf(1400f, 0f, 8f, 0.01f, 1f, 0f)
            CompanionAnim.TILT_LEFT -> floatArrayOf(1400f, 0f, -8f, 0.01f, 1f, 0f)
            CompanionAnim.SPIN -> floatArrayOf(760f, 18f, 0f, 0.03f, 1f, 1f)
            CompanionAnim.SPIN_REVERSE -> floatArrayOf(760f, 18f, 0f, 0.03f, 1f, -1f)
            CompanionAnim.HOP_SMALL -> floatArrayOf(520f, 20f, 4f, 0.05f, 1f, 0f)
            CompanionAnim.HOP_CELEBRATE -> floatArrayOf(900f, 36f, 7f, 0.07f, 2f, 0f)
            CompanionAnim.LAND_SQUASH -> floatArrayOf(560f, 0f, 0f, 0.10f, 2f, 0f)
            CompanionAnim.BOUNCE_BACK -> floatArrayOf(820f, 12f, -5f, 0.08f, 2f, 0f)
            CompanionAnim.WORRY_SHAKE -> floatArrayOf(800f, 0f, 3f, 0.02f, 3f, 0f)
            CompanionAnim.SLEEPY_SINK -> floatArrayOf(3000f, -5f, 4f, 0.02f, 1f, 0f)
            CompanionAnim.YAWN -> floatArrayOf(2100f, -2f, -5f, 0.05f, 1f, 0f)
            CompanionAnim.THINK_TILT -> floatArrayOf(2400f, 0f, 7f, 0.01f, 1f, 0f)
            CompanionAnim.TALK_PULSE -> floatArrayOf(1100f, 2f, 3f, 0.03f, 2f, 0f)
            CompanionAnim.LAUGH -> floatArrayOf(950f, 8f, 5f, 0.05f, 3f, 0f)
            CompanionAnim.HEARTS_JOY -> floatArrayOf(1200f, 20f, 5f, 0.05f, 2f, 0f)
            CompanionAnim.STARS_CELEBRATE -> floatArrayOf(1400f, 32f, 0f, 0.06f, 2f, 1f)
            CompanionAnim.ROAM_LAUNCH -> floatArrayOf(620f, 14f, -7f, 0.05f, 1f, 0f)
            CompanionAnim.ROAM_ARRIVE -> floatArrayOf(700f, 10f, 5f, 0.07f, 2f, 0f)
            CompanionAnim.PEEK_RIGHT -> floatArrayOf(1500f, 0f, 10f, 0.02f, 1f, 0f)
            CompanionAnim.PEEK_LEFT -> floatArrayOf(1500f, 0f, -10f, 0.02f, 1f, 0f)
            CompanionAnim.HIDE_PEEK -> floatArrayOf(1700f, 0f, 11f, 0.02f, 1f, 0f)
            CompanionAnim.DRAG_TILT -> floatArrayOf(600f, 4f, 8f, 0.03f, 1f, 0f)
            CompanionAnim.DROP_SETTLE -> floatArrayOf(780f, 5f, -3f, 0.09f, 2f, 0f)
            CompanionAnim.TAP_BOUNCE -> floatArrayOf(540f, 18f, 5f, 0.06f, 1f, 0f)
            CompanionAnim.TAP_RAPID -> floatArrayOf(800f, 12f, 6f, 0.05f, 3f, 0f)
            CompanionAnim.GREET_BOW -> floatArrayOf(1300f, 4f, 0f, 0.07f, 1f, 0f)
            CompanionAnim.FAREWELL_DRIFT -> floatArrayOf(2600f, 6f, -5f, 0.02f, 1f, 0f)
            CompanionAnim.RETURN_JOY -> floatArrayOf(1500f, 30f, 0f, 0.06f, 2f, 1f)
            CompanionAnim.PRAYER_ATTENTION -> floatArrayOf(1600f, 4f, 0f, 0.03f, 1f, 0f)
            CompanionAnim.COUNT_CHEER -> floatArrayOf(900f, 20f, 5f, 0.05f, 2f, 0f)
            CompanionAnim.QUESTION_BOB -> floatArrayOf(1300f, 6f, 6f, 0.02f, 1f, 0f)
            CompanionAnim.DANCE -> floatArrayOf(1700f, 14f, 11f, 0.05f, 4f, 0f)
            CompanionAnim.DANCE_TWIST -> floatArrayOf(1600f, 11f, 15f, 0.04f, 4f, 0f)
            CompanionAnim.SOMERSAULT -> floatArrayOf(900f, 44f, 0f, 0.04f, 1f, 1f)
            CompanionAnim.SOMERSAULT_REVERSE -> floatArrayOf(900f, 44f, 0f, 0.04f, 1f, -1f)
            CompanionAnim.DIVE_DOWN -> floatArrayOf(1100f, -30f, -6f, 0.04f, 1f, 0f)
            CompanionAnim.RISE_UP -> floatArrayOf(1200f, 42f, 5f, 0.04f, 1f, 0f)
            CompanionAnim.SIDE_SHUFFLE -> floatArrayOf(1400f, 6f, 9f, 0.03f, 4f, 0f)
            CompanionAnim.BOUNCE_DANCE -> floatArrayOf(1500f, 22f, 8f, 0.07f, 3f, 0f)
        }
        animRunning = true
        val baseY = av.translationY
        val baseX = av.translationX
        animBaseX = baseX; animBaseY = baseY
        // side-to-side belongs to dance/shuffle only; everything else
        // stays exactly over its spot (no drifting into the cloud)
        val xAmp = when (anim) {
            CompanionAnim.DANCE, CompanionAnim.DANCE_TWIST -> ui.dp(6).toFloat()
            CompanionAnim.SIDE_SHUFFLE -> ui.dp(8).toFloat()
            else -> 0f
        }
        val va = ValueAnimator.ofFloat(0f, 1f)
        va.duration = p[0].toLong()
        va.interpolator = AccelerateDecelerateInterpolator()
        va.addUpdateListener { v ->
            val t = v.animatedValue as Float
            val arc = kotlin.math.sin(t * Math.PI).toFloat()
            val wig = kotlin.math.sin(t * Math.PI * 2 * p[4]).toFloat()
            av.translationY = (baseY - arc * ui.dp(p[1].toInt()))
                .coerceIn(0f, maxY())
            av.translationX = (baseX + wig * xAmp * arc)
                .coerceIn(0f, maxX())
            av.rotation = if (p[5] != 0f) t * 360f * p[5]
                else wig * p[2] * arc
            av.scaleX = 1f - arc * p[3] * 0.6f
            av.scaleY = 1f + arc * p[3] - if (t > 0.9f) p[3] * 0.7f else 0f
        }
        va.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (animAnimator !== va) return
                animAnimator = null
                animRunning = false
                av.translationY = baseY; av.translationX = baseX
                av.rotation = 0f; av.scaleX = 1f; av.scaleY = 1f
            }
        })
        va.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationCancel(animation: Animator) {
                animRunning = false
                // restore the exact base spot: a cancelled gesture must
                // never leave the character offset into the cloud
                av.translationY = animBaseY; av.translationX = animBaseX
                av.rotation = 0f; av.scaleX = 1f; av.scaleY = 1f
            }
        })
        animAnimator = va
        va.start()
        // flying hearts are reserved for completing the wird (see
        // checkMilestone); everyday joy lives beside the message
    }

    // ---------- thought bubble ----------

    private fun showThought(
        msg: String, mood: CompanionMood, question: CompanionContent.Question?
    ) {
        if (!foreground) return // never speak outside the app
        // On option-dense pages only a direct tap may raise the cloud.
        if (densePage && !speechFromTap) return
        // Speaking stage: unless the user pinned the companion, it first
        // glides to a safe side edge (cloud beside it over decorative
        // space, never over the countdown/chips/calendar/nav) and only
        // THEN speaks — speech waits for the move to truly finish via
        // onDone, instead of appearing mid-flight (the old fixed 780ms
        // delay fired while the move was still running, leaving the
        // character standing on top of its own words).
        val av0 = avatar
        if (av0 != null && !densePage && root.width > 0 && !speechRelocating &&
            bubbleWrap?.visibility != View.VISIBLE && !pinned
        ) {
            // Top corner stage: character in the corner, cloud beside
            // it over the sky/header band — the prayer name, time,
            // countdown and chips below stay completely uncovered.
            val stageY = ui.dp(8).toFloat()
            val atEdge = av0.translationX < root.width * 0.16f ||
                av0.translationX > root.width * 0.68f
            val inStage = atEdge && av0.translationY < ui.dp(40)
            if (!inStage) {
                speechRelocating = true
                speechReturnHome = !CompanionPrefs.roamEnabled(a)
                val cx = av0.translationX + avatarSize() / 2f
                val toLeft = cx <= root.width / 2f
                moveTo(
                    if (toLeft) ui.dp(6).toFloat() else maxX() - ui.dp(6),
                    stageY, instant = reduceMotion, spin = false
                ) {
                    speechRelocating = false
                    showThought(msg, mood, question)
                }
                return
            }
        }
        measureBubble(msg, question != null)
        val wrap = bubbleWrap ?: return
        // pastel cloud + matching thought dots, rotating by mood
        val cloudColor = pastelFor(mood)
        bubbleBox?.background = CloudDrawable(cloudColor)
        dot0?.background = CloudDrawable(cloudColor)
        dot1?.background = CloudDrawable(cloudColor)
        dot2?.background = CloudDrawable(cloudColor)
        bubbleText?.typeface = android.graphics.Typeface.create(
            ui.bodyFace, android.graphics.Typeface.BOLD) // app font, readable
        bubbleText?.text = msg
        bubbleHearts?.text = when (mood) {
            CompanionMood.CELEBRATE -> "💜💛"
            CompanionMood.HAPPY -> "❤️🧡"
            CompanionMood.THINKING -> "💙"
            CompanionMood.WORRIED -> "🤍"
            CompanionMood.SLEEPY -> "💜"
            else -> "💚"
        }
        avatar?.mood = mood
        val rr = replyRow
        rr?.removeAllViews()
        if (question != null && rr != null) {
            rr.visibility = View.VISIBLE
            for ((label, replyKey, action) in question.options) {
                val chip = TextView(a)
                chip.text = label
                chip.textSize = if (ui.elderly) 13f else 11.5f
                chip.typeface = android.graphics.Typeface.create(ui.bodyFace, android.graphics.Typeface.BOLD)
                chip.setTextColor(ui.pal.accent)
                chip.background = ui.round(ui.withAlpha(ui.pal.accent, 34), 999)
                chip.gravity = Gravity.CENTER
                chip.setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4))
                chip.maxLines = 1
                chip.includeFontPadding = false
                chip.isClickable = true
                ui.ripple(chip)
                chip.setOnClickListener {
                    if (!quietHours()) Sfx.companionReply(a)
                    CompanionMemory.recordResponse(a, true)
                    CompanionMemory.recordReply(a, replyKey)
                    bubbleShownAt = 0L
                    speechFromTap = true
                    showThought(CompanionContent.reply(replyKey),
                        CompanionMood.HAPPY, null)
                    speechFromTap = false
                    if (action != CompanionAction.NONE) {
                        handler.postDelayed({ runAction(action) }, 1100)
                    }
                }
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                lp.marginStart = ui.dp(3); lp.marginEnd = ui.dp(3)
                rr.addView(chip, lp)
            }
        } else {
            rr?.visibility = View.GONE
        }

        bubbleBox?.layoutParams = FrameLayout.LayoutParams(
            bubbleWidth(), bubbleHeight(question != null))
        bubbleBox?.requestLayout()
        wrap.visibility = View.VISIBLE
        if (!CompanionPrefs.mutedToday(a) && !quietHours()) {
            when {
                question != null -> Sfx.companionQuestion(a)
                mood == CompanionMood.CELEBRATE -> Sfx.companionCelebrate(a)
                mood == CompanionMood.HAPPY -> Sfx.companionHappy(a)
                mood == CompanionMood.WORRIED -> Sfx.companionWorried(a)
                mood == CompanionMood.SLEEPY -> Sfx.companionSleep(a)
                mood == CompanionMood.THINKING -> Sfx.companionThinking(a)
                else -> Sfx.companionBubble(a)
            }
        }
        wrap.post {
            positionBubble()
            // dots grow in sequence, then the bubble pops
            val parts = listOfNotNull(dot0, dot1, dot2, bubbleBox)
            if (reduceMotion) {
                parts.forEach { it.alpha = 1f; it.scaleX = 1f; it.scaleY = 1f }
            } else {
                parts.forEachIndexed { i, v ->
                    v.alpha = 0f; v.scaleX = 0.2f; v.scaleY = 0.2f
                    v.pivotX = v.width / 2f
                    v.pivotY = if (bubbleAbove) v.height.toFloat() else 0f
                    v.animate().alpha(1f).scaleX(1f).scaleY(1f)
                        .setStartDelay(i * 90L)
                        .setDuration(240)
                        .setInterpolator(OvershootInterpolator(1.15f)).start()
                }
            }
            positionBubble()
        }
        // Stand completely still while speaking: cancel any gesture
        // (restoring the exact base spot) and freeze the drawn pose.
        // Mood shows in the face/hearts/cloud colour, not in shaking.
        cancelGesture()
        avatar?.still = true
        avatar?.rotation = 0f; avatar?.scaleX = 1f; avatar?.scaleY = 1f
        positionBubble()
        bubbleShownAt = System.currentTimeMillis()
        handler.removeCallbacks(hideBubble)
        handler.postDelayed(hideBubble, if (question != null) 22_000 else 9_500)
    }

    private fun hideThought() {
        val wrap = bubbleWrap ?: return
        avatar?.still = false
        if (speechReturnHome) {
            speechReturnHome = false
            // roam is off: glide back home after speaking from the stage
            handler.postDelayed({
                if (bubbleWrap?.visibility != View.VISIBLE && !pinned)
                    placeHome(instant = false)
            }, 500)
        }
        if (wrap.visibility != View.VISIBLE) return
        if (!CompanionPrefs.mutedToday(a) && !quietHours())
            Sfx.companionBubbleHide(a)
        if (reduceMotion) { wrap.visibility = View.GONE; return }
        val parts = listOfNotNull(bubbleBox, dot2, dot1, dot0) // reverse sequence
        parts.forEachIndexed { i, v ->
            v.animate().alpha(0f).scaleX(0.3f).scaleY(0.3f)
                .setStartDelay(i * 90L).setDuration(200)
                .setInterpolator(DecelerateInterpolator())
                .setListener(if (i == parts.size - 1)
                    object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            wrap.visibility = View.GONE
                            parts.forEach {
                                it.alpha = 1f; it.scaleX = 1f; it.scaleY = 1f
                                it.animate().setListener(null)
                            }
                        }
                    } else null)
                .start()
        }
    }

    // ---------- sound ----------

    // ---------- tap: reaction + thought bubble ONLY, never a panel ----------

    private fun onAvatarTap() {
        val now = System.currentTimeMillis()
        tapStreak = if (now - lastTapMs < 4000) tapStreak + 1 else 1
        lastTapMs = now
        handler.removeCallbacks(hideBubble)
        handler.removeCallbacks(tapSpeak)
        bubbleShownAt = 0L
        // close any open cloud first: reaction, then speech, never both
        if (bubbleWrap?.visibility == View.VISIBLE) hideThought()

        val spin = tapStreak % 4 == 0
        hop(spin = spin)
        if (!CompanionPrefs.mutedToday(a) && !quietHours() && !spin) {
            Sfx.companionTap(a)
        }
        avatar?.mood = CompanionMood.HAPPY
        // A tap always opens a message in the thought cloud (never a
        // panel) — after the hop lands, so it speaks standing still.
        handler.postDelayed(tapSpeak, if (spin) 700L else 480L)
    }

    private val tapSpeak = Runnable {
        if (!foreground) return@Runnable
        tapTotal++
        val before = bubbleShownAt
        speechFromTap = true
        refresh(userTapped = true)
        if (bubbleShownAt == before) {
            if (tapTotal % 3 == 0) {
                val q = CompanionContent.questions[
                    (tapTotal / 3) % CompanionContent.questions.size]
                showThought(q.text, CompanionMood.THINKING, q)
            } else {
                val key = if (tapStreak >= 3) "tap_tease" else "encourage"
                if (tapStreak >= 3) tapStreak = 0
                val msg = CompanionContent.pick(a, key,
                    CompanionPrefs.temperament(a), vars())
                showThought(msg, CompanionMood.HAPPY, null)
            }
        }
        speechFromTap = false
    }

    /** Two-word cheer popping out of the companion while it dances,
     *  flips, dives or rises — small cloud, hearts beside the words,
     *  floats up and fades. Throttled and never over a thought bubble. */
    private fun showCheerWord() {
        if (!foreground || densePage || quietHours() || CompanionPrefs.mutedToday(a)) return
        if (bubbleWrap?.visibility == View.VISIBLE) return
        val now = System.currentTimeMillis()
        if (now - lastCheerMs < 7_000L) return
        val av = avatar ?: return
        val cheer = cheerView ?: return
        if (root.width == 0) return
        lastCheerMs = now
        val heartOptions = listOf("❤️🧡", "💜💙", "💛💚", "🩷💙")
        val hearts = heartOptions[rnd.nextInt(heartOptions.size)]
        cheer.background = CloudDrawable(pastelFor(CompanionMood.HAPPY))
        cheer.text = hearts + " " + CompanionContent.pick(
            a, "cheer_short", 0, vars())
        cheer.typeface = android.graphics.Typeface.create(
            ui.bodyFace, android.graphics.Typeface.BOLD)
        cheer.visibility = View.VISIBLE
        cheer.alpha = 0f; cheer.scaleX = 0.4f; cheer.scaleY = 0.4f
        cheer.post {
            val size = avatarSize().toFloat()
            val cx = av.translationX + size / 2f
            // Beside the companion toward screen centre, level with it.
            // If clamping to the screen would slide it over the
            // character, it goes below the character instead — the
            // cheer never covers and is never covered by it.
            var x = if (cx <= root.width / 2f)
                av.translationX + size + ui.dp(14)
            else av.translationX - cheer.width - ui.dp(14)
            var y = av.translationY + size / 2f - cheer.height / 2f
            val overlapsChar = x < av.translationX + size &&
                x + cheer.width > av.translationX &&
                y < av.translationY + size &&
                y + cheer.height > av.translationY
            if (overlapsChar || x < ui.dp(6) ||
                x + cheer.width > root.width - ui.dp(6)) {
                x = cx - cheer.width / 2f
                y = av.translationY + size + ui.dp(12)
                if (y + cheer.height > root.height - ui.dp(92))
                    y = av.translationY - cheer.height - ui.dp(12)
            }
            x = x.coerceIn(ui.dp(6).toFloat(),
                maxOf(ui.dp(6).toFloat(), (root.width - cheer.width - ui.dp(6)).toFloat()))
            y = y.coerceIn(ui.dp(6).toFloat(),
                maxOf(ui.dp(6).toFloat(), (root.height - cheer.height - ui.dp(92)).toFloat()))
            cheer.translationX = x; cheer.translationY = y
            cheer.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(260)
                .setInterpolator(OvershootInterpolator(1.15f))
                .withEndAction {
                    cheer.animate().alpha(0f)
                        .translationY(y - ui.dp(14))
                        .setStartDelay(1_150).setDuration(450)
                        .withEndAction { cheer.visibility = View.GONE }
                        .start()
                }.start()
        }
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
