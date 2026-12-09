package com.example.tubetint

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/** Tiny synthesized sound effects: no audio files, so nothing to license. */
object Sfx {
    enum class Kind { SELECT, POUR, INVALID, UNDO, COIN, WIN }

    private const val RATE = 22050
    private val tracks = HashMap<Kind, AudioTrack>()

    fun init() {
        if (tracks.isNotEmpty()) return
        try {
            tracks[Kind.SELECT] = build(note(660.0, 70))
            tracks[Kind.POUR] = build(seq(note(520.0, 70), note(700.0, 90)))
            tracks[Kind.INVALID] = build(note(180.0, 140))
            tracks[Kind.UNDO] = build(seq(note(420.0, 60), note(320.0, 80)))
            tracks[Kind.COIN] = build(seq(note(988.0, 70), note(1319.0, 120)))
            tracks[Kind.WIN] = build(
                seq(note(523.0, 120), note(659.0, 120), note(784.0, 120), note(1047.0, 260))
            )
        } catch (_: Throwable) {
            // Sound is optional; never crash the game because of it.
        }
    }

    fun play(kind: Kind) {
        if (!Prefs.soundOn) return
        val t = tracks[kind] ?: return
        try {
            t.stop()
            t.reloadStaticData()
            t.play()
        } catch (_: Throwable) {
        }
    }

    private fun note(freq: Double, ms: Int, gain: Double = 0.45): ShortArray {
        val n = RATE * ms / 1000
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val attack = minOf(1.0, i / (RATE * 0.005))
            val decay = Math.exp(-4.0 * i / n)
            val v = Math.sin(2.0 * Math.PI * freq * t) * attack * decay * gain
            out[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun seq(vararg parts: ShortArray): ShortArray {
        val out = ShortArray(parts.sumOf { it.size })
        var pos = 0
        for (p in parts) {
            System.arraycopy(p, 0, out, pos, p.size)
            pos += p.size
        }
        return out
    }

    private fun build(data: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(data.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(data, 0, data.size)
        return track
    }
}
