package com.bestyohman.adplayer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * TVs with DLNA (most smart TVs) on the network the phone is on - at home or away. The phone finds them, tells one
 * what to play, and passes the stream on itself: the PC makes it (the audio description track, as for the TVs at
 * home) and the TV fetches it from the phone, so it works wherever the phone is (the TV never has to reach the PC).
 */
object Dlna {
    class Tv(val udn: String, val name: String, val host: String, val avt: String, val avtType: String,
             val rc: String, val rcType: String, val sink: String) {
        /** The id the PC gives the same TV (it finds the ones at home itself). */
        val pcKey: String get() = "dlna-" + MessageDigest.getInstance("SHA-1").digest(udn.toByteArray()).joinToString("") { "%02x".format(it) }.take(12)
    }

    @Volatile var tvs = listOf<Tv>()
        private set
    var onChange: (() -> Unit)? = null
    private lateinit var app: Context
    @Volatile private var scanning = false
    @Volatile private var scanned = 0L

    fun init(c: Context) { if (!::app.isInitialized) app = c.applicationContext }
    fun ctx(): Context = app

    fun tv(udn: String): Tv? = tvs.firstOrNull { it.udn == udn }

    /** Looks for TVs (not on a TV itself); now if [force], else at most once a minute. */
    fun scan(force: Boolean) {
        if (!::app.isInitialized || isTvDevice(app) || scanning) return
        if (!force && System.currentTimeMillis() - scanned < 60_000) return
        scanning = true
        Engine.scope.launch {
            val found = try { withContext(Dispatchers.IO) { find() } } catch (e: Exception) { null }
            scanning = false; scanned = System.currentTimeMillis()
            if (found == null) return@launch
            // (a TV that didn't answer this time but did a minute ago stays: they often miss one search)
            val keep = found + tvs.filter { o -> found.none { it.udn == o.udn } && force.not() }
            if (keep.map { it.udn to it.name } != tvs.map { it.udn to it.name }) { tvs = keep; onChange?.invoke() }
        }
    }

    private fun find(): List<Tv> {
        val out = ArrayList<Tv>()
        for (loc in ssdp(3000)) {
            try { describe(loc)?.let { t -> if (out.none { it.udn == t.udn }) out.add(t) } } catch (e: Exception) { }
        }
        return out.sortedBy { it.name.lowercase() }
    }

    /** The answers to a network search for TVs that play what they're told (their description addresses). */
    private fun ssdp(waitMs: Long): Set<String> {
        val locs = LinkedHashSet<String>()
        val wm = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lock = wm.createMulticastLock("adplayer-dlna").apply { setReferenceCounted(false) }
        try {
            lock.acquire()
            DatagramSocket(null).use { s ->
                s.reuseAddress = true
                s.bind(InetSocketAddress(0))
                s.soTimeout = 400
                val group = InetAddress.getByName("239.255.255.250")
                for (st in listOf("urn:schemas-upnp-org:device:MediaRenderer:1", "urn:schemas-upnp-org:service:AVTransport:1")) {
                    val msg = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $st\r\n" +
                        "USER-AGENT: Android/1 UPnP/1.0 ADPlayer/1\r\n\r\n").toByteArray()
                    repeat(2) { s.send(DatagramPacket(msg, msg.size, group, 1900)) }
                }
                val end = System.currentTimeMillis() + waitMs
                val buf = ByteArray(8192)
                while (System.currentTimeMillis() < end) {
                    val p = DatagramPacket(buf, buf.size)
                    try { s.receive(p) } catch (e: SocketTimeoutException) { continue }
                    val t = String(p.data, 0, p.length, Charsets.ISO_8859_1)
                    Regex("(?im)^location:\\s*(\\S+)").find(t)?.let { locs.add(it.groupValues[1].trim()) }
                }
            }
        } catch (e: Exception) {
        } finally {
            try { lock.release() } catch (e: Exception) { }
        }
        return locs
    }

    private fun tag(xml: String, name: String): String =
        Regex("<(?:[A-Za-z0-9_]+:)?$name(?:\\s[^>]*)?>([\\s\\S]*?)</(?:[A-Za-z0-9_]+:)?$name>").find(xml)?.groupValues?.get(1)?.trim()?.let { unesc(it) } ?: ""

    private fun unesc(s: String): String = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
    fun esc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun httpGet(url: String, timeout: Int): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = timeout; c.readTimeout = timeout
        return try { if (c.responseCode in 200..299) c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) } else null } finally { c.disconnect() }
    }

    /** A TV's description: its name and where to send it what to play (and the volume). */
    private fun describe(loc: String): Tv? {
        val xml = httpGet(loc, 4000) ?: return null
        val base = tag(xml, "URLBase").ifEmpty { loc }
        var avt = ""; var avtType = ""; var rc = ""; var rcType = ""; var cm = ""; var cmType = ""
        for (m in Regex("<(?:[A-Za-z0-9_]+:)?service>([\\s\\S]*?)</(?:[A-Za-z0-9_]+:)?service>").findAll(xml)) {
            val b = m.groupValues[1]
            val type = tag(b, "serviceType"); val ctl = tag(b, "controlURL")
            if (ctl.isEmpty()) continue
            val abs = try { URL(URL(base), ctl).toString() } catch (e: Exception) { continue }
            when {
                type.contains(":AVTransport:") && avt.isEmpty() -> { avt = abs; avtType = type }
                type.contains(":RenderingControl:") && rc.isEmpty() -> { rc = abs; rcType = type }
                type.contains(":ConnectionManager:") && cm.isEmpty() -> { cm = abs; cmType = type }
            }
        }
        if (avt.isEmpty()) return null
        val udn = tag(xml, "UDN").ifEmpty { loc }
        val name = tag(xml, "friendlyName").ifEmpty { URL(loc).host }
        val sink = if (cm.isNotEmpty()) try { soap(cm, cmType, "GetProtocolInfo", emptyList(), 4000)["Sink"] ?: "" } catch (e: Exception) { "" } else ""
        return Tv(udn, name, URL(loc).host, avt, avtType, rc, rcType, sink)
    }

    /** One request to a TV; its answer's values by name. Throws with what the TV said when it refused. */
    fun soap(url: String, type: String, action: String, args: List<Pair<String, String>>, timeout: Int = 8000): Map<String, String> {
        val body = "<?xml version=\"1.0\" encoding=\"utf-8\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
            "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:$action xmlns:u=\"$type\">" +
            args.joinToString("") { "<${it.first}>${esc(it.second)}</${it.first}>" } + "</u:$action></s:Body></s:Envelope>"
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = timeout; c.readTimeout = timeout
            c.requestMethod = "POST"; c.doOutput = true
            c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
            c.setRequestProperty("SOAPACTION", "\"$type#$action\"")
            val bytes = body.toByteArray(Charsets.UTF_8)
            c.setFixedLengthStreamingMode(bytes.size)
            c.outputStream.use { it.write(bytes) }
            val code = c.responseCode
            val text = (if (code >= 400) c.errorStream else c.inputStream)?.use { String(it.readBytes(), Charsets.UTF_8) } ?: ""
            if (code >= 400) {
                val why = tag(text, "errorDescription").ifEmpty { tag(text, "faultstring") }.ifEmpty { "HTTP $code" }
                throw IOException("the TV said: $why")
            }
            val out = HashMap<String, String>()
            for (m in Regex("<([A-Za-z0-9_]+)>([^<]*)</\\1>").findAll(text)) out[m.groupValues[1]] = unesc(m.groupValues[2])
            return out
        } finally { c.disconnect() }
    }

    fun avt(t: Tv, action: String, args: List<Pair<String, String>> = emptyList()): Map<String, String> =
        soap(t.avt, t.avtType, action, listOf("InstanceID" to "0") + args)

    /** The TV's volume (0 to 100), a step up or down: the new level, or -1. */
    fun volume(t: Tv, up: Boolean): Int {
        if (t.rc.isEmpty()) return -1
        return try {
            val now = soap(t.rc, t.rcType, "GetVolume", listOf("InstanceID" to "0", "Channel" to "Master"))["CurrentVolume"]?.toIntOrNull() ?: return -1
            val v = (now + if (up) 3 else -3).coerceIn(0, 100)
            soap(t.rc, t.rcType, "SetVolume", listOf("InstanceID" to "0", "Channel" to "Master", "DesiredVolume" to v.toString()))
            v
        } catch (e: Exception) { -1 }
    }

    // ------------------------------------------------------------ passing the stream on

    /** What the TV may fetch from the phone now: the stream (the PC's link), described as the TV took it. */
    class Relay(val path: String, val upstream: String, @Volatile var mime: String, @Volatile var features: String) {
        @Volatile var requests = 0
        /** The TV read it all the way to the end (it was watched to the end, not just its length looked up). */
        @Volatile var done = false
    }
    @Volatile var cur: Relay? = null
    private var server: ServerSocket? = null

    private val up: OkHttpClient by lazy {
        Api.http.newBuilder().readTimeout(90, TimeUnit.SECONDS).retryOnConnectionFailure(true).build()
    }

    /** The phone's address on the TV's network (the one it reaches the TV from). */
    fun phoneIp(tvHost: String): String? = try {
        DatagramSocket().use { s -> s.connect(InetAddress.getByName(tvHost), 1900); s.localAddress?.hostAddress?.takeIf { it.contains('.') && it != "0.0.0.0" } }
    } catch (e: Exception) { null }

    /** The port the phone serves the TV on (started the first time). */
    @Synchronized
    fun port(): Int {
        val s = server
        if (s != null && !s.isClosed) return s.localPort
        val n = ServerSocket(0, 16)
        server = n
        Thread({
            while (!n.isClosed) {
                val c = try { n.accept() } catch (e: IOException) { break }
                Thread({ try { serve(c) } catch (e: Exception) { } finally { try { c.close() } catch (e: Exception) { } } }, "dlna-relay").start()
            }
        }, "dlna-relay-accept").apply { isDaemon = true }.start()
        return n.localPort
    }

    @Synchronized
    fun close() {
        cur = null
        try { server?.close() } catch (e: Exception) { }
        server = null
    }

    private fun readLine(i: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val b = i.read()
            if (b < 0) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length > 8192) return null
            sb.append(b.toChar())
        }
    }

    private fun reply(o: OutputStream, code: Int, msg: String) {
        o.write("HTTP/1.1 $code $msg\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()); o.flush()
    }

    /** One request from the TV: passed on to the PC (only the stream it was given, and the book's cover). */
    private fun serve(sock: Socket) {
        sock.soTimeout = 30_000
        sock.tcpNoDelay = true
        val inp = BufferedInputStream(sock.getInputStream())
        val out = sock.getOutputStream()
        val first = readLine(inp) ?: return
        val parts = first.split(' ')
        if (parts.size < 2) return
        val method = parts[0].uppercase(); val path = parts[1]
        val h = HashMap<String, String>()
        while (true) {
            val l = readLine(inp) ?: break
            if (l.isEmpty()) break
            val i = l.indexOf(':')
            if (i > 0) h[l.substring(0, i).trim().lowercase()] = l.substring(i + 1).trim()
        }
        val r = cur
        if (method != "GET" && method != "HEAD") { reply(out, 405, "Method Not Allowed"); return }
        val stream = r != null && path == r.path
        // (a cover or picture only: no "..", "%", "?" or "\\" - "/api/play/img/../../" would reach the rest of the PC,
        // signed in as this person, for anyone on the Wi-Fi while it casts)
        val cover = r != null && (path.startsWith("/api/play/books/cover/") || path.startsWith("/api/play/img/")) &&
            Regex("^/api/play/(books/cover|img)/[A-Za-z0-9_\\-]+(/[A-Za-z0-9_\\-]+)*$").matches(path)
        if (!stream && !cover) { reply(out, 404, "Not Found"); return }
        if (stream) r!!.requests++
        val rb = Request.Builder().url(if (stream) r!!.upstream else Api.url(path))
        if (method == "HEAD") rb.head()
        h["range"]?.let { rb.header("Range", it) }
        val t0 = System.currentTimeMillis()
        up.newCall(rb.build()).execute().use { resp ->
            val sb = StringBuilder("HTTP/1.1 ${resp.code} ${if (resp.code == 206) "Partial Content" else if (resp.isSuccessful) "OK" else "Error"}\r\n")
            val type = if (stream) r!!.mime else resp.header("Content-Type") ?: "application/octet-stream"
            sb.append("Content-Type: $type\r\n")
            val len = resp.header("Content-Length")
            len?.let { sb.append("Content-Length: $it\r\n") }
            resp.header("Content-Range")?.let { sb.append("Content-Range: $it\r\n") }
            if (stream) {
                sb.append("Accept-Ranges: bytes\r\ntransferMode.dlna.org: Streaming\r\ncontentFeatures.dlna.org: ${r!!.features}\r\nCache-Control: no-cache\r\n")
            } else sb.append("transferMode.dlna.org: Interactive\r\n")
            sb.append("Connection: close\r\n\r\n")
            out.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
            if (method == "HEAD") { out.flush(); return }
            val body = resp.body ?: return
            var sent = 0L
            val buf = ByteArray(64 * 1024)
            body.byteStream().use { src ->
                while (true) {
                    val n = src.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    sent += n
                }
            }
            out.flush()
            val want = len?.toLongOrNull() ?: -1
            // (a quick read of the last part - TVs do that to learn the length - isn't the end of watching)
            if (stream && resp.isSuccessful && want > 0 && sent >= want && (System.currentTimeMillis() - t0 > 20_000 || sent > 50_000_000)) r!!.done = true
        }
    }
}

/** Keeps the app running while the phone passes a stream on to a TV (Android stops apps in the background otherwise). */
class RelayService : Service() {
    companion object {
        private const val CHANNEL = "tv"
        private const val ID = 4208
        @Volatile var title = ""

        fun start(c: Context, what: String) {
            title = what
            try {
                val i = Intent(c, RelayService::class.java)
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            } catch (e: Exception) { }
        }

        fun stop(c: Context) {
            try { c.stopService(Intent(c, RelayService::class.java)) } catch (e: Exception) { }
        }
    }

    private var wifi: WifiManager.WifiLock? = null
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Playing on a TV", NotificationManager.IMPORTANCE_LOW))
        try {
            wifi = (applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager)
                .createWifiLock(if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF, "adplayer-tv")
                .apply { setReferenceCounted(false); acquire() }
        } catch (e: Exception) { }
        try {
            wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "adplayer:tv")
                .apply { setReferenceCounted(false); acquire(12 * 3600 * 1000L) }
        } catch (e: Exception) { }
    }

    private fun note(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title.ifEmpty { "Playing on a TV" })
            .setContentText("The phone passes it on to the TV - keep it on the same Wi-Fi.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            else startForeground(ID, note())
        } catch (e: Exception) { stopSelf(); return START_NOT_STICKY }
        if (Engine.pd == null) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        try { wifi?.release() } catch (e: Exception) { }
        try { wake?.release() } catch (e: Exception) { }
        super.onDestroy()
    }
}
