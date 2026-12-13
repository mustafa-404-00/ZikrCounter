package com.zikr.counter

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import java.io.File
import java.io.FileInputStream

object AdhanPlayer {

    private var mp: MediaPlayer? = null
    private var req: Any? = null

    var playing = false
        private set

    private fun attrs(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    @Suppress("DEPRECATION")
    private fun focus(c: Context) {
        val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= 26) {
            val r = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs())
                .build()
            req = r
            am.requestAudioFocus(r)
        } else {
            am.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    }

    @Suppress("DEPRECATION")
    private fun unfocus(c: Context) {
        val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= 26) {
            val r = req
            if (r is AudioFocusRequest) am.abandonAudioFocusRequest(r)
        } else {
            am.abandonAudioFocus(null)
        }
        req = null
    }

    fun stop(c: Context) {
        val m = mp
        mp = null
        if (m != null) {
            try {
                m.stop()
            } catch (e: Exception) {
            }
            m.release()
        }
        if (playing) unfocus(c)
        playing = false
    }

    fun play(c: Context, f: File?, vol: Float, done: () -> Unit) {
        val ctx = c.applicationContext
        stop(ctx)
        try {
            val m = MediaPlayer()
            if (f != null) {
                val fis = FileInputStream(f)
                m.setDataSource(fis.fd)
                fis.close()
            } else {
                m.setDataSource(ctx, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            }
            m.setAudioAttributes(attrs())
            m.setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK)
            m.setVolume(vol, vol)
            m.setOnCompletionListener {
                stop(ctx)
                done()
            }
            m.setOnErrorListener { _, _, _ ->
                stop(ctx)
                done()
                true
            }
            m.prepare()
            focus(ctx)
            mp = m
            playing = true
            m.start()
        } catch (e: Exception) {
            stop(ctx)
            if (f != null) play(ctx, null, vol, done) else done()
        }
    }
}
