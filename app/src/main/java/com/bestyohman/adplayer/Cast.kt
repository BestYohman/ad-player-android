package com.bestyohman.adplayer

import android.content.Context
import android.net.Uri
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastDevice
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.HlsSegmentFormat
import com.google.android.gms.cast.HlsVideoSegmentFormat
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.images.WebImage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Google's Cast setup: Google's own player on the Cast device (no receiver of our own, nothing to register). */
class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions =
        CastOptions.Builder().setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID).build()

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}

/**
 * Google Cast: the Chromecasts and Google TVs on the network the phone is on (at home or away). The phone tells one
 * what to play; it fetches the stream from the PC itself, with links that need no sign-in. Everything here runs on
 * the main thread (Google's Cast code wants that).
 */
object Cast {
    private var ctx: CastContext? = null
    private var router: MediaRouter? = null
    private var selector: MediaRouteSelector? = null

    /** The Cast devices found: (route id, name). */
    var routes = listOf<Pair<String, String>>()
        private set
    var onChange: (() -> Unit)? = null
    var onStatus: (() -> Unit)? = null

    private val routerCb = object : MediaRouter.Callback() {
        override fun onRouteAdded(r: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
        override fun onRouteRemoved(r: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
        override fun onRouteChanged(r: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
    }

    private val clientCb = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() { onStatus?.invoke() }
    }

    private var hooked: RemoteMediaClient? = null

    /** On a phone or tablet with Google Play services (not on a TV: it is the screen itself). */
    fun init(c: Context) {
        if (ctx != null || isTvDevice(c)) return
        try {
            val cc = CastContext.getSharedInstance(c)
            val sel = cc.mergedSelector ?: return
            ctx = cc
            selector = sel
            router = MediaRouter.getInstance(c)
            cc.sessionManager.addSessionManagerListener(object : SessionManagerListener<CastSession> {
                override fun onSessionStarted(s: CastSession, id: String) { hook(); onStatus?.invoke() }
                override fun onSessionResumed(s: CastSession, wasSuspended: Boolean) { hook(); onStatus?.invoke() }
                override fun onSessionEnded(s: CastSession, error: Int) { hooked = null; onStatus?.invoke() }
                override fun onSessionStarting(s: CastSession) {}
                override fun onSessionStartFailed(s: CastSession, error: Int) { onStatus?.invoke() }
                override fun onSessionEnding(s: CastSession) {}
                override fun onSessionResuming(s: CastSession, id: String) {}
                override fun onSessionResumeFailed(s: CastSession, error: Int) {}
                override fun onSessionSuspended(s: CastSession, reason: Int) {}
            }, CastSession::class.java)
            hook()
        } catch (e: Throwable) {
            ctx = null       // no Google Play services here (or no Cast support): no Cast devices
        }
    }

    /** Looks for Cast devices while the app is on screen. */
    fun discover(on: Boolean) {
        val r = router ?: return
        val s = selector ?: return
        try {
            if (on) r.addCallback(s, routerCb, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY) else r.removeCallback(routerCb)
        } catch (e: Throwable) { }
        refresh()
    }

    private fun refresh() {
        val r = router ?: return
        val s = selector ?: return
        val now = r.routes.filter { !it.isDefault && it.isEnabled && it.matchesSelector(s) }.map { it.id to it.name.toString() }
        if (now != routes) { routes = now; onChange?.invoke() }
    }

    fun session(): CastSession? = try { ctx?.sessionManager?.currentCastSession } catch (e: Throwable) { null }
    fun client(): RemoteMediaClient? = session()?.remoteMediaClient

    private fun hook() {
        val c = client() ?: return
        if (c === hooked) return
        c.registerCallback(clientCb)
        hooked = c
    }

    /** A Cast device's address on the network ("" when it doesn't say). */
    fun hostOf(routeId: String): String =
        try { deviceOf(routeId)?.inetAddress?.hostAddress ?: "" } catch (e: Throwable) { "" }

    private fun deviceOf(routeId: String): CastDevice? =
        router?.routes?.firstOrNull { it.id == routeId }?.let { CastDevice.getFromBundle(it.extras) }

    fun name(): String = session()?.castDevice?.friendlyName ?: "the Cast device"

    /** Connected to this Cast device (asked to connect when it isn't): its session, or null. */
    suspend fun connect(routeId: String): CastSession? {
        val want = deviceOf(routeId)
        val cur = session()
        if (cur != null && cur.isConnected && want != null && cur.castDevice?.deviceId == want.deviceId) { hook(); return cur }
        val r = router ?: return null
        val route = r.routes.firstOrNull { it.id == routeId } ?: return null
        val cc = ctx ?: return null
        return withTimeoutOrNull(25_000) {
            suspendCancellableCoroutine { k ->
                val l = object : SessionManagerListener<CastSession> {
                    fun done(s: CastSession?) {
                        cc.sessionManager.removeSessionManagerListener(this, CastSession::class.java)
                        if (k.isActive) k.resume(s)
                    }
                    override fun onSessionStarted(s: CastSession, id: String) { hook(); done(s) }
                    override fun onSessionResumed(s: CastSession, wasSuspended: Boolean) { hook(); done(s) }
                    override fun onSessionStartFailed(s: CastSession, error: Int) = done(null)
                    override fun onSessionResumeFailed(s: CastSession, error: Int) = done(null)
                    override fun onSessionEnded(s: CastSession, error: Int) {}
                    override fun onSessionStarting(s: CastSession) {}
                    override fun onSessionEnding(s: CastSession) {}
                    override fun onSessionResuming(s: CastSession, id: String) {}
                    override fun onSessionSuspended(s: CastSession, reason: Int) {}
                }
                cc.sessionManager.addSessionManagerListener(l, CastSession::class.java)
                k.invokeOnCancellation { cc.sessionManager.removeSessionManagerListener(l, CastSession::class.java) }
                r.selectRoute(route)
            }
        }
    }

    /** Ends casting (the Cast device's player closes too). */
    fun end() { try { ctx?.sessionManager?.endCurrentSession(true) } catch (e: Throwable) { } }

    /** Plays a link on the connected Cast device. True when it started. */
    suspend fun load(url: String, contentType: String, title: String, artist: String, image: String, startS: Double,
                     durationS: Double, subVtt: String = "", book: Boolean = false): Boolean {
        val c = client() ?: return false
        val md = MediaMetadata(if (book) MediaMetadata.MEDIA_TYPE_MUSIC_TRACK else MediaMetadata.MEDIA_TYPE_MOVIE)
        md.putString(MediaMetadata.KEY_TITLE, title)
        if (artist.isNotEmpty()) md.putString(MediaMetadata.KEY_ARTIST, artist)
        if (image.isNotEmpty()) md.addImage(WebImage(Uri.parse(image)))
        val b = MediaInfo.Builder(url).setStreamType(MediaInfo.STREAM_TYPE_BUFFERED).setContentType(contentType).setMetadata(md)
        if (durationS > 0) b.setStreamDuration((durationS * 1000).toLong())
        if (contentType.contains("mpegurl", ignoreCase = true)) {
            b.setHlsSegmentFormat(HlsSegmentFormat.TS)
            b.setHlsVideoSegmentFormat(HlsVideoSegmentFormat.MPEG2_TS)
        }
        if (subVtt.isNotEmpty()) b.setMediaTracks(listOf(MediaTrack.Builder(1, MediaTrack.TYPE_TEXT).setName("Subtitles")
            .setSubtype(MediaTrack.SUBTYPE_SUBTITLES).setContentId(subVtt).setContentType("text/vtt").build()))
        val req = MediaLoadRequestData.Builder().setMediaInfo(b.build()).setAutoplay(true).setCurrentTime((startS * 1000).toLong().coerceAtLeast(0))
        if (subVtt.isNotEmpty()) req.setActiveTrackIds(longArrayOf(1))
        return withTimeoutOrNull(30_000) {
            suspendCancellableCoroutine { k ->
                c.load(req.build()).setResultCallback { r -> if (k.isActive) k.resume(r.status.isSuccess) }
            }
        } ?: false
    }

    fun positionS(): Double = (client()?.approximateStreamPosition ?: 0L) / 1000.0
    fun paused(): Boolean = client()?.isPaused ?: false
    fun playing(): Boolean = client()?.isPlaying ?: false
    /** The Cast device has stopped: "finished", "stopped" (there, or by another phone) or "" (still on). */
    fun ended(): String {
        val s = client()?.mediaStatus ?: return "stopped"
        if (s.playerState != MediaStatus.PLAYER_STATE_IDLE) return ""
        return when (s.idleReason) {
            MediaStatus.IDLE_REASON_FINISHED -> "finished"
            MediaStatus.IDLE_REASON_CANCELED, MediaStatus.IDLE_REASON_INTERRUPTED, MediaStatus.IDLE_REASON_ERROR -> "stopped"
            else -> ""
        }
    }

    fun play() { client()?.play() }
    fun pause() { client()?.pause() }
    fun seek(s: Double) { client()?.seek(MediaSeekOptions.Builder().setPosition((s * 1000).toLong().coerceAtLeast(0)).build()) }
    /** The Cast device's own volume, up or down a step: the new level (0 to 100). */
    fun volume(up: Boolean): Int {
        val s = session() ?: return -1
        val v = (s.volume + if (up) 0.05 else -0.05).coerceIn(0.0, 1.0)
        try { s.volume = v } catch (e: Throwable) { return -1 }
        return (v * 100).toInt()
    }
}
