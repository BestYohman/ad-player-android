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
 * Where the sound is, for keeping in step with the others.
 *
 * The player asks Android how far the sound has got (a timestamp) just after a start, and then only every 10 seconds;
 * in between it counts on from that one answer. Android's answer changes by itself in the first seconds - on the phone
 * this was found on, by 0.28 s, at every start - though nothing is heard to change: the sound runs on as it was. Gone by,
 * the new answer made the phone play faster for some seconds and end up ahead of the others, when it had been right to
 * begin with (heard, again and again). So the sound is taken to run on as it started: here Android is asked four times a
 * second and the middle answer of the last 4 seconds taken, and what that differs by, once it has settled, is kept out
 * for as long as this start lasts ([hold]). What changes after that is a real change, and is followed.
 */
class SteadyTrack(attr: android.media.AudioAttributes, fmt: AudioFormat, size: Int, session: Int) :
    AudioTrack(attr, fmt, size, MODE_STREAM, session) {
    /** (when, how far the sound's own count is from the clock) - both in seconds */
    private val got = ArrayDeque<Pair<Double, Double>>()
    private val ts = AudioTimestamp()
    private var startNs = 0L
    private var given: Double? = null            // the answer the player counts on from now
    /** What Android's answer changed by itself after this start (kept out of it); null: not known yet. */
    @Volatile var hold: Double? = null

    private fun lag(t: AudioTimestamp) = t.framePosition / sampleRate.toDouble() - t.nanoTime / 1e9

    @Synchronized private fun clear() { got.clear(); given = null; hold = null; startNs = System.nanoTime() }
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

    /** Android's settled answer, less the one the player goes by (seconds); null: not settled. */
    @Synchronized fun raw(): Double? {
        val g = given ?: return null
        if (got.size < 5 || got.last().first - got.first().first < 2.0) return null
        val d = got.map { it.second }.sorted()[got.size / 2] - g
        return if (abs(d) > 1.5) null else d                         // (that far off isn't this: left alone)
    }
}

object SoundClock {
    @Volatile private var track: SteadyTrack? = null
    fun sample() { try { track?.sample() } catch (e: Exception) { } }
    fun raw(): Double? = try { track?.raw() } catch (e: Exception) { null }
    val decided: Boolean get() = track?.hold != null
    fun decide(h: Double) { track?.hold = h }
    /** What to add to the player's place (nothing until it's known how this start went). */
    fun off(): Double { val h = track?.hold ?: return 0.0; return (raw() ?: return 0.0) + h }

    /** Where the sound goes: "the speaker", "Bluetooth" ... (for the log). */
    fun route(): String = try {
        when (val k = track?.routedDevice?.type) {
            null -> "?"
            android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, 24 -> "the speaker"
            android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth"
            26, 27, 30 -> "Bluetooth LE"
            23 -> "hearing aids"
            android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES, android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET -> "a wire"
            android.media.AudioDeviceInfo.TYPE_USB_HEADSET, android.media.AudioDeviceInfo.TYPE_USB_DEVICE -> "USB"
            else -> "output $k"
        }
    } catch (e: Exception) { "?" }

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

/** After a start: [e] - how far from the room it started, by the player; [r] - what Android's answer has changed by since;
 *  [known] - what it changes by on this output (learnt from earlier starts; 0: not known). What to take off the answer
 *  from here on (0: nothing, it's gone by as it is). */
fun startHold(e: Double, r: Double, known: Double): Double {
    val changed = abs(r) >= 0.08
    // the change had come before the player asked (now and then): then it's in [e] - the start is timed to be in step,
    // so when leaving out the known change brings it nearer to the room, that is what it was
    val b = if (changed) r else if (known != 0.0 && abs(e - known) < abs(e)) known else return 0.0
    val began = if (changed) e else e - b
    return if (abs(began) <= 0.12) -(e + r) else -b     // started in step: that is in step; apart: by that much
}
