package com.bestyohman.adplayer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * On a TV: the AD Player as a place to play from a phone (or the web page). A small service of its own, from when the
 * TV is turned on, keeps a line open to the PC; told to play something, it opens the app full screen and plays it
 * (with the AD track, in 5.1); the phone's buttons come the same way, and the TV says what it's doing every few
 * seconds. Opening the app from the background needs "Display over other apps" for the AD Player, once.
 */
object TvLink {
    /** The TV's name, as the phone's Play on list shows it ("SHIELD"). */
    fun name(c: Context): String {
        val n = try { Settings.Global.getString(c.contentResolver, "device_name") } catch (e: Exception) { null }
        return (n ?: Build.MODEL ?: "TV").trim().ifEmpty { "TV" }.take(40)
    }

    /** It may open the app over whatever is on the screen. */
    fun canOpen(c: Context): Boolean = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c)

    fun start(c: Context) {
        if (!isTvDevice(c)) return
        try {
            val i = Intent(c, TvLinkService::class.java)
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
        } catch (e: Exception) { }
    }

    /** Signed out: the PC is told this TV is gone (and the line stays quiet until someone signs in again). */
    suspend fun bye() {
        try { Api.post("/api/play/tv/bye", mapOf("cid" to Prefs.cid)) } catch (e: Exception) { }
    }

    /** Say what it's doing at once (a button was just pressed on the phone). */
    @Volatile var nudge = false

    /** A command from the PC: play / book open the app (it plays once signed in); the rest go to what's playing. */
    fun handle(c: Context, cmd: JSONObject) {
        nudge = true
        when (val k = cmd.optString("cmd")) {
            "play", "book" -> {
                val u = Uri.Builder().scheme("adplayer").authority("cast")
                    .appendQueryParameter("kind", if (k == "book") "book" else "video")
                    .appendQueryParameter("item", cmd.optString("item"))
                    .appendQueryParameter("title", cmd.optString("title"))
                    .appendQueryParameter("pos", cmd.optDouble("pos", 0.0).toString())
                    .appendQueryParameter("resume", if (cmd.optBoolean("resume")) "1" else "0")
                    .appendQueryParameter("from", cmd.optString("from"))
                    .appendQueryParameter("as", cmd.optString("as"))
                if (cmd.has("at")) u.appendQueryParameter("at", cmd.optDouble("at", 0.0).toString())
                if (cmd.has("aidx")) u.appendQueryParameter("aidx", cmd.optInt("aidx").toString())
                if (cmd.has("sidx")) u.appendQueryParameter("sidx", cmd.optInt("sidx").toString())
                val i = Intent(c, MainActivity::class.java).setData(u.build())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                try { c.startActivity(i) } catch (e: Exception) { }
            }
            "volup", "voldown", "mute", "unmute" -> {
                val am = c.getSystemService(AudioManager::class.java) ?: return
                val dir = when (k) {
                    "volup" -> AudioManager.ADJUST_RAISE
                    "voldown" -> AudioManager.ADJUST_LOWER
                    "mute" -> AudioManager.ADJUST_MUTE
                    else -> AudioManager.ADJUST_UNMUTE
                }
                try { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI) } catch (e: Exception) { }
            }
            else -> Engine.remoteCmd(k)
        }
    }

    /** What the TV is doing, for the phone's remote: (form fields, playing). */
    fun state(): Map<String, String> {
        val e = Engine
        val v = e.vd; val b = e.bk
        val video = e.mode == Engine.Mode.VIDEO && v != null
        val book = e.mode == Engine.Mode.BOOK && b != null
        if (!video && !book) return mapOf("cid" to Prefs.cid, "playing" to "0")
        val exo = PlayerHolder.exo
        val m = mutableMapOf(
            "cid" to Prefs.cid, "playing" to "1", "paused" to if (exo.playWhenReady) "0" else "1",
            "kind" to if (video) "video" else "book",
        )
        if (video && v != null) {
            m["item"] = v.item; m["title"] = v.title
            m["pos"] = (exo.currentPosition / 1000.0).toString(); m["run"] = v.runtime.toString()
            v.aidx?.let { m["aidx"] = it.toString() }
            m["sidx"] = v.sidx.toString()
            m["has_ad"] = if (v.adIdx != null) "1" else "0"
            m["ad"] = when { v.adIdx == null -> ""; v.aidx == v.adIdx -> "1"; else -> "0" }
            m["has_next"] = if (v.hasNext) "1" else "0"
        } else if (b != null) {
            m["item"] = b.id; m["title"] = b.title
            m["pos"] = e.bookPos().toString(); m["run"] = b.duration.toString()
        }
        return m
    }
}

/** The TV's line to the PC (only on a TV). */
class TvLinkService : Service() {
    companion object {
        private const val CHANNEL = "tvlink"
        private const val ID = 4311
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var loop: Job? = null
    private var reporter: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Prefs.init(applicationContext)
        PlayerHolder.init(applicationContext)
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Play from a phone", NotificationManager.IMPORTANCE_MIN))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(this)
        val n = b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("AD Player").setContentText("Ready to play from a phone").build()
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(ID, n)
        } catch (e: Exception) { stopSelf(); return START_NOT_STICKY }
        if (loop?.isActive != true) loop = scope.launch { run() }
        if (reporter?.isActive != true) reporter = scope.launch { report() }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.coroutineContext[Job]?.cancel()
        super.onDestroy()
    }

    /** Waiting for what to do (the PC answers within 25 s, at once when there's something). */
    private suspend fun run() {
        var fails = 0
        while (scope.isActive) {
            if (Prefs.token.isEmpty() || Prefs.server.isEmpty()) { delay(20_000); continue }
            try {
                if (Api.active.isEmpty() || fails >= 3) {
                    val pick = Api.chooseAddress(true)
                    if (pick.isNotEmpty()) Api.active = pick
                }
                val d = Api.get("/api/play/tv/wait?cid=${enc(Prefs.cid)}&name=${enc(TvLink.name(this))}")
                if (d.err().isNotEmpty()) { fails++; delay(15_000); continue }
                fails = 0
                d.optJSONArray("cmds").objs().forEach { TvLink.handle(this, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fails++
                delay(if (fails < 5) 3_000L else 15_000L)
            }
        }
    }

    /** What it plays: at each change (within a second), and every 5 seconds while it plays. */
    private suspend fun report() {
        var last = ""; var lastAt = 0L
        while (scope.isActive) {
            delay(1_000)
            if (Prefs.token.isEmpty()) continue
            val st = TvLink.state()
            val key = st.filterKeys { it != "pos" }.toString()
            val t = System.currentTimeMillis()
            val playing = st["playing"] == "1"
            if (key == last && !TvLink.nudge && (!playing || t - lastAt < 5_000)) continue
            TvLink.nudge = false
            try {
                withContext(Dispatchers.IO) { Api.post("/api/play/tv/state", st) }
                last = key; lastAt = t
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { }
        }
    }
}

/** Starts the line when the TV is turned on (and after the app is updated). */
class TvBootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Prefs.init(c.applicationContext)
            TvLink.start(c.applicationContext)
        }
    }
}
