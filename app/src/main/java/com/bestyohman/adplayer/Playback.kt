package com.bestyohman.adplayer

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import kotlin.math.max
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import android.os.Bundle
import android.os.Handler
import android.os.Looper

/** Sound the phone has no decoder for: Dolby (AC-3, E-AC-3, Atmos, AC-4), DTS and TrueHD. */
val DOLBY_DTS = setOf(MimeTypes.AUDIO_AC3, MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC, MimeTypes.AUDIO_AC4, MimeTypes.AUDIO_DTS,
    MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_EXPRESS, MimeTypes.AUDIO_TRUEHD)

fun isTvDevice(ctx: Context): Boolean =
    ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) ||
        (ctx.getSystemService(android.app.UiModeManager::class.java)?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION)

/** The codecs this app plays itself with FFmpeg (sent to the PC, so it sends a book's own sound, not a stereo copy). */
@OptIn(UnstableApi::class)
fun ffmpegCodecs(): String =
    try { if (FfmpegLibrary.isAvailable()) "ac3,eac3,dts,truehd" else "" } catch (e: Throwable) { "" }

/**
 * Decoders. A phone (and the car through it) plays Dolby / DTS sound with FFmpeg, as 5.1 that Android mixes to stereo -
 * never through the phone's own Dolby decoder or by passing it on (that stopped with an error in Android Auto).
 * A TV passes it straight on to the soundbar when it takes it (Atmos stays Atmos), and decodes it with FFmpeg when not.
 */
@OptIn(UnstableApi::class)
class Renderers(ctx: Context, private val tv: Boolean) : DefaultRenderersFactory(ctx) {
    init {
        setExtensionRendererMode(EXTENSION_RENDERER_MODE_ON)
        setEnableDecoderFallback(true)
        if (!tv) setMediaCodecSelector { mime, secure, tunneling ->
            if (mime in DOLBY_DTS) emptyList() else MediaCodecSelector.DEFAULT.getDecoderInfos(mime, secure, tunneling)
        }
    }

    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink? =
        if (tv) super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)
        else DefaultAudioSink.Builder(context)
            .setAudioCapabilities(AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES)     // plain sound only: nothing passed on
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioTrackProvider(SoundClock.maker)          // (where the sound is, read steadily: playing together)
            .build()
}

/** The one player for everything this phone plays (AD audio, video, audiobooks). */
object PlayerHolder {
    lateinit var exo: ExoPlayer
    lateinit var session: SessionPlayer   // what the lock screen, headset, the car and the video's own controls talk to
    lateinit var app: Context
    var media: MediaLibrarySession? = null  // the session itself (its buttons change between books and the rest)

    @OptIn(UnstableApi::class)
    fun init(ctx: Context) {
        if (::exo.isInitialized) return
        app = ctx.applicationContext
        exo = ExoPlayer.Builder(app, Renderers(app, isTvDevice(app)))
            .setMediaSourceFactory(
                // files on the phone (downloads) and the PC's links (through OkHttp, with the sign-in) both work;
                // MP3s without an index can still jump straight to where she left off (not read from the start)
                DefaultMediaSourceFactory(
                    DefaultDataSource.Factory(app, OkHttpDataSource.Factory(Api.http)),
                    DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true).setConstantBitrateSeekingAlwaysEnabled(true)
                ).setLoadErrorHandlingPolicy(PatientPolicy())
            )
            .setSeekBackIncrementMs(30_000)
            .setSeekForwardIncrementMs(30_000)
            .setAudioAttributes(soundKind(false), true)
            .setHandleAudioBecomingNoisy(true)
            // keep the last minute that played, so going back a little (or evening out with the other phone)
            // doesn't load it again over the phone network
            // load well ahead (up to 10 minutes; video is held to about 64 MB), so a weak spot or a
            // switch between Wi-Fi and mobile data doesn't stop it
            // How much is held: up to about 40% of the app's memory (a film's own file can be 60+ Mbps). What already
            // played is kept only briefly - it counts against the same memory, and with a big file a long stretch of it
            // left nothing for what's coming (the player stalled). Going back further reads it again: at home from
            // the file itself that's quick.
            // (30 s ahead at least, up to 10 minutes; 15 s kept behind; never stops with under 4 s ready)
            .setLoadControl(KeepLoading((Runtime.getRuntime().maxMemory() * 0.4).toLong().coerceIn(48L shl 20, 200L shl 20).toInt()))
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        exo.addListener(Engine.playerListener)
        exo.addAnalyticsListener(NetStats)            // for Stats for nerds
        session = SessionPlayer(exo)
    }

    private fun soundKind(speech: Boolean) = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
        .setContentType(if (speech) C.AUDIO_CONTENT_TYPE_SPEECH else C.AUDIO_CONTENT_TYPE_MOVIE).build()

    /** Before anything is loaded: a book or the audio description is speech - when the car's navigation (or anything)
     *  speaks, it pauses and carries on after, instead of only getting quieter under it.
     *  Never while it plays: changing it empties the sound output, which cut the sound for a moment, and with Dolby
     *  passed on to a soundbar the rest of a half-sent piece was then counted wrongly (the place ran ahead). It was done
     *  by a once-a-second check, up to a second after a book had started. */
    fun soundFor(mode: Engine.Mode) {
        exo.setAudioAttributes(soundKind(mode == Engine.Mode.BOOK || mode == Engine.Mode.AUDIO), true)   // (the same again changes nothing)
    }
}

/** The player's loading rule, with one change: it never stops loading with less than 4 seconds ready to play (with
 *  the memory limit reached by what already played, it would otherwise wait for good). */
@OptIn(UnstableApi::class)
class KeepLoading(targetBytes: Int) : DefaultLoadControl(
    androidx.media3.exoplayer.upstream.DefaultAllocator(true, androidx.media3.common.C.DEFAULT_BUFFER_SEGMENT_SIZE),
    30_000, 600_000, 2_000, 5_000, targetBytes, false, 15_000, true
) {
    override fun shouldContinueLoading(parameters: androidx.media3.exoplayer.LoadControl.Parameters): Boolean =
        !nextPartWaits(parameters) && (super.shouldContinueLoading(parameters) || parameters.bufferedDurationUs < 4_000_000)

    /** A book's next part isn't read ahead from the PC while it's being fetched onto the phone (it came twice, both at
     *  once). With under 20 seconds left to play it is, so there's never a gap when the fetch isn't done in time.
     *  (Asked on the player's own thread: only what it hands over is looked at.) */
    private fun nextPartWaits(p: androidx.media3.exoplayer.LoadControl.Parameters): Boolean {
        if (p.bufferedDurationUs < 20_000_000) return false
        val i = p.timeline.getIndexOfPeriod(p.mediaPeriodId.periodUid)
        if (i < 0) return false
        val w = p.timeline.getPeriod(i, androidx.media3.common.Timeline.Period()).windowIndex
        if (w <= Engine.bkPlaying) return false
        val item = p.timeline.getWindow(w, androidx.media3.common.Timeline.Window()).mediaItem
        return item.mediaId.startsWith("part") && item.localConfiguration?.uri?.scheme != "file"
    }
}

/** What this phone or TV can play from a film's own file: its video decoders, the tallest picture, 10-bit HEVC, HDR. */
object DirectCaps {
    val form: Map<String, String> by lazy {
        val f = mutableMapOf("direct" to "1")
        try {
            val infos = android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder }
            fun has(mime: String) = infos.filter { i -> i.supportedTypes.any { it.equals(mime, true) } }
            val names = linkedMapOf("h264" to "video/avc", "hevc" to "video/hevc", "av1" to "video/av01", "vp9" to "video/x-vnd.on2.vp9",
                "mpeg2" to "video/mpeg2", "vc1" to "video/wvc1", "mpeg4" to "video/mp4v-es")
            f["vc"] = names.filter { has(it.value).isNotEmpty() }.keys.joinToString(",")
            var maxh = 1080
            for (mime in listOf("video/avc", "video/hevc")) for (i in has(mime)) {
                val h = try { i.getCapabilitiesForType(mime).videoCapabilities.supportedHeights.upper } catch (e: Exception) { 0 }
                if (h > maxh) maxh = h
            }
            f["maxh"] = maxh.coerceAtMost(4320).toString()
            val main10 = android.media.MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10
            if (has("video/hevc").any { i -> try { i.getCapabilitiesForType("video/hevc").profileLevels.any { it.profile == main10 } } catch (e: Exception) { false } }) f["hevc10"] = "1"
            val dm = PlayerHolder.app.getSystemService(Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager
            val hdr = dm.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.hdrCapabilities?.supportedHdrTypes
            if (hdr != null && hdr.isNotEmpty()) f["hdr"] = "1"
        } catch (e: Exception) { f["vc"] = "h264" }
        f
    }
}

/** When the connection drops, keep trying (every few seconds) instead of giving up; the phone carries on when it's back.
 *  Only "this isn't there any more" answers from the PC stop it (the app then asks the PC again). */
@OptIn(UnstableApi::class)
class PatientPolicy : DefaultLoadErrorHandlingPolicy(Int.MAX_VALUE) {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val e = loadErrorInfo.exception
        if (e is HttpDataSource.InvalidResponseCodeException && e.responseCode in listOf(401, 403, 404, 410)) return C.TIME_UNSET
        if (super.getRetryDelayMsFor(loadErrorInfo) == C.TIME_UNSET) return C.TIME_UNSET
        return minOf(1000L * loadErrorInfo.errorCount, 5000L)
    }
}

/** The car's (and lock screen's) extra buttons: 30 seconds back and forward, stop, and a bookmark (books only). */
object CarButtons {
    val back30 = SessionCommand("adp.back30", Bundle.EMPTY)
    val fwd30 = SessionCommand("adp.fwd30", Bundle.EMPTY)
    val bookmark = SessionCommand("adp.bookmark", Bundle.EMPTY)
    val stop = SessionCommand("adp.stop", Bundle.EMPTY)
    val all = listOf(back30, fwd30, stop, bookmark)

    @OptIn(UnstableApi::class)
    fun layout(book: Boolean): List<CommandButton> {
        val b = mutableListOf(
            CommandButton.Builder().setDisplayName("Back 30 seconds").setIconResId(R.drawable.ic_back30).setSessionCommand(back30).build(),
            CommandButton.Builder().setDisplayName("Forward 30 seconds").setIconResId(R.drawable.ic_fwd30).setSessionCommand(fwd30).build(),
            CommandButton.Builder().setDisplayName("Stop").setIconResId(R.drawable.ic_stop).setSessionCommand(stop).build()
        )
        if (book) b.add(CommandButton.Builder().setDisplayName("Add a bookmark").setIconResId(R.drawable.ic_bookmark_add).setSessionCommand(bookmark).build())
        return b
    }

    /** A button was pressed: true if it was one of these. */
    fun press(action: String): Boolean {
        when (action) {
            back30.customAction -> Engine.cmd("back30")
            fwd30.customAction -> Engine.cmd("fwd30")
            bookmark.customAction -> Engine.addBookmark()          // named by the PC: the chapter and the time
            stop.customAction -> Engine.cmd("stop")                // saves the place first, like the app's Stop
            else -> return false
        }
        return true
    }
}

/** Passes the phone's own buttons to the app first: playing together, next episode, chapters.
 *  For an audiobook with chapters, what the car and lock screen see is the chapter: the bar runs through the chapter
 *  (how long is left of it), the title says which chapter it is, and the line under it how far into the whole book. */
@OptIn(UnstableApi::class)
class SessionPlayer(p: Player) : ForwardingPlayer(p) {
    private data class Chap(val start: Double, val end: Double, val i: Int, val n: Int, val title: String)

    /** The chapter playing now, when an audiobook with chapters is. */
    private fun chap(): Chap? {
        if (Engine.mode != Engine.Mode.BOOK) return null
        val b = Engine.bk ?: return null
        if (!b.ready || b.chapters.isEmpty()) return null
        val i = Engine.chapterAt(Engine.bookPos()).coerceIn(0, b.chapters.size - 1)
        val c = b.chapters[i]
        val end = if (c.end > c.start) c.end else b.chapters.getOrNull(i + 1)?.start ?: b.duration
        return Chap(c.start, max(end, c.start + 1), i, b.chapters.size, c.title)
    }

    // (the silence while its audio gets ready: no length, no place - just its title)
    override fun getDuration(): Long = if (Engine.waiting != null) C.TIME_UNSET else chap()?.let { ((it.end - it.start) * 1000).toLong() } ?: super.getDuration()
    override fun getContentDuration(): Long = if (Engine.waiting != null) C.TIME_UNSET else chap()?.let { ((it.end - it.start) * 1000).toLong() } ?: super.getContentDuration()
    override fun getCurrentPosition(): Long = if (Engine.waiting != null) 0L else
        chap()?.let { ((Engine.bookPos() - it.start) * 1000).toLong().coerceIn(0, ((it.end - it.start) * 1000).toLong()) } ?: super.getCurrentPosition()
    override fun getContentPosition(): Long = currentPosition
    override fun getBufferedPosition(): Long {
        val c = chap() ?: return super.getBufferedPosition()
        val b = Engine.bk ?: return super.getBufferedPosition()
        val i = super.getCurrentMediaItemIndex().coerceIn(0, max(0, b.tracks.size - 1))
        val abs = (b.tracks.getOrNull(i)?.start ?: 0.0) + super.getBufferedPosition() / 1000.0
        return ((abs - c.start) * 1000).toLong().coerceIn(0, ((c.end - c.start) * 1000).toLong())
    }
    override fun getContentBufferedPosition(): Long = bufferedPosition

    override fun getMediaMetadata(): MediaMetadata {
        Engine.waiting?.let { return it }
        val base = super.getMediaMetadata()
        val c = chap() ?: return base
        val b = Engine.bk ?: return base
        // two lines in the car (Android Auto's player cuts the rest off): the book's name without its edition in
        // brackets; then the chapter's number, how far into the whole book, and its name last - so on a narrow screen
        // only the name is cut ("Chapter 5 of 30 · 1h 2m of 17h · An Excess of Phlegm"). The bar is the chapter's time.
        val chs = b.chapters
        val ch = chs.getOrNull(c.i)
        // (the PC sends names without the book's own "Chapter Five - "; a book downloaded before may still have it)
        val name = Regex("^(?i)(?:chapter|ch\\.?)\\s+[\\w-]+\\s*[-–—:]\\s*").replace(c.title.trim(), "").trim()
        val numbered = ch?.known != true || ch?.num != null
        val number = if (numbered) Engine.chShort(chs, c.i).ifEmpty { "Chapter ${c.i + 1} of ${c.n}" } else name
        val own = if (!numbered || Regex("^chapter\\s+\\d+$", RegexOption.IGNORE_CASE).matches(name)) "" else name
        val line = listOf(number, "${short(Engine.bookPos())} of ${short(b.duration)}", own).filter { it.isNotEmpty() }.joinToString(" · ")
        val title = carTitle(b.title)
        return base.buildUpon().setTitle(title).setDisplayTitle(title)
            .setArtist(line).setSubtitle(line).setAlbumTitle(b.title).setAlbumArtist(b.author).build()
    }

    /** The book's name for the car: without "(Full-Cast Edition) (Unabridged)" and the like at its end. */
    private fun carTitle(t: String): String {
        var s = t.trim()
        while (true) {
            val n = Regex("\\s*[(\\[][^()\\[\\]]*[)\\]]\\s*$").replace(s, "").trim()
            if (n == s || n.isEmpty()) return s
            s = n
        }
    }

    /** Short for a car screen: "2h 13m", "41m". */
    private fun short(sec: Double): String {
        val t = max(0, sec.toInt()); val h = t / 3600; val m = t % 3600 / 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    // the car's bar is the chapter: a place on it is a place in this chapter
    override fun seekTo(positionMs: Long) {
        val c = chap()
        if (c != null) { Engine.seekTo(c.start + positionMs / 1000.0); return }
        if (!Engine.onSeek(currentMediaItemIndex, positionMs)) super.seekTo(positionMs)
    }
    override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
        val c = chap()
        if (c != null && mediaItemIndex == super.getCurrentMediaItemIndex()) { Engine.seekTo(c.start + positionMs / 1000.0); return }
        if (!Engine.onSeek(mediaItemIndex, positionMs)) super.seekTo(mediaItemIndex, positionMs)
    }

    // the car and lock screen are told when the chapter (or the minute played) changes, so they show it
    // the listeners themselves, to tell them when the chapter changes (they get everything else from the player as usual)
    private val listeners = LinkedHashSet<Player.Listener>()
    override fun addListener(listener: Player.Listener) { synchronized(listeners) { listeners.add(listener) }; super.addListener(listener) }
    override fun removeListener(listener: Player.Listener) { synchronized(listeners) { listeners.remove(listener) }; super.removeListener(listener) }
    private val ticker = Handler(Looper.getMainLooper())
    private var lastKey = ""
    private var lastBook: Boolean? = null
    private val tick = object : Runnable {
        override fun run() {
            try {
                val c = chap()
                val key = if (c == null) "" else "${Engine.bk?.id}|${c.i}|${super@SessionPlayer.getCurrentMediaItemIndex()}|${(Engine.bookPos() / 60).toInt()}"
                if (key != lastKey) {
                    val chapterChanged = key.substringBeforeLast('|') != lastKey.substringBeforeLast('|')
                    lastKey = key
                    val mm = mediaMetadata
                    val ls = synchronized(listeners) { listeners.toList() }
                    ls.forEach { it.onMediaMetadataChanged(mm) }
                    if (chapterChanged) {
                        // the bar starts again for the new chapter
                        val idx = super@SessionPlayer.getCurrentMediaItemIndex()
                        val pos = currentPosition
                        val info = Player.PositionInfo(null, idx, null, null, idx, pos, pos, C.INDEX_UNSET, C.INDEX_UNSET)
                        ls.forEach { it.onPositionDiscontinuity(info, info, Player.DISCONTINUITY_REASON_INTERNAL) }
                    }
                }
                val book = Engine.mode == Engine.Mode.BOOK
                if (book != lastBook) { lastBook = book; PlayerHolder.media?.setCustomLayout(CarButtons.layout(book)) }
            } catch (e: Exception) { }
            ticker.postDelayed(this, 1000)
        }
    }
    init { ticker.postDelayed(tick, 1000) }

    override fun play() { if (!Engine.onTransport("play")) super.play() }
    override fun pause() { if (!Engine.onTransport("pause")) super.pause() }
    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (!Engine.onTransport(if (playWhenReady) "play" else "pause")) super.setPlayWhenReady(playWhenReady)
    }
    // a stop from outside the app (Hey Google, the headset, the car, the notification): the app's own Stop - the place
    // is saved, and playing together it stops as the app's Stop does
    override fun stop() { if (!Engine.onTransport("stop")) super.stop() }
    override fun seekBack() { if (!Engine.onTransport("back30")) super.seekBack() }
    override fun seekForward() { if (!Engine.onTransport("fwd30")) super.seekForward() }
    override fun seekToNext() { if (!Engine.onTransport("next")) super.seekToNext() }
    override fun seekToNextMediaItem() { if (!Engine.onTransport("next")) super.seekToNextMediaItem() }
    override fun seekToPrevious() { if (!Engine.onTransport("prev")) super.seekToPrevious() }
    override fun seekToPreviousMediaItem() { if (!Engine.onTransport("prev")) super.seekToPreviousMediaItem() }

    // the car already started it (see CarLibrary): don't load it a second time
    override fun setMediaItems(mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long) {
        if (!Engine.takeAdopt()) super.setMediaItems(mediaItems, startIndex, startPositionMs)
    }
    override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) {
        if (!Engine.takeAdopt()) super.setMediaItems(mediaItems, resetPosition)
    }
    override fun setMediaItems(mediaItems: MutableList<MediaItem>) {
        if (!Engine.takeAdopt()) super.setMediaItems(mediaItems)
    }

    override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon()
            .add(Player.COMMAND_SEEK_BACK).add(Player.COMMAND_SEEK_FORWARD)
            .add(Player.COMMAND_SEEK_TO_NEXT).add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS).add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            .build()

    override fun isCommandAvailable(command: Int): Boolean =
        command == Player.COMMAND_SEEK_BACK || command == Player.COMMAND_SEEK_FORWARD ||
            command == Player.COMMAND_SEEK_TO_NEXT || command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ||
            command == Player.COMMAND_SEEK_TO_PREVIOUS || command == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ||
            super.isCommandAvailable(command)
}

/** Keeps playing with the screen off, with the lock-screen and notification controls - and is what Android Auto uses. */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {
    private var mediaSession: MediaLibrarySession? = null

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        PlayerHolder.init(this)
        Offline.init(this)
        Downloads.init(this)
        Engine.startTicker()            // started from the car or a headset without the app: the place is still saved
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        mediaSession = MediaLibrarySession.Builder(this, PlayerHolder.session, CarLibrary()).setSessionActivity(open)
            .setCustomLayout(CarButtons.layout(Engine.mode == Engine.Mode.BOOK)).build()
        PlayerHolder.media = mediaSession
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        // playing together but paused (or waiting): it leaves, so it can't start later with no notification
        if (Engine.leaveIfIdle(p?.playWhenReady == true)) { stopSelf(); return }
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        PlayerHolder.media = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
