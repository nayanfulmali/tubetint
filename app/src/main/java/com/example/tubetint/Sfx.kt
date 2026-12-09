package com.example.tubetint

import android.media.AudioAttributes
import android.media.AudioFormat
import android.content.Context
import android.media.AudioTrack
import android.media.SoundPool

/** Tiny synthesized sound effects: no audio files, so nothing to license. */
object Sfx {
    enum class Kind { SELECT, POUR, INVALID, UNDO, COIN, WIN }

    private const val RATE = 22050
    private val tracks = HashMap<Kind, AudioTrack>()

    // Optional recorded "wow" voice: drop a file named win_wow.mp3 (or .ogg/.wav) into res/raw/.
    // If the file is not there, nothing happens and the synthesized fanfare plays alone.
    private var pool: SoundPool? = null
    private var wowId = 0
    private var wowReady = false

    fun init() {
        if (tracks.isNotEmpty()) return
        try {
            tracks[Kind.SELECT] = build(note(660.0, 70))
            tracks[Kind.POUR] = build(seq(note(520.0, 70), note(700.0, 90)))
            tracks[Kind.INVALID] = build(note(180.0, 140))
            tracks[Kind.UNDO] = build(seq(note(420.0, 60), note(320.0, 80)))
            tracks[Kind.COIN] = build(seq(note(988.0, 70), note(1319.0, 120)))
            tracks[Kind.WIN] = build(fanfare())
        } catch (_: Throwable) {
            // Sound is optional; never crash the game because of it.
        }
    }

    fun initWow(context: Context) {
        try {
            val resId = context.resources.getIdentifier("win_wow", "raw", context.packageName)
            if (resId == 0) return
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val p = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attrs).build()
            p.setOnLoadCompleteListener { _, _, status -> wowReady = (status == 0) }
            wowId = p.load(context, resId, 1)
            pool = p
        } catch (_: Throwable) {
        }
    }

    fun playWow() {
        if (!Prefs.soundOn || !wowReady) return
        try {
            pool?.play(wowId, 1f, 1f, 1, 0, 1f)
        } catch (_: Throwable) {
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


    // ---- Level-complete "achievement" jingle ---------------------------------
    // Quick rising run -> "ta-da" hit -> big brass chord with a low boom -> harp sparkles -> hall echo.
    private fun addTone(
        buf: FloatArray, startSec: Double, freq: Double, durSec: Double,
        gain: Double, decay: Double, harmonics: DoubleArray, attackSec: Double
    ) {
        val start = (startSec * RATE).toInt()
        val n = (durSec * RATE).toInt()
        for (i in 0 until n) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / RATE
            val attack = minOf(1.0, t / attackSec)
            val env = attack * Math.exp(-decay * t)
            var sum = 0.0
            for (h in harmonics.indices) {
                val f = freq * (h + 1)
                if (f < RATE / 2.2) sum += harmonics[h] * Math.sin(2.0 * Math.PI * f * t)
            }
            buf[idx] += (sum * env * gain).toFloat()
        }
    }

    private fun addEcho(buf: FloatArray, delaySec: Double, gain: Double) {
        val d = (delaySec * RATE).toInt()
        for (i in buf.size - 1 downTo d) {
            buf[i] += buf[i - d] * gain.toFloat()
        }
    }

    private fun fanfare(): ShortArray {
        val buf = FloatArray((RATE * 3.0).toInt())
        val brass = doubleArrayOf(1.0, 0.6, 0.45, 0.3, 0.2, 0.12)
        val bell = doubleArrayOf(1.0, 0.25)
        val pure = doubleArrayOf(1.0)

        // rising pickup run: G4 C5 E5 G5
        addTone(buf, 0.00, 392.00, 0.20, 0.30, 6.0, brass, 0.008)
        addTone(buf, 0.09, 523.25, 0.20, 0.30, 6.0, brass, 0.008)
        addTone(buf, 0.18, 659.25, 0.20, 0.30, 6.0, brass, 0.008)
        addTone(buf, 0.27, 783.99, 0.20, 0.30, 6.0, brass, 0.008)
        // short "ta" hit
        for (f in doubleArrayOf(523.25, 659.25, 783.99)) {
            addTone(buf, 0.40, f, 0.14, 0.16, 12.0, brass, 0.006)
        }
        // big sustained "DAAA" chord
        val chord = doubleArrayOf(261.63, 329.63, 392.00, 523.25, 659.25, 783.99, 1046.50)
        for (f in chord) addTone(buf, 0.55, f, 1.7, 0.11, 1.5, brass, 0.025)
        // weight: low boom + bass note
        addTone(buf, 0.55, 65.41, 0.6, 0.38, 5.0, pure, 0.004)
        addTone(buf, 0.55, 130.81, 1.3, 0.22, 2.2, doubleArrayOf(1.0, 0.3), 0.01)
        // harp sparkle run
        val run = doubleArrayOf(1046.50, 1318.51, 1567.98, 2093.00, 2637.02, 3135.96, 4186.01)
        for (k in run.indices) addTone(buf, 0.62 + k * 0.055, run[k], 0.55, 0.10, 6.0, bell, 0.003)
        // twinkles
        val tw = doubleArrayOf(3135.96, 2637.02, 4186.01, 3135.96, 2093.00)
        for (k in tw.indices) addTone(buf, 1.15 + k * 0.17, tw[k], 0.35, 0.05, 8.0, pure, 0.003)
        // hall echo
        addEcho(buf, 0.11, 0.30)
        addEcho(buf, 0.23, 0.18)

        var peak = 0f
        for (v in buf) {
            val a = Math.abs(v)
            if (a > peak) peak = a
        }
        val scale = if (peak > 0.85f) 0.85f / peak else 1f
        val out = ShortArray(buf.size)
        for (i in buf.indices) out[i] = (buf[i] * scale * Short.MAX_VALUE).toInt().toShort()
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
