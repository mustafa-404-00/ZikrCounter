package com.zikr.counter

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/**
 * Soft, programmatically generated sound effects (no files, no libraries,
 * no permissions, no network): gentle UI taps for icons/buttons/nav/chips/
 * switches, and companion sounds. Everything is short, quiet and sine-based
 * with a soft envelope so it never startles.
 *
 * Safety rules, always:
 * - respects the device ringer mode (silent / vibrate = no sound),
 * - never plays while other audio is active (adhan, voice reminder or
 *   counting sounds are never interrupted or talked over),
 * - UI sounds and companion sounds have separate on/off switches,
 *   both on by default at low volume.
 */
object Sfx {

    private const val FILE = "yaqeen_sfx"
    private var lastPlayMs = 0L

    fun uiEnabled(c: Context): Boolean =
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("ui_on", true)

    fun setUiEnabled(c: Context, v: Boolean) =
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("ui_on", v).apply()

    // ---------- UI sounds (icons, buttons, nav, chips, switches) ----------

    fun tap(c: Context) = play(c, uiEnabled(c), listOf(880.0 to 45), 0.10f)
    fun nav(c: Context) = play(c, uiEnabled(c), listOf(660.0 to 40, 880.0 to 55), 0.10f)
    fun chip(c: Context) = play(c, uiEnabled(c), listOf(990.0 to 40), 0.09f)
    fun switchOn(c: Context) = play(c, uiEnabled(c), listOf(740.0 to 40, 1100.0 to 60), 0.10f)
    fun switchOff(c: Context) = play(c, uiEnabled(c), listOf(1100.0 to 40, 740.0 to 60), 0.10f)
    fun slider(c: Context) = play(c, uiEnabled(c), listOf(770.0 to 35), 0.07f)

    // ---------- Companion sounds ----------

    fun companionBubble(c: Context) =
        play(c, CompanionPrefs.soundEnabled(c), listOf(1046.0 to 70, 1318.0 to 90), 0.13f)

    fun companionTap(c: Context) =
        play(c, CompanionPrefs.soundEnabled(c), listOf(784.0 to 55, 1046.0 to 75), 0.13f)

    fun companionHappy(c: Context) =
        play(c, CompanionPrefs.soundEnabled(c), listOf(784.0 to 70, 988.0 to 100), 0.14f)

    fun companionCelebrate(c: Context) = play(
        c, CompanionPrefs.soundEnabled(c),
        listOf(523.0 to 80, 659.0 to 80, 784.0 to 80, 1046.0 to 140), 0.15f
    )

    fun companionPrayerSoon(c: Context) =
        play(c, CompanionPrefs.soundEnabled(c), listOf(587.0 to 110, 587.0 to 130), 0.11f)

    fun companionSleep(c: Context) = play(
        c, CompanionPrefs.soundEnabled(c),
        listOf(659.0 to 120, 523.0 to 120, 392.0 to 180), 0.09f
    )

    // ---------- engine ----------

    private fun play(c: Context, enabled: Boolean, notes: List<Pair<Double, Int>>, amp: Float) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        if (now - lastPlayMs < 90) return // throttle rapid taps
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        // respect silent / vibrate
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        // never talk over the adhan, the voice reminder or counting sounds
        if (am.isMusicActive) return
        lastPlayMs = now
        Thread {
            try {
                render(notes, amp)
            } catch (_: Exception) {
                // sound effects must never crash the app
            }
        }.start()
    }

    private fun render(notes: List<Pair<Double, Int>>, amp: Float) {
        val rate = 44100
        val totalMs = notes.sumOf { it.second } + 30
        val frames = rate * totalMs / 1000
        val buf = ShortArray(frames)
        var pos = 0
        for ((freq, ms) in notes) {
            val n = rate * ms / 1000
            for (i in 0 until n) {
                if (pos >= frames) break
                // soft attack/release envelope per note
                val env = minOf(1f, i / (rate * 0.012f), (n - i) / (rate * 0.03f))
                val v = sin(2 * PI * freq * i / rate) * amp * env
                buf[pos++] = (v * Short.MAX_VALUE).toInt().toShort()
            }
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
