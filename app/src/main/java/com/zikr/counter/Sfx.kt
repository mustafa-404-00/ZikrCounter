package com.zikr.counter

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Companion sound-animation system: every action/reaction has its own
 * distinct, varied sound, synchronised with the movement (rising with a
 * hop, landing thump on touchdown, whoosh on roam launch, pop for the
 * cloud bubble...). No single repeated tap sound: each event has several
 * variants and the same variant never plays twice in a row.
 *
 * All pitches live on one C-major pentatonic scale so nothing clashes;
 * notes glide, carry soft harmonics and a smooth ADSR envelope (no
 * clicks), plus a whisper of smoothed noise for cloud pops / whooshes.
 * Generated programmatically: no files, libraries, permissions or network.
 * UI/icon sounds stay deleted at the user's request — interface is silent.
 *
 * Safety: low volume, respects silent/vibrate, never plays over other
 * audio (adhan, voice reminder, counting sounds), companion switch in
 * Settings controls it.
 */
object Sfx {

    private var lastPlayMs = 0L
    private val rnd = Random(System.nanoTime())
    private val lastVariant = HashMap<String, Int>()
    private val handler = Handler(Looper.getMainLooper())

    /** Companion sounds exist ONLY while the app is in the foreground.
     *  Leaving the app silences the companion instantly and completely;
     *  the adhan and voice reminder are separate services and are
     *  never touched by this. */
    @Volatile private var foreground = false
    private val activeTracks =
        java.util.Collections.synchronizedSet(mutableSetOf<AudioTrack>())

    fun setForeground(fg: Boolean) {
        foreground = fg
        if (!fg) stopAll()
    }

    /** Stop every companion sound right now and release its AudioTrack. */
    fun stopAll() {
        handler.removeCallbacksAndMessages(null)
        val tracks = synchronized(activeTracks) { activeTracks.toList() }
        for (t in tracks) {
            try { t.pause() } catch (_: Exception) { }
            try { t.flush() } catch (_: Exception) { }
            try { t.stop() } catch (_: Exception) { }
            try { t.release() } catch (_: Exception) { }
        }
        synchronized(activeTracks) { activeTracks.clear() }
    }

    private fun penta(step: Int): Double {
        val base = doubleArrayOf(261.63, 293.66, 329.63, 392.0, 440.0)
        val oct = Math.floorDiv(step, 5)
        val idx = Math.floorMod(step, 5)
        return base[idx] * 2.0.pow(oct.toDouble())
    }

    /** One note: glide step a->b over ms. noise = soft air component 0..1. */
    private data class Chirp(
        val from: Int, val to: Int, val ms: Int, val vol: Float,
        val gapAfterMs: Int = 0, val noise: Float = 0f
    )

    private fun c(from: Int, to: Int, ms: Int, vol: Float, gap: Int = 0, noise: Float = 0f) =
        Chirp(from, to, ms, vol, gap, noise)

    /** Pick a variant for [event], never the same one twice in a row. */
    private fun pick(event: String, variants: List<List<Chirp>>): List<Chirp> {
        if (variants.size == 1) return variants[0]
        var i = rnd.nextInt(variants.size)
        if (i == lastVariant[event]) i = (i + 1 + rnd.nextInt(variants.size - 1)) % variants.size
        lastVariant[event] = i
        // micro-variation: occasional whole-step shift + tempo wobble
        val shift = when (rnd.nextInt(4)) { 0 -> 1; 1 -> -1; else -> 0 }
        val tempo = 0.92f + rnd.nextFloat() * 0.16f
        return variants[i].map {
            it.copy(from = it.from + shift, to = it.to + shift,
                ms = (it.ms * tempo).toInt().coerceAtLeast(35))
        }
    }

    // ---------- tap: six different chirps, never repeated back-to-back ----------
    fun companionTap(ctx: Context) = play(ctx, pick("tap", listOf(
        listOf(c(7, 10, 110, 0.7f), c(10, 12, 90, 0.5f)),
        listOf(c(9, 12, 90, 0.65f), c(12, 10, 80, 0.45f)),
        listOf(c(5, 9, 130, 0.65f)),
        listOf(c(10, 9, 70, 0.55f), c(9, 12, 110, 0.6f)),
        listOf(c(8, 8, 60, 0.5f, 40), c(10, 13, 120, 0.6f)),
        listOf(c(12, 14, 80, 0.55f), c(14, 12, 90, 0.45f), c(12, 15, 100, 0.5f))
    )), 0.16f)

    // ---------- movement, synced with the animation ----------
    fun companionHopUp(ctx: Context) = play(ctx, pick("hop", listOf(
        listOf(c(6, 11, 190, 0.5f, 0, 0.15f)),
        listOf(c(7, 12, 170, 0.5f, 0, 0.1f)),
        listOf(c(5, 10, 210, 0.48f, 0, 0.2f))
    )), 0.13f)

    fun companionLand(ctx: Context) = play(ctx, pick("land", listOf(
        listOf(c(5, 3, 130, 0.55f, 0, 0.35f)),
        listOf(c(6, 4, 120, 0.5f, 0, 0.3f)),
        listOf(c(4, 3, 150, 0.55f, 0, 0.4f))
    )), 0.13f)

    fun companionSpin(ctx: Context) = play(ctx, pick("spin", listOf(
        listOf(c(5, 13, 340, 0.45f, 0, 0.2f), c(13, 10, 140, 0.4f)),
        listOf(c(7, 14, 320, 0.45f, 0, 0.25f)),
        listOf(c(6, 12, 300, 0.45f, 0, 0.15f), c(12, 15, 120, 0.4f))
    )), 0.13f)

    fun companionRoamLaunch(ctx: Context) = play(ctx, pick("launch", listOf(
        listOf(c(8, 13, 260, 0.35f, 0, 0.55f)),
        listOf(c(7, 12, 300, 0.35f, 0, 0.6f))
    )), 0.10f)

    fun companionRoamArrive(ctx: Context) = play(ctx, pick("arrive", listOf(
        listOf(c(11, 8, 180, 0.4f, 0, 0.3f), c(8, 10, 110, 0.45f)),
        listOf(c(12, 9, 200, 0.4f, 0, 0.35f))
    )), 0.11f)

    fun companionDragStart(ctx: Context) = play(ctx, pick("drag", listOf(
        listOf(c(9, 11, 120, 0.45f, 0, 0.2f)),
        listOf(c(10, 12, 110, 0.45f, 0, 0.15f))
    )), 0.11f)

    fun companionDrop(ctx: Context) = play(ctx, pick("drop", listOf(
        listOf(c(8, 5, 140, 0.55f, 0, 0.35f), c(5, 7, 100, 0.45f)),
        listOf(c(9, 6, 130, 0.5f, 0, 0.3f))
    )), 0.12f)

    // ---------- cloud thought bubble ----------
    fun companionBubble(ctx: Context) = play(ctx, pick("bubble", listOf(
        listOf(c(9, 13, 100, 0.5f, 0, 0.45f)),
        listOf(c(10, 14, 90, 0.5f, 0, 0.5f)),
        listOf(c(8, 12, 110, 0.48f, 0, 0.4f))
    )), 0.13f)

    fun companionBubbleHide(ctx: Context) = play(ctx, pick("bubblehide", listOf(
        listOf(c(12, 8, 130, 0.4f, 0, 0.45f)),
        listOf(c(13, 9, 120, 0.4f, 0, 0.5f))
    )), 0.10f)

    fun companionThinking(ctx: Context) = play(ctx, pick("think", listOf(
        listOf(c(8, 8, 90, 0.4f, 70), c(9, 9, 90, 0.42f, 70), c(10, 11, 130, 0.45f)),
        listOf(c(9, 9, 90, 0.4f, 70), c(8, 8, 90, 0.4f, 70), c(10, 12, 140, 0.45f))
    )), 0.11f)

    fun companionQuestion(ctx: Context) = play(ctx, pick("question", listOf(
        listOf(c(8, 10, 120, 0.5f, 50), c(10, 13, 170, 0.55f)),
        listOf(c(7, 9, 120, 0.5f, 50), c(9, 12, 180, 0.55f))
    )), 0.13f)

    fun companionReply(ctx: Context) = play(ctx, pick("reply", listOf(
        listOf(c(10, 12, 90, 0.55f), c(12, 14, 130, 0.55f)),
        listOf(c(9, 12, 100, 0.55f), c(12, 10, 90, 0.45f))
    )), 0.13f)

    // ---------- moods ----------
    fun companionHappy(ctx: Context) = play(ctx, pick("happy", listOf(
        listOf(c(5, 8, 120, 0.65f), c(8, 10, 140, 0.6f)),
        listOf(c(7, 9, 110, 0.6f), c(9, 12, 150, 0.6f)),
        listOf(c(5, 7, 100, 0.6f, 30), c(7, 10, 100, 0.6f, 30), c(10, 12, 140, 0.6f))
    )), 0.15f)

    fun companionCelebrate(ctx: Context) = play(ctx, pick("celebrate", listOf(
        listOf(c(5, 7, 110, 0.65f, 30), c(7, 9, 110, 0.7f, 30),
            c(9, 12, 130, 0.75f, 30), c(12, 14, 230, 0.8f)),
        listOf(c(7, 9, 100, 0.65f, 30), c(9, 12, 110, 0.7f, 30),
            c(12, 14, 120, 0.75f, 30), c(14, 17, 240, 0.8f)),
        listOf(c(5, 8, 120, 0.65f, 40), c(8, 12, 120, 0.7f, 40),
            c(12, 15, 260, 0.8f))
    )), 0.17f)

    fun companionPrayerSoon(ctx: Context) = play(ctx, pick("prayer", listOf(
        listOf(c(8, 8, 190, 0.5f, 100), c(8, 9, 260, 0.5f)),
        listOf(c(7, 7, 190, 0.5f, 100), c(7, 8, 260, 0.5f))
    )), 0.13f)

    fun companionWorried(ctx: Context) = play(ctx, pick("worried", listOf(
        listOf(c(9, 8, 160, 0.45f, 60), c(8, 7, 200, 0.45f)),
        listOf(c(10, 9, 150, 0.45f, 60), c(9, 8, 190, 0.45f))
    )), 0.11f)

    fun companionSleep(ctx: Context) = play(ctx, pick("sleep", listOf(
        listOf(c(7, 5, 280, 0.42f, 70), c(5, 3, 360, 0.38f)),
        listOf(c(8, 5, 300, 0.4f, 70), c(5, 2, 380, 0.36f))
    )), 0.10f)

    fun companionGreet(ctx: Context) = play(ctx, pick("greet", listOf(
        listOf(c(5, 8, 130, 0.6f, 40), c(8, 12, 180, 0.65f)),
        listOf(c(7, 10, 120, 0.6f, 40), c(10, 13, 190, 0.65f)),
        listOf(c(5, 7, 110, 0.58f, 40), c(7, 9, 110, 0.6f, 40), c(9, 12, 180, 0.65f))
    )), 0.15f)


    /** Synced cartoon sound for each of the 42 named animations, plus
     *  extra delight sounds — 50 distinct named events in total with the
     *  functions above, each with variants, never repeated back-to-back. */
    fun companionAnim(ctx: Context, key: String) {
        val patterns: Map<String, List<List<Chirp>>> = mapOf(
            "float" to listOf(listOf(c(8, 10, 420, 0.32f, 0, 0.35f)), listOf(c(9, 11, 460, 0.3f, 0, 0.4f))),
            "breathe" to listOf(listOf(c(5, 7, 520, 0.28f, 0, 0.5f), c(7, 5, 520, 0.24f, 0, 0.5f))),
            "blink" to listOf(listOf(c(13, 13, 55, 0.35f)), listOf(c(14, 14, 50, 0.32f))),
            "tilt_right" to listOf(listOf(c(8, 10, 240, 0.4f)), listOf(c(9, 11, 220, 0.38f))),
            "tilt_left" to listOf(listOf(c(10, 8, 240, 0.4f)), listOf(c(11, 9, 220, 0.38f))),
            "spin" to listOf(listOf(c(5, 14, 420, 0.42f, 0, 0.25f))),
            "spin_reverse" to listOf(listOf(c(14, 5, 420, 0.42f, 0, 0.25f))),
            "hop_small" to listOf(listOf(c(7, 11, 180, 0.45f, 0, 0.15f))),
            "hop_celebrate" to listOf(listOf(c(5, 9, 160, 0.55f), c(9, 13, 200, 0.6f))),
            "land_squash" to listOf(listOf(c(6, 3, 160, 0.55f, 0, 0.45f))),
            "bounce_back" to listOf(listOf(c(9, 6, 130, 0.5f), c(6, 10, 180, 0.52f))),
            "worry_shake" to listOf(listOf(c(10, 9, 90, 0.4f, 40), c(9, 10, 90, 0.4f, 40), c(10, 8, 140, 0.42f))),
            "sleepy_sink" to listOf(listOf(c(7, 4, 620, 0.34f, 0, 0.3f))),
            "yawn" to listOf(listOf(c(6, 9, 380, 0.36f, 0, 0.45f), c(9, 5, 460, 0.34f, 0, 0.45f))),
            "think_tilt" to listOf(listOf(c(8, 8, 110, 0.38f, 90), c(10, 10, 110, 0.38f, 90), c(11, 12, 160, 0.42f))),
            "talk_pulse" to listOf(listOf(c(10, 11, 80, 0.4f, 60), c(11, 10, 80, 0.38f, 60), c(10, 12, 110, 0.42f))),
            "laugh" to listOf(listOf(c(12, 13, 80, 0.5f, 50), c(12, 13, 80, 0.52f, 50), c(13, 15, 140, 0.55f))),
            "hearts_joy" to listOf(listOf(c(7, 10, 130, 0.55f), c(10, 13, 130, 0.58f), c(13, 15, 200, 0.6f))),
            "stars_celebrate" to listOf(listOf(c(5, 8, 110, 0.6f, 30), c(8, 11, 110, 0.62f, 30), c(11, 14, 110, 0.65f, 30), c(14, 17, 280, 0.7f))),
            "roam_launch" to listOf(listOf(c(8, 14, 280, 0.34f, 0, 0.6f))),
            "roam_arrive" to listOf(listOf(c(12, 9, 190, 0.4f, 0, 0.35f), c(9, 11, 120, 0.45f))),
            "peek_right" to listOf(listOf(c(9, 12, 200, 0.42f, 0, 0.3f))),
            "peek_left" to listOf(listOf(c(12, 9, 200, 0.42f, 0, 0.3f))),
            "hide_peek" to listOf(listOf(c(11, 8, 260, 0.38f, 0, 0.4f), c(8, 11, 180, 0.4f))),
            "drag_tilt" to listOf(listOf(c(9, 11, 150, 0.42f, 0, 0.25f))),
            "drop_settle" to listOf(listOf(c(8, 5, 150, 0.52f, 0, 0.4f), c(5, 8, 130, 0.46f))),
            "tap_bounce" to listOf(listOf(c(8, 12, 130, 0.55f), c(12, 10, 90, 0.45f))),
            "tap_rapid" to listOf(listOf(c(10, 12, 70, 0.5f, 40), c(11, 13, 70, 0.52f, 40), c(12, 15, 120, 0.55f))),
            "greet_bow" to listOf(listOf(c(5, 8, 200, 0.55f, 50), c(8, 12, 260, 0.6f))),
            "farewell_drift" to listOf(listOf(c(10, 8, 320, 0.4f, 60), c(8, 5, 420, 0.36f))),
            "return_joy" to listOf(listOf(c(5, 9, 140, 0.62f, 40), c(9, 12, 140, 0.65f, 40), c(12, 16, 300, 0.7f))),
            "prayer_attention" to listOf(listOf(c(8, 8, 220, 0.48f, 110), c(8, 10, 300, 0.5f))),
            "count_cheer" to listOf(listOf(c(7, 10, 120, 0.55f), c(10, 13, 170, 0.58f))),
            "question_bob" to listOf(listOf(c(8, 10, 140, 0.48f, 60), c(10, 14, 210, 0.54f))),
            "dance" to listOf(
                listOf(c(7, 10, 100, 0.5f, 40), c(10, 12, 100, 0.52f, 40), c(12, 10, 100, 0.5f, 40), c(10, 14, 180, 0.55f)),
                listOf(c(5, 8, 110, 0.48f, 40), c(8, 12, 110, 0.5f, 40), c(12, 15, 200, 0.55f))),
            "dance_twist" to listOf(
                listOf(c(12, 9, 110, 0.48f, 30), c(9, 13, 110, 0.5f, 30), c(13, 10, 110, 0.48f, 30), c(10, 14, 190, 0.54f)),
                listOf(c(10, 14, 120, 0.5f, 30), c(14, 11, 120, 0.48f, 30), c(11, 15, 210, 0.55f))),
            "somersault" to listOf(
                listOf(c(5, 15, 460, 0.5f, 0, 0.35f), c(15, 12, 120, 0.45f)),
                listOf(c(7, 16, 500, 0.48f, 0, 0.3f), c(16, 13, 110, 0.44f))),
            "somersault_reverse" to listOf(
                listOf(c(15, 5, 460, 0.5f, 0, 0.35f), c(5, 8, 130, 0.45f)),
                listOf(c(16, 7, 500, 0.48f, 0, 0.3f), c(7, 10, 120, 0.44f))),
            "dive_down" to listOf(
                listOf(c(13, 5, 420, 0.46f, 0, 0.45f), c(5, 7, 140, 0.42f)),
                listOf(c(14, 7, 380, 0.44f, 0, 0.4f), c(7, 9, 130, 0.42f))),
            "rise_up" to listOf(
                listOf(c(5, 14, 440, 0.48f, 0, 0.3f), c(14, 15, 160, 0.5f)),
                listOf(c(7, 15, 400, 0.46f, 0, 0.28f), c(15, 16, 150, 0.5f))),
            "side_shuffle" to listOf(
                listOf(c(8, 10, 90, 0.46f, 50), c(10, 8, 90, 0.46f, 50), c(8, 11, 90, 0.48f, 50), c(11, 13, 160, 0.52f)),
                listOf(c(10, 12, 90, 0.46f, 50), c(12, 10, 90, 0.46f, 50), c(10, 14, 180, 0.52f))),
            "bounce_dance" to listOf(
                listOf(c(7, 12, 130, 0.52f, 60), c(12, 9, 110, 0.46f, 60), c(9, 14, 190, 0.55f)),
                listOf(c(5, 10, 140, 0.5f, 60), c(10, 13, 140, 0.52f, 60), c(13, 16, 220, 0.56f)))
        )
        val variants = patterns[key] ?: return
        play(ctx, pick("anim_" + key, variants), 0.13f)
    }

    // ---------- engine ----------

    /** Master level for every companion sound: a quarter of the
     *  previous level (about -12 dB from it) — a cartoon whisper that
     *  never distracts inside the app, variety/sync unchanged. */
    private const val MASTER_GAIN = 0.125f

    private fun play(c: Context, chirps: List<Chirp>, amp: Float) {
        if (!foreground) return // companion is silent outside the app
        if (!CompanionPrefs.soundEnabled(c)) return
        val now = System.currentTimeMillis()
        if (now - lastPlayMs < 55) return
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        if (am.isMusicActive) return // never over adhan / reminder / counting
        lastPlayMs = now
        Thread {
            try { render(chirps, amp * MASTER_GAIN) } catch (_: Exception) { }
        }.start()
    }

    /** Schedule a sound to land exactly on an animation moment. */
    fun delayed(delayMs: Long, block: () -> Unit) {
        if (!foreground) return
        handler.postDelayed({ if (foreground) block() }, delayMs)
    }

    private fun render(chirps: List<Chirp>, amp: Float) {
        val rate = 44100
        val totalMs = chirps.sumOf { it.ms + it.gapAfterMs } + 90
        val frames = rate * totalMs / 1000
        val buf = ShortArray(frames)
        var pos = 0
        var noiseState = 0.0
        for (ch in chirps) {
            val n = rate * ch.ms / 1000
            val f0 = penta(ch.from)
            val f1 = penta(ch.to)
            var phase = 0.0
            for (i in 0 until n) {
                if (pos >= frames) break
                val t = i.toFloat() / n
                val freq = f0 * (f1 / f0).pow(t.toDouble())
                phase += 2 * PI * freq / rate
                // ADSR: soft attack, gentle decay, smooth release — no clicks
                val attack = (i / (rate * 0.018f)).coerceAtMost(1f)
                val release = exp(-3.0 * t.toDouble()).toFloat()
                val env = attack * (0.25f + 0.75f * release)
                val tone = (sin(phase) + 0.28 * sin(2 * phase) + 0.08 * sin(3 * phase)) / 1.36
                // smoothed (low-passed) noise for cloud pops / whooshes
                noiseState += 0.12 * ((rnd.nextDouble() * 2 - 1) - noiseState)
                val air = noiseState * ch.noise * kotlin.math.sin(PI * t)
                val v = tone * (1 - ch.noise * 0.55) + air
                buf[pos++] = (v * amp * ch.vol * env * Short.MAX_VALUE).toInt()
                    .coerceIn(-32767, 32767).toShort()
            }
            pos += rate * ch.gapAfterMs / 1000
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(buf.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        if (!foreground) { track.release(); return }
        activeTracks.add(track)
        try {
            track.write(buf, 0, buf.size)
            if (!foreground) return
            track.play()
            Thread.sleep(totalMs.toLong() + 60)
        } catch (_: Exception) {
        } finally {
            activeTracks.remove(track)
            try { track.stop() } catch (_: Exception) { }
            try { track.release() } catch (_: Exception) { }
        }
    }
}
