package com.bestyohman.adplayer

import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import kotlin.math.abs

/**
 * Where the sound really is, for keeping in step with the others.
 *
 * The player asks Android how far the sound has got (a timestamp) just after a start, and then only every 10 seconds;
 * in between it counts on from that one answer. The answer is often 0.2 s or more off - just after a start above all -
 * so the phone took itself to be behind (or ahead), played faster until the player's own place said it was level, and
 * by then what was heard had gone past the others. Here the same answer is asked for four times a second, and the
 * middle one of the last 4 seconds is taken. The player itself plays on as ever: only the place used for playing
 * together is put right, by [off].
 */
class SteadyTrack(attr: android.media.AudioAttributes, fmt: AudioFormat, size: Int, session: Int) :
    AudioTrack(attr, fmt, size, MODE_STREAM, session) {
    /** (when, how far the sound's own count is from the clock) - both in seconds */
    private val got = ArrayDeque<Pair<Double, Double>>()
    private val ts = AudioTimestamp()
    private var startNs = 0L
    private var given: Double? = null            // the answer the player counts on from now

    private fun lag(t: AudioTimestamp) = t.framePosition / sampleRate.toDouble() - t.nanoTime / 1e9

    @Synchronized private fun clear() { got.clear(); given = null; startNs = System.nanoTime() }
    override fun play() { clear(); super.play() }
    override fun pause() { super.pause(); clear() }
    override fun flush() { super.flush(); clear() }

    /** The player asks (rarely): answered as ever, and remembered. */
    override fun getTimestamp(timestamp: AudioTimestamp?): Boolean {
        val ok = super.getTimestamp(timestamp)
        if (ok && timestamp != null) synchronized(this) { if (timestamp.nanoTime >= startNs) given = lag(timestamp) }
        return ok
    }

    @Synchronized fun sample() {
        if (playState != PLAYSTATE_PLAYING) return
        if (!super.getTimestamp(ts) || ts.nanoTime < startNs || ts.framePosition <= 0) return
        val at = ts.nanoTime / 1e9
        if (got.isNotEmpty() && got.last().first >= at) return      // (the same answer again)
        got.addLast(at to lag(ts))
        while (got.size > 1 && at - got.first().first > 4.0) got.removeFirst()
    }

    /** Known well enough (2 seconds of answers, 5 or more)? */
    @Synchronized fun settled() = got.size >= 5 && got.last().first - got.first().first >= 2.0

    /** How far the sound is from where the player takes it to be (seconds; minus: further back). */
    @Synchronized fun off(): Double {
        val g = given ?: return 0.0
        if (got.size < 5 || got.last().first - got.first().first < 2.0) return 0.0
        val d = got.map { it.second }.sorted()[got.size / 2] - g
        return if (abs(d) > 1.5) 0.0 else d                          // (that far off isn't this: left alone)
    }
}

object SoundClock {
    @Volatile private var track: SteadyTrack? = null
    private var firstAt = 0L
    fun sample() { try { track?.sample() } catch (e: Exception) { } }
    fun off(): Double = try { track?.off() ?: 0.0 } catch (e: Exception) { 0.0 }

    /** The place can be gone by: read steadily for 2 seconds since the last start - or this phone doesn't give it
     *  (4 seconds after the start: gone on with what there is). */
    fun settled(playingMs: Long): Boolean = playingMs > 4000 || try { track?.settled() ?: true } catch (e: Exception) { true }

    /** The phone's own sound output, made as the player makes it - only that it can be asked where it is. */
    @OptIn(UnstableApi::class)
    val maker = object : DefaultAudioSink.AudioTrackProvider {
        override fun getAudioTrack(config: AudioSink.AudioTrackConfig, attr: AudioAttributes, session: Int): AudioTrack {
            if (config.offload || config.tunneling || !androidx.media3.common.util.Util.isEncodingLinearPcm(config.encoding))
                return DefaultAudioSink.AudioTrackProvider.DEFAULT.getAudioTrack(config, attr, session)
            return try {
                val f = AudioFormat.Builder().setSampleRate(config.sampleRate).setChannelMask(config.channelConfig).setEncoding(config.encoding).build()
                SteadyTrack(attr.audioAttributesV21.audioAttributes, f, config.bufferSize, session).also {
                    if (it.state != AudioTrack.STATE_INITIALIZED) { it.release(); throw IllegalStateException() }
                    track = it
                }
            } catch (e: Exception) {
                track = null
                DefaultAudioSink.AudioTrackProvider.DEFAULT.getAudioTrack(config, attr, session)
            }
        }
    }
}
