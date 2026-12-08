package com.bestyohman.adplayer

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * "Line up with the TV": the phone listens to the TV for a few seconds (its own sound off) and finds how late the
 * TV's sound reaches the room, by comparing what it heard with the same stretch of the sound from the PC. The TV
 * then plays that much ahead when playing together (the PC keeps it, by the TV's name).
 *
 * What's compared is how loud the sound is from one hundredth of a second to the next (its rises), not the sound
 * itself - a room's echo and the phone's microphone change the sound but not when it gets louder.
 */
object LineUp {
    const val RATE = 16000
    private const val LISTEN_S = 10
    private const val FRAME = RATE / 100          // 10 ms
    const val SPAN_S = 4.0                        // how far either way it looks (seconds)

    /** What was heard, when its first sample was heard (the phone's clock), and how that was known (for the PC's log). */
    class Heard(val pcm: ShortArray, val monoAt0: Double, val how: String)

    /** Records the microphone: the sound, and when (on the phone's monotonic clock, seconds) its first sample was heard. */
    @SuppressLint("MissingPermission")
    fun listen(mono: () -> Double): Heard? {
        val src = if (Build.VERSION.SDK_INT >= 24) MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.VOICE_RECOGNITION
        val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = try {
            AudioRecord(src, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(minBuf, RATE / 2))
                .let { if (it.state != AudioRecord.STATE_INITIALIZED) { it.release(); AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(minBuf, RATE / 2)) } else it }
        } catch (e: Exception) { return null }
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return null }
        val total = RATE * LISTEN_S
        val buf = ShortArray(total)
        var n = 0
        var stamp: Pair<Long, Long>? = null
        var stampRead = 0                // how much had been read when the microphone's timestamp was taken
        // (the two clocks: System.nanoTime is what the microphone's timestamps use; mono() is the room's)
        val monoMinusNano = mono() - System.nanoTime() / 1e9
        // When sample 0 was heard, from reading: a sample can't be read before it is heard, so it was at most
        // (when a read ended) - (samples read so far); the closest of those bounds is a few milliseconds out at most.
        var readNano0 = Long.MAX_VALUE
        try {
            rec.startRecording()
            val ts = AudioTimestamp()
            while (n < total) {
                val r = rec.read(buf, n, min(FRAME * 10, total - n))
                if (r <= 0) break
                n += r
                readNano0 = min(readNano0, System.nanoTime() - (n * 1e9 / RATE).toLong())
                if (stamp == null && n > RATE / 4 && Build.VERSION.SDK_INT >= 24 &&
                    rec.getTimestamp(ts, AudioTimestamp.TIMEBASE_MONOTONIC) == AudioRecord.SUCCESS && ts.nanoTime > 0) {
                    stamp = ts.framePosition to ts.nanoTime; stampRead = n
                }
            }
        } catch (e: Exception) {
            return null
        } finally {
            try { rec.stop() } catch (e: Exception) { }
            rec.release()
        }
        if (n < total * 9 / 10) return null
        // When sample 0 was heard: the microphone's own timestamp is the most exact, but some phones count its
        // samples from somewhere else (when the microphone was opened, say) - it's used only when it agrees with reading.
        val stampNano0 = stamp?.let { it.second - (it.first * 1e9 / RATE).toLong() }
        val gap = stampNano0?.let { (it - readNano0) / 1e9 }
        val useStamp = gap != null && gap in -0.08..0.02 && stamp!!.first >= stampRead - FRAME
        val nano0 = if (useStamp) stampNano0!! else readNano0
        val how = when {
            stamp == null -> "read clock (no microphone timestamp)"
            useStamp -> String.format(java.util.Locale.US, "microphone timestamp (%.0f ms from the read clock)", gap!! * 1000)
            else -> String.format(java.util.Locale.US, "read clock (the microphone timestamp was %.2f s off, at sample %d of %d read)", gap!!, stamp.first, stampRead)
        }
        return Heard(buf.copyOf(n), nano0 / 1e9 + monoMinusNano, how)
    }

    /** The sound's rises, every 10 ms. */
    fun rises(pcm: ShortArray, len: Int = pcm.size): DoubleArray {
        val frames = len / FRAME
        val e = DoubleArray(frames)
        for (f in 0 until frames) {
            var s = 0.0
            for (i in f * FRAME until (f + 1) * FRAME) { val x = pcm[i].toDouble(); s += x * x }
            e[f] = ln(1.0 + s / FRAME)
        }
        val out = DoubleArray(frames)
        for (f in 1 until frames) out[f] = max(0.0, e[f] - e[f - 1])
        return out
    }

    fun bytesToPcm(b: ByteArray): ShortArray {
        val s = ShortArray(b.size / 2)
        for (i in s.indices) s[i] = ((b[2 * i].toInt() and 0xff) or (b[2 * i + 1].toInt() shl 8)).toShort()
        return s
    }

    class Found(val lateS: Double, val score: Double, val margin: Double) {
        val clear get() = score >= 0.2 && margin >= 0.06
        override fun toString() = String.format(java.util.Locale.US, "%.2f s (match %.2f, next best %.2f lower)", lateS, score, margin)
    }

    class Result(val lateS: Double?, val why: String, val detail: String)

    /** The whole of what was heard, then each half on its own: kept only when it's a clear match and the halves agree. */
    fun measure(heard: ShortArray, ref: ShortArray, p0: Double, refStart: Double): Result {
        val h = rises(heard); val r = rises(ref)
        val half = h.size / 2
        val all = find(h, r, p0, refStart)
        val a = find(h.copyOfRange(0, half), r, p0, refStart)
        val b = find(h.copyOfRange(half, h.size), r, p0 + half / 100.0, refStart)
        val detail = "whole: ${all ?: "none"}; first half: ${a ?: "none"}; second half: ${b ?: "none"}"
        if (all == null || !all.clear) return Result(null, "unclear", detail)
        if (a == null || b == null || abs(a.lateS - all.lateS) > 0.06 || abs(b.lateS - all.lateS) > 0.06) return Result(null, "halves", detail)
        return Result(all.lateS, "", detail)
    }

    /**
     * How late the TV is (seconds; negative = early). `heard` starts at room position p0; `ref` (the PC's sound) starts at
     * refStart. A lag L means what the microphone heard at room position p is the sound of p - L.
     */
    fun find(heard: DoubleArray, ref: DoubleArray, p0: Double, refStart: Double): Found? {
        val base = Math.round((p0 - refStart) * 100).toInt()      // ref frame of heard frame 0, with no lag
        val span = (SPAN_S * 100).toInt()
        val scores = DoubleArray(2 * span + 1) { Double.NaN }
        for (lf in -span..span) {
            // pearson of heard[i] and ref[base + i - lf] over the frames both have
            var sx = 0.0; var sy = 0.0; var sxx = 0.0; var syy = 0.0; var sxy = 0.0; var k = 0
            for (i in heard.indices) {
                val j = base + i - lf
                if (j < 0 || j >= ref.size) continue
                val x = heard[i]; val y = ref[j]
                sx += x; sy += y; sxx += x * x; syy += y * y; sxy += x * y; k++
            }
            if (k < 200) continue
            val cov = sxy - sx * sy / k
            val vx = sxx - sx * sx / k; val vy = syy - sy * sy / k
            if (vx <= 0 || vy <= 0) continue
            scores[lf + span] = cov / sqrt(vx * vy)
        }
        var best = -1
        for (i in scores.indices) if (!scores[i].isNaN() && (best < 0 || scores[i] > scores[best])) best = i
        if (best < 0) return null
        // how much it stands out from the best match elsewhere (more than 0.1 s away)
        var second = 0.0
        for (i in scores.indices) if (!scores[i].isNaN() && abs(i - best) > 10) second = max(second, scores[i])
        // a finer place between the frames
        var frac = 0.0
        if (best in 1 until scores.size - 1 && !scores[best - 1].isNaN() && !scores[best + 1].isNaN()) {
            val a = scores[best - 1]; val b = scores[best]; val c = scores[best + 1]
            val d = a - 2 * b + c
            if (d < 0) frac = (0.5 * (a - c) / d).coerceIn(-0.5, 0.5)
        }
        val lateS = (best - span + frac) / 100.0
        return Found(lateS, scores[best], scores[best] - second)
    }

    /** The phone's monotonic clock in seconds (the same as Engine's). */
    fun mono() = SystemClock.elapsedRealtime() / 1000.0
}
