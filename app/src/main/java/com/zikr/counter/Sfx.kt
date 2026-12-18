package com.zikr.counter

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Companion-only sound effects, redesigned from scratch.
 *
 * Design (based on how successful companion/pet characters sound):
 * - short rising "chirp" blips for joy/tap (under half a second),
 * - slow falling tones for sleepy,
 * - a gentle two-note alert before prayer,
 * - a tiny round "pop" when the thought bubble appears,
 * - a sparkle jingle for celebration.
 * Every pitch lives on one C-major pentatonic scale so sounds never clash,
 * each note glides in frequency, carries a soft harmonic, and is shaped by
 * a smooth ADSR envelope (no clicks). Small random variations keep repeats
 * from getting boring. Generated programmatically: no files, no libraries,
 * no permissions, no network. UI/icon sounds were removed at the user's
 * request — the app interface itself is silent again.
 *
 * Safety: respects silent/vibrate, never plays over other audio (adhan,
 * voice reminder, counting sounds), low volume, companion switch in
 * Settings controls it.
 */
object Sfx {

    private var lastPlayMs = 0L
    private val rnd = Random(System.nanoTime())

    // C major pentatonic: C D E G A across octaves (Hz)
    private fun penta(step: Int): Double {
        val base = doubleArrayOf(261.63, 293.66, 329.63, 392.0, 440.0)
        val oct = Math.floorDiv(step, 5)
        val idx = Math.floorMod(step, 5)
        return base[idx] * 2.0.pow(oct.toDouble())
    }

    /** One chirp: glide from step a to step b over ms, at relative volume. */
    private data class Chirp(val from: Int, val to: Int, val ms: Int, val vol: Float, val gapAfterMs: Int = 0)

    private fun vary(steps: List<Chirp>): List<Chirp> {
        // tiny pitch/length variation so the same sound never feels canned
        val shift = if (rnd.nextFloat() < 0.35f) 1 else 0
        return steps.map {
            it.copy(
                from = it.from + shift, to = it.to + shift,
                ms = (it.ms * (0.92f + rnd.nextFloat() * 0.16f)).toInt()
            )
        }
    }

    fun companionBubble(c: Context) = play(c, vary(listOf(
        Chirp(9, 12, 90, 0.55f)               // round pop, rising
    )), 0.16f)

    fun companionTap(c: Context) = play(c, vary(listOf(
        Chirp(7, 10, 110, 0.7f),               // bouncy chirp
        Chirp(10, 12, 90, 0.5f)
    )), 0.17f)

    fun companionHappy(c: Context) = play(c, vary(listOf(
        Chirp(5, 8, 120, 0.7f),
        Chirp(8, 10, 140, 0.65f)
    )), 0.17f)

    fun companionCelebrate(c: Context) = play(c, vary(listOf(
        Chirp(5, 7, 110, 0.65f, 30),
        Chirp(7, 9, 110, 0.7f, 30),
        Chirp(9, 12, 130, 0.75f, 30),
        Chirp(12, 14, 220, 0.8f)               // sparkle landing
    )), 0.18f)

    fun companionPrayerSoon(c: Context) = play(c, vary(listOf(
        Chirp(8, 8, 180, 0.5f, 90),            // gentle two-note alert
        Chirp(8, 9, 240, 0.5f)
    )), 0.14f)

    fun companionSleep(c: Context) = play(c, vary(listOf(
        Chirp(7, 5, 260, 0.45f, 60),           // slow falling tones
        Chirp(5, 3, 340, 0.4f)
    )), 0.12f)

    fun companionSpin(c: Context) = play(c, vary(listOf(
        Chirp(5, 12, 300, 0.45f)               // playful whoop for the spin
    )), 0.13f)

    // ---------- engine ----------

    private fun play(c: Context, chirps: List<Chirp>, amp: Float) {
        if (!CompanionPrefs.soundEnabled(c)) return
        val now = System.currentTimeMillis()
        if (now - lastPlayMs < 160) return
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        if (am.isMusicActive) return // never over adhan / reminder / counting
        lastPlayMs = now
        Thread {
            try { render(chirps, amp) } catch (_: Exception) { }
        }.start()
    }

    private fun render(chirps: List<Chirp>, amp: Float) {
        val rate = 44100
        val totalMs = chirps.sumOf { it.ms + it.gapAfterMs } + 80
        val frames = rate * totalMs / 1000
        val buf = ShortArray(frames)
        var pos = 0
        for (ch in chirps) {
            val n = rate * ch.ms / 1000
            val f0 = penta(ch.from)
            val f1 = penta(ch.to)
            var phase = 0.0
            for (i in 0 until n) {
                if (pos >= frames) break
                val t = i.toFloat() / n
                // exponential frequency glide (chirp)
                val freq = f0 * (f1 / f0).pow(t.toDouble())
                phase += 2 * PI * freq / rate
                // ADSR: soft attack, gentle decay, long smooth release
                val attack = (i / (rate * 0.018f)).coerceAtMost(1f)
                val release = exp(-3.2 * t.toDouble()).toFloat()
                val env = attack * (0.25f + 0.75f * release)
                // fundamental + soft harmonics for a round, warm tone
                val v = (sin(phase) + 0.28 * sin(2 * phase) + 0.08 * sin(3 * phase)) / 1.36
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
        track.write(buf, 0, buf.size)
        track.play()
        Thread.sleep(totalMs.toLong() + 60)
        track.stop()
        track.release()
    }
}
