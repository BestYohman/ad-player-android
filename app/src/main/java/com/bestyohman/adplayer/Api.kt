package com.bestyohman.adplayer

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

/** What the app remembers on the phone. */
object Prefs {
    private lateinit var sp: SharedPreferences
    fun init(c: Context) {
        if (!::sp.isInitialized) sp = c.getSharedPreferences("adplayer", Context.MODE_PRIVATE)
    }
    fun str(k: String, d: String = ""): String = sp.getString(k, d) ?: d
    fun put(k: String, v: String) { sp.edit().putString(k, v).apply() }
    var server: String
        get() = str("server")
        set(v) = put("server", v)
    var token: String
        get() = str("token")
        set(v) = put("token", v)
    var dev: String
        get() = str("dev")
        set(v) = put("dev", v)
    var what: String
        get() = str("what", "shows")
        set(v) = put("what", v)
    var together: Boolean
        get() = sp.getBoolean("together", false)
        set(v) { sp.edit().putBoolean("together", v).apply() }
    var bookSpeed: Float
        get() = sp.getFloat("bookSpeed", 1f)
        set(v) { sp.edit().putFloat("bookSpeed", v).apply() }
    val cid: String
        get() {
            var c = str("cid")
            if (c.isEmpty()) { c = "a" + UUID.randomUUID().toString().replace("-", "").take(16); put("cid", c) }
            return c
        }
}

class ApiError(msg: String, val login: Boolean = false) : Exception(msg)

fun JSONObject.s(k: String): String = if (has(k) && !isNull(k)) optString(k) else ""
fun JSONObject.b(k: String): Boolean = has(k) && !isNull(k) && optBoolean(k, false)
fun JSONObject.d(k: String): Double { val v = optDouble(k, 0.0); return if (v.isNaN()) 0.0 else v }
fun JSONObject.i(k: String): Int = optInt(k, 0)
fun JSONObject.boolOrNull(k: String): Boolean? = if (!has(k) || isNull(k)) null else optBoolean(k)
fun JSONObject.err(): String = s("error")
fun JSONArray?.objs(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
fun JSONArray?.strs(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { optString(it) }

fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

/** "1 hour 5 minutes", like the web player says it. */
/** To the second, for Now playing: "1 hour 5 minutes 12 seconds". */
fun fmtTimeS(sec: Double): String {
    val s = maxOf(0, sec.toInt())
    val h = s / 3600; val m = s % 3600 / 60; val x = s % 60
    val p = mutableListOf<String>()
    if (h > 0) p.add("$h hour" + if (h > 1) "s" else "")
    if (m > 0 || h > 0) p.add("$m minute" + if (m != 1) "s" else "")
    p.add("$x second" + if (x != 1) "s" else "")
    return p.joinToString(" ")
}

fun fmtTime(sec: Double): String {
    val s = maxOf(0, sec.toInt())
    val h = s / 3600; val m = s % 3600 / 60
    if (h > 0) return "$h hour" + (if (h > 1) "s" else "") + " $m minute" + (if (m != 1) "s" else "")
    if (m > 0) return "$m minute" + (if (m != 1) "s" else "")
    return "$s second" + (if (s != 1) "s" else "")
}

/** Talks to the AD Player on the PC (the same addresses the web page uses). */
object Api {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        // (a network interceptor: it runs again for each redirect, so the sign-in never follows one to another address)
        .addNetworkInterceptor { chain ->
            val r = chain.request()
            val t = Prefs.token
            val mine = known(r.url.toString())
            val b = r.newBuilder()
            if (t.isNotEmpty() && mine) b.header("X-ADP-Token", t)
            // (on a TV playing what someone sent it: its place and progress are that person's - the PC takes it on
            // the playing's addresses only)
            if (asPass.isNotEmpty() && mine) b.header("X-ADP-As", asPass)
            chain.proceed(if (t.isNotEmpty() && mine) b.build() else r)
        }
        .build()

    /** On a TV: the pass for what someone sent it from a phone (played as that person), or "". */
    @Volatile var asPass = ""

    /** The address in use now: the PC's home-network address when on the home Wi-Fi, else the one typed in. */
    var active by mutableStateOf("")
    fun base(): String = active.ifEmpty { normalize(Prefs.server) }
    val atHome: Boolean get() = active.isNotEmpty() && active != normalize(Prefs.server)

    fun homeUrls(): List<String> = try { JSONArray(Prefs.str("home_urls", "[]")).strs() } catch (e: Exception) { emptyList() }

    /** Only these get the sign-in: the address typed in, and a home address once it has proved it's this PC. */
    private fun known(url: String): Boolean =
        listOf(normalize(Prefs.server), active).any { it.isNotEmpty() && sameOrigin(url, it) }

    /** The same place exactly: "https://pc.example" isn't "https://pc.example.other.com" or another port - not only
     *  starting the same. */
    fun sameOrigin(url: String, base: String): Boolean {
        val a = url.toHttpUrlOrNull() ?: return false
        val b = base.toHttpUrlOrNull() ?: return false
        return a.scheme == b.scheme && a.host.equals(b.host, ignoreCase = true) && a.port == b.port &&
            a.encodedPath.startsWith(b.encodedPath.trimEnd('/'))
    }

    /** Keeps what the PC says about itself: which PC it is and its home-network addresses. */
    fun rememberServer(me: JSONObject) {
        if (me.s("server_id").isNotEmpty()) Prefs.put("server_id", me.s("server_id"))
        me.optJSONArray("home_urls")?.let { Prefs.put("home_urls", it.toString()) }
    }

    /** The key for the home-address check, given at sign-in over the address typed in (never on a home address). */
    fun rememberLanKey(j: JSONObject) {
        val id = j.s("lan_proof_id"); val key = j.s("lan_proof_key")
        if (id.isNotEmpty() && key.isNotEmpty()) { Prefs.put("lan_id", id); Prefs.put("lan_key", key) }
    }
    fun forgetLanKey() { Prefs.put("lan_id", ""); Prefs.put("lan_key", "") }
    val hasLanKey: Boolean get() = Prefs.str("lan_key").isNotEmpty() && Prefs.str("lan_id").isNotEmpty()

    /** Signed in before the PC gave keys: fetch it over the address typed in. */
    suspend fun fetchLanKey() {
        if (hasLanKey || Prefs.token.isEmpty()) return
        try { rememberLanKey(get(normalize(Prefs.server) + "/api/play/me?lan_key=1")) } catch (e: Exception) { }
    }

    private fun hmacHex(key: String, msg: String): String {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(javax.crypto.spec.SecretKeySpec(key.toByteArray(), "HmacSHA256"))
        return mac.doFinal(msg.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    /** For trying the home addresses: never sends the sign-in (on someone else's Wi-Fi that address can be anyone). */
    private val quick: OkHttpClient by lazy {
        OkHttpClient.Builder().connectTimeout(1500, TimeUnit.MILLISECONDS).callTimeout(2500, TimeUnit.MILLISECONDS)
            .followRedirects(false).build()
    }

    /** Which address to use: on Wi-Fi, this PC's home address if it answers (and it's the same PC); otherwise the
     *  address typed in (the web address away from home). The home address is asked without the sign-in, and only
     *  used (and sent the sign-in) once it proves it's this PC: it answers a random question (nonce) with the key
     *  this phone got at sign-in (HMAC-SHA256). Signed in before there were keys: the id this PC gave over the
     *  address typed in, until the key is fetched. */
    suspend fun chooseAddress(onWifi: Boolean): String = withContext(Dispatchers.IO) {
        val away = normalize(Prefs.server)
        val id = Prefs.str("server_id")
        val withKey = hasLanKey
        if (!onWifi || (!withKey && id.isEmpty())) return@withContext away
        for (h in homeUrls()) {
            if (h == away) return@withContext away
            try {
                val nonce = java.security.SecureRandom().let { r -> ByteArray(16).also { r.nextBytes(it) } }
                    .joinToString("") { "%02x".format(it) }
                val q = if (withKey) "?nonce=$nonce&kid=${enc(Prefs.str("lan_id"))}" else ""
                quick.newCall(Request.Builder().url("$h/api/play/me$q").build()).execute().use { r ->
                    if (!r.isSuccessful) return@use
                    val j = JSONObject(r.body?.string() ?: "{}")
                    val ok = if (withKey) java.security.MessageDigest.isEqual(
                        j.s("lan_proof").toByteArray(), hmacHex(Prefs.str("lan_key"), nonce).toByteArray())
                    else j.s("server_id") == id
                    if (ok) return@withContext h
                }
            } catch (e: Exception) { }
        }
        away
    }

    fun normalize(addr: String): String {
        var a = addr.trim().trimEnd('/')
        if (a.isEmpty()) return ""
        if (!a.startsWith("http://", true) && !a.startsWith("https://", true)) a = (if (lan(a)) "http://" else "https://") + a
        if (a.endsWith("/play")) a = a.removeSuffix("/play")
        return a
    }

    /** An address on the home network (or this phone): 10.x, 172.16-31.x, 192.168.x, 127.x, a .local name, or a
     *  name without a dot. Only these get plain http when typed without http:// or https://. */
    private fun lan(a: String): Boolean {
        val host = a.substringBefore('/').substringBefore('?').let {
            if (it.startsWith("[")) it.substringAfter('[').substringBefore(']') else it.substringBeforeLast(':', it)
        }.lowercase()
        if (host.isEmpty() || host == "localhost" || host.endsWith(".local")) return true
        val n = host.split('.').map { it.toIntOrNull() }
        if (n.size == 4 && n.all { it != null && it in 0..255 }) {
            val (x, y) = n[0]!! to n[1]!!
            return x == 10 || x == 127 || (x == 172 && y in 16..31) || (x == 192 && y == 168)
        }
        return !host.contains('.') && !host.contains(':')
    }

    fun url(path: String): String = if (path.contains("://")) path else base() + path


    suspend fun get(path: String): JSONObject = withContext(Dispatchers.IO) {
        exec(Request.Builder().url(url(path)).header("Cache-Control", "no-cache").build())
    }

    suspend fun post(path: String, form: Map<String, String>): JSONObject = withContext(Dispatchers.IO) {
        val fb = FormBody.Builder()
        form.forEach { (k, v) -> fb.add(k, v) }
        exec(Request.Builder().url(url(path)).post(fb.build()).build())
    }

    /** Gives up after 5 seconds - playing together's beat, once a second: a connection that dropped mustn't hold the
     *  next ones up (the PC hears nothing meanwhile and carries on without this phone). */
    suspend fun postQuick(path: String, form: Map<String, String>): JSONObject = withContext(Dispatchers.IO) {
        val fb = FormBody.Builder()
        form.forEach { (k, v) -> fb.add(k, v) }
        exec(Request.Builder().url(url(path)).post(fb.build()).build(), quick = true)
    }

    suspend fun postJson(path: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        exec(Request.Builder().url(url(path)).post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build())
    }

    /** One piece of a file being sent to the PC. */
    suspend fun postPiece(path: String, body: ByteArray): JSONObject = withContext(Dispatchers.IO) {
        exec(Request.Builder().url(url(path)).post(body.toRequestBody("application/octet-stream".toMediaType())).build())
    }

    /** Raw bytes (the sound for lining up a TV) - null when the PC answered with an error instead. */
    suspend fun getBytes(path: String): ByteArray? = withContext(Dispatchers.IO) {
        try {
            http.newCall(Request.Builder().url(url(path)).build()).execute().use { r ->
                val ct = r.header("Content-Type") ?: ""
                if (!r.isSuccessful || ct.startsWith("application/json")) null else r.body?.bytes()
            }
        } catch (e: IOException) { null }
    }

    /** Just checks an address answers like the AD Player. */
    suspend fun probe(addr: String): JSONObject = withContext(Dispatchers.IO) {
        exec(Request.Builder().url(normalize(addr) + "/api/play/me").build())
    }

    /** For the home address: on the home network it answers at once, so a few seconds without an answer means the
     *  phone has left it (out of the house, the Wi-Fi fading) - not 15 seconds of waiting on each request. */
    private val homeHttp: OkHttpClient by lazy { http.newBuilder().connectTimeout(3, TimeUnit.SECONDS).build() }

    /** Called (with the home address that stopped answering) when a request there fails: the player moves to the
     *  address typed in and checks again which to use. */
    @Volatile var onHomeFailed: ((String) -> Unit)? = null

    private val quickHttp: OkHttpClient by lazy { http.newBuilder().callTimeout(5, TimeUnit.SECONDS).build() }
    private val quickHomeHttp: OkHttpClient by lazy { homeHttp.newBuilder().callTimeout(5, TimeUnit.SECONDS).build() }

    private fun exec(req: Request, quick: Boolean = false): JSONObject {
        val home = active
        val onHome = home.isNotEmpty() && home != normalize(Prefs.server) && req.url.toString().startsWith(home)
        val resp = try {
            (if (quick) (if (onHome) quickHomeHttp else quickHttp) else if (onHome) homeHttp else http).newCall(req).execute()
        } catch (e: IOException) {
            // (a quick one that took too long: just this one given up - the home address isn't counted as gone for it)
            if (quick && e is java.io.InterruptedIOException && e !is java.net.SocketTimeoutException)
                throw ApiError("The PC took too long to answer.")
            if (onHome) {
                // the home address didn't answer: the phone has left home (or its Wi-Fi is fading) - the address
                // typed in from now on, and this request again there (a GET, or one that never reached the PC)
                val away = normalize(Prefs.server)
                if (active == home) active = ""
                onHomeFailed?.invoke(home)
                val unsent = e is java.net.ConnectException || e is java.net.NoRouteToHostException ||
                    (e is java.net.SocketTimeoutException && (e.message ?: "").contains("connect", true))
                if (away.isNotEmpty() && (req.method == "GET" || unsent))
                    return exec(req.newBuilder().url(away + req.url.toString().removePrefix(home)).build(), quick)
            }
            throw ApiError("Couldn't reach the PC. Check the address, and that the phone is online.")
        } catch (e: IllegalArgumentException) {
            throw ApiError("That address isn't right.")
        }
        resp.use {
            val body = try {
                it.body?.string() ?: ""
            } catch (e: IOException) {                              // the connection dropped while the answer came
                throw ApiError("Couldn't reach the PC. Check the address, and that the phone is online.")
            }
            val j = try {
                JSONObject(body)
            } catch (e: Exception) {
                throw ApiError(if (it.code == 404) "That address doesn't look like the AD Player." else "Unexpected answer from the PC (${it.code}).")
            }
            if (it.code == 401 || j.b("login")) throw ApiError(j.err().ifEmpty { "Please sign in." }, login = true)
            return j
        }
    }
}

/** One thing in a list: a show, season, episode, movie, book, chapter or request. */
class Item(val j: JSONObject) {
    val id get() = j.s("id")
    val type get() = j.s("type")
    val label get() = j.s("label")
    val name get() = j.s("name").ifEmpty { label }
    val length get() = j.s("length")
    val played get() = j.b("played")
    val resume get() = j.s("resume")
    val resumeTicks get() = j.optLong("resume_ticks", 0L)
    /** The letter it's under in a list by title ("The Matrix": M; a number: #). Empty from an older PC. */
    val az get() = j.s("az")
    val hasAd get() = j.boolOrNull("has_ad")
    /** Only sound, no video: that is its audio description. */
    val audioOnly get() = j.b("audio_only")
    var favorite by mutableStateOf(j.b("favorite"))
    var requested by mutableStateOf(j.b("requested"))
    val count get() = j.i("count")
    val year get() = j.s("year")
    val overview get() = j.s("overview")
    val rating get() = j.s("rating")
    val score get() = j.s("score")
    val genres get() = j.s("genres")
    val pct get() = j.i("pct")
    val seriesName get() = j.s("series_name")
    val se get() = j.optInt("se", -1)
    val ep get() = j.optInt("ep", -1)
    val poster get() = j.s("poster")
    val thumb get() = j.s("thumb")
    val backdrop get() = j.s("backdrop")
    // the Emby-like pages
    val unplayed get() = j.i("unplayed")
    val years get() = j.s("years").ifEmpty { year }
    val rt get() = j.s("rt")
    val aired get() = j.s("aired")
    val logo get() = j.s("logo")
    val seriesId get() = j.s("series_id")
    val seasonId get() = j.s("season_id")
    // audiobooks
    val author get() = j.s("author")
    val narrator get() = j.s("narrator")
    val series get() = j.s("series")
    val chapters get() = j.i("chapters")
    val finished get() = j.b("finished")
    val at get() = j.s("at")
    val start get() = j.d("start")
    val book get() = j.s("book")
    val bookTitle get() = j.s("book_title")
    // how much of a show or season has description (-1: all of it, or not known); "New with audio description": a
    // show's new episodes as one, and from when they're counted
    val adPct get() = j.optInt("ad_pct", -1)
    val since get() = j.optLong("since", 0L)
    /** ", 5 percent described" for a show or season only partly described; ", no audio description" when none of it is. */
    fun adPart(): String = if (adPct > 0) ", $adPct percent described" else if (hasAd == false || adPct == 0) ", no audio description" else ""
    fun newEps(): String = "$count new episode" + (if (count == 1) "" else "s") + " with description"
    // requests
    val text get() = j.s("text")
    val date get() = j.s("date")

    fun epTitle(): String = (if (se >= 0 && ep >= 0) "S$se:E$ep - " else "") + name

    /** What TalkBack reads for a card. */
    fun spoken(): String {
        if (type == "NewEpisodes") return "$label, ${newEps()}"
        val p = mutableListOf(label)
        if (year.isNotEmpty() && type != "Episode") p.add(year)
        if (length.isNotEmpty()) p.add(length)
        if (resume.isNotEmpty()) p.add("resumes at $resume") else if (played) p.add(words("watched", this))
        val ap = adPart(); if (ap.isNotEmpty()) p.add(ap.removePrefix(", "))
        return p.joinToString(", ")
    }
}
