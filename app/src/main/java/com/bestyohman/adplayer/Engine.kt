package com.bestyohman.adplayer

import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** On a server with no videos (or for a title that is only sound), "watched" is "finished" and "watching" "listening". */
fun words(t: String, it: Item? = null): String = if (!Engine.audioOnly && it?.audioOnly != true) t
    else t.replace("Unwatched", "Not finished").replace("watching", "listening").replace("watched", "finished").replace("Watched", "Finished")

/** Everything the app does: who you are, where it plays, the lists, playing, and playing together. */
object Engine {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, e ->
        say("Something went wrong: ${e.message}")
    })
    private val exo get() = PlayerHolder.exo

    // ---------------------------------------------------------------- screens, who, messages
    var screen by mutableStateOf("boot")          // boot, server, signin, main
    var bootError by mutableStateOf("")
    var me by mutableStateOf<JSONObject?>(null)
    val role: String get() = me?.s("role")?.ifEmpty { "listen" } ?: "listen"
    /** How she sees the screen (kept on the PC for each person, as on the web page): "none" = the audio-only layout
     *  (made for TalkBack), "low" = big text and high contrast, "full" = posters and rows. */
    val sight: String get() = me?.s("sight")?.takeIf { it == "none" || it == "low" || it == "full" } ?: if (role == "watch") "full" else "none"
    /** An older PC doesn't know about this at all: then it's not asked (it couldn't be saved there). */
    val sightChosen: Boolean get() = me?.let { !it.has("sight_chosen") || it.b("sight_chosen") } ?: true
    /** Low vision's own settings: size (normal, large, larger, largest), screen (dark, light, yellow), video, focus, still, posters. */
    fun sOpt(k: String): String {
        val o = me?.optJSONObject("sight_opts")
        val d = mapOf("size" to "large", "screen" to "dark", "video" to "1", "focus" to "1", "still" to "1", "posters" to "1")
        val v = o?.opt(k) ?: return d[k] ?: ""
        return when (v) { true -> "1"; false -> "0"; else -> v.toString() }
    }
    fun sOn(k: String) = sOpt(k).let { it == "1" || it == "true" }
    val watchUI: Boolean get() = sight != "none"
    /** The server has no videos, only sound to listen to (all of it audio description): nothing about pictures, subtitles
     *  or what has description and what hasn't. */
    val audioOnly: Boolean get() = me?.optBoolean("audio_only", false) == true
    /** The video can be played on this phone (full vision, or low vision with the video on). */
    val videoOK: Boolean get() = !audioOnly && role == "watch" && (sight == "full" || (sight == "low" && sOn("video")))

    /** Saves how she sees the screen (or a low-vision setting) on the PC; used at once. */
    private var sightSeq = 0
    fun sightSave(ch: Map<String, String>, msg: String = "") {
        val before = me
        val seq = ++sightSeq
        val m = JSONObject((me ?: JSONObject()).toString())
        val o = m.optJSONObject("sight_opts") ?: JSONObject()
        ch.forEach { (k, v) ->
            when (k) {
                "sight" -> { m.put("sight", v); m.put("sight_chosen", true) }
                "size", "screen" -> o.put(k, v)
                else -> o.put(k, v == "1")
            }
        }
        m.put("sight_opts", o)
        val wasVideo = videoOK
        me = m; Prefs.put("me", m.toString())
        if (msg.isNotEmpty()) say(msg)
        if (wasVideo != videoOK) videoSwitched()
        launchSafe {
            val d = Api.post("/api/play/sight", ch)
            if (seq != sightSeq) return@launchSafe          // pressed again since: only the last answer counts
            if (d.err().isNotEmpty()) {                     // not saved on the PC: back to how it was
                say(d.err())
                val was = videoOK
                me = before; before?.let { Prefs.put("me", it.toString()) }
                if (was != videoOK) videoSwitched()
                return@launchSafe
            }
            if (d.has("sight")) {
                val was = videoOK
                val n = JSONObject((me ?: JSONObject()).toString())
                n.put("sight", d.s("sight")); n.put("sight_chosen", d.b("sight_chosen"))
                d.optJSONObject("sight_opts")?.let { n.put("sight_opts", it) }
                me = n; Prefs.put("me", n.toString())
                if (was != videoOK) videoSwitched()
            }
        }
    }

    /** The video turned on or off (low vision): the phone's choice under Play on follows, and what plays on this
     *  phone carries on from the same place the other way (as on the web page). */
    private fun videoSwitched() {
        val on = videoOK
        var cur: Triple<String, String, Double>? = null
        if (tg == null && on && mode == Mode.AUDIO) loc?.let { if (it.ready) cur = Triple(it.item, it.title, exo.currentPosition / 1000.0) }
        if (tg == null && !on && mode == Mode.VIDEO) vd?.let { cur = Triple(it.item, it.title, exo.currentPosition / 1000.0) }
        if (dev == "__video" && !on) dev = "__local" else if (dev == "__local" && on) dev = "__video"
        Prefs.dev = dev
        launchSafe { loadDevices(false) }
        cur?.let { (id, t, at) -> if (on) videoStart(id, t, false, at = at) else listenStart(id, t, false, at = at) }
    }
    var message by mutableStateOf("")
    var announcer: ((String) -> Unit)? = null
    var foreground = false
    /** A Google TV / Android TV: the remote's arrows, a menu down the side, and "This TV" instead of "This phone". */
    var isTv = false
    val here: String get() = if (isTv) "This TV" else "This phone"
    private val devName: String get() = if (isTv) "TV" else "phone"
    var tick by mutableStateOf(0)                 // changes every second, so "Now playing" stays up to date
    var offline by mutableStateOf(false)           // couldn't reach the PC: only what's downloaded

    const val NO_AD = "No audio description – playing the soundtrack."

    // ---------------------------------------------------------------- what the car asks and is told
    /** Android Auto connected (and for 10 minutes after): what it asks for and what the phone tells it go to the PC's
     *  log, kept while there's no connection - to see what closes its controls. */
    var carOn = false
    private var carOffAt = 0L
    private val carLines = mutableListOf<String>()
    private var carFlushing = false
    fun carSeen(on: Boolean, who: String) {
        if (on && carOn) return
        if (on) carOn = true else { carOn = false; carOffAt = SystemClock.elapsedRealtime() }
        carLog(if (on) "the car connected ($who) - app ${Update.mine}" else "the car disconnected ($who)", force = true)
    }
    fun carLog(msg: String, force: Boolean = false) {
        // (in the car, playing together, and on a TV playing something: what the player does, for the PC's log - where a
        // pause or a skip came from can be told)
        if (!force && !carOn && SystemClock.elapsedRealtime() - carOffAt > 600_000 && tg == null && !(isTv && mode != Mode.NONE)) return
        val at = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        synchronized(carLines) { carLines.add("$at $msg"); while (carLines.size > 300) carLines.removeAt(0) }
        carFlush()
    }
    private fun carFlush() {
        if (carFlushing) return
        carFlushing = true
        scope.launch {
            try {
                delay(3000)
                while (true) {
                    val batch = synchronized(carLines) { carLines.take(40) }
                    if (batch.isEmpty()) break
                    val ok = try { Api.post("/api/play/clientlog", mapOf("app" to (if (isTv) "Android TV app " else "Android app ") + Update.mine, "msg" to batch.joinToString("\n"))); true }
                        catch (e: Exception) { false }
                    if (!ok) { delay(15_000); continue }
                    synchronized(carLines) { repeat(batch.size) { if (carLines.isNotEmpty()) carLines.removeAt(0) } }
                }
            } finally { carFlushing = false }
        }
    }
    private fun stateName(s: Int) = when (s) { Player.STATE_IDLE -> "idle"; Player.STATE_BUFFERING -> "loading"; Player.STATE_READY -> "ready"; Player.STATE_ENDED -> "ended"; else -> "$s" }

    fun say(t: String) {
        if (t.isEmpty()) return
        message = t
        // "Playing." / "Paused.": said by the "Playing" / "Paused" line on the screen (a polite live region)
        if (t == "Playing." || t == "Paused.") return
        // Android 16 on: said by a line on the screen that TalkBack reads when it changes (the old way of telling
        // TalkBack is on its way out); before that, told to TalkBack straight
        if (android.os.Build.VERSION.SDK_INT >= 36) { spokenSeq++; spoken = t; return }
        announcer?.invoke(t)
    }
    /** What TalkBack is to say next (Android 16 on), and a count so the same words twice are said twice. */
    var spoken by mutableStateOf("")
    var spokenSeq by mutableStateOf(0)

    /** Shown, not spoken (a live region on the screen says it). */
    fun show(t: String) { if (t.isNotEmpty()) message = t }

    fun launchSafe(block: suspend CoroutineScope.() -> Unit): Job = scope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            if (e.login) signedOut(e.message ?: "Please sign in.") else say(e.message ?: "Something went wrong.")
        } catch (e: Exception) {
            say("Something went wrong: ${e.message}")
        }
    }

    private var ticking = false
    /** The once-a-second loop (the place saved every 30 seconds, the sleep timer): started by the app, or by the
     *  playback service when the car (or a headset) starts something without the app being opened. Only once. */
    fun startTicker() {
        if (ticking) return
        ticking = true
        scope.launch {
            while (true) {
                delay(1000)
                try { everySecond() } catch (e: CancellationException) { throw e } catch (e: Exception) { }
            }
        }
    }

    private var started = false
    fun boot() {
        screen = "boot"
        startTicker()
        if (!started) {
            started = true
            scope.launch {
                var n = 0
                while (true) {
                    delay(5000); n++
                    try {
                        if (foreground && screen == "main") { pollInvites(); if (!isPhone && dev.isNotEmpty()) refreshTv() }
                        // in the background (while Android keeps the app running): every 10 seconds, for invitations
                        else if (!foreground && screen == "main" && tg == null && n % 2 == 0) pollInvites()
                    } catch (e: ApiError) {
                        if (e.login) signedOut(e.message ?: "")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) { }
                }
            }
        }
        if (Api.base().isEmpty()) { screen = "server"; return }
        scope.launch {
            try {
                Api.active = Api.chooseAddress(!onMobileData)
                val m = try {
                    Api.get("/api/play/me")
                } catch (e: ApiError) {
                    if (e.login || !Api.atHome) throw e
                    Api.active = ""; Api.get("/api/play/me")            // the home address didn't answer after all
                }
                Api.rememberServer(m)
                if (!m.b("signed_in") || Prefs.token.isEmpty()) { me = m; screen = "signin"; return@launch }
                if (!Api.hasLanKey) scope.launch { Api.fetchLanKey() }       // signed in before the PC gave keys
                me = m
                Prefs.put("me", m.toString())
                offline = false
                screen = "main"
                Offline.resume()
                scope.launch { flushPlaces() }
                loadDevices(false)
                if (stack.isEmpty()) openList(if (what == "books") "books_continue" else "continue_$what", quiet = true)
                pollInvites()
                if (joinWhenReady.isNotEmpty()) { val r = joinWhenReady; joinWhenReady = ""; TogetherNote.cancel(r); tgJoin(r) }
                castWhenReady?.let { castWhenReady = null; castPlay(it) }
                if (isTv) TvLink.start(PlayerHolder.app)
            } catch (e: ApiError) {
                if (e.login) { screen = "signin" }
                else if (Prefs.token.isNotEmpty() && Offline.items.any { it.done }) {
                    // no connection to the PC: what's downloaded still plays
                    me = try { JSONObject(Prefs.str("me", "{}")) } catch (x: Exception) { JSONObject() }
                    offline = true
                    screen = "main"
                    openList("downloads", title = "Downloads", quiet = true)
                    say("Can't reach the PC - here is what's downloaded.")
                } else { bootError = e.message ?: ""; screen = "server" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                bootError = "Something went wrong: ${e.message}"; screen = "server"
            }
        }
    }

    fun signedOut(msg: String) {
        if (tg != null) { tgJob?.cancel(); tg = null; inviting = null; stopPhone(true) }   // play together can't go on signed out (and its beats would sign out again)
        Prefs.token = ""
        Api.forgetLanKey()
        me = null
        Admin.open = false
        say(msg)
        screen = "signin"
    }

    fun signIn(user: String, pw: String) = launchSafe {
        say("Signing in…")
        val d = Api.post("/api/play/login", mapOf("user" to user, "password" to pw, "app" to "1"))
        if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
        Prefs.token = d.s("token")
        Api.forgetLanKey()
        if (!Api.atHome) Api.rememberLanKey(d)                 // (on a home address: fetched over the address typed in)
        say(d.s("message"))
        boot()
    }

    fun signOut() = launchSafe {
        if (tg != null) tgLeave(true)
        stopPhone(true)
        if (isTv) TvLink.bye()
        try { Api.post("/api/play/logout", emptyMap()) } catch (e: ApiError) { }
        Prefs.token = ""
        Api.forgetLanKey()
        me = null
        Admin.open = false
        stack.clear()
        screen = "signin"
    }

    // ---------------------------------------------------------------- where it plays
    data class Dev(val id: String, val name: String, val pair: Boolean = false, val last: Long = 0)
    var pairAsk by mutableStateOf<Dev?>(null)        // an Apple TV showing its code: type it in
    var devices by mutableStateOf(listOf<Dev>())
    var devHelp by mutableStateOf("")
    var dev by mutableStateOf(Prefs.dev)
    val isPhone: Boolean get() = dev == "__local" || dev == "__video"
    /** A Chromecast or Google TV found on the phone's own network (Google Cast). */
    val isCast: Boolean get() = dev.startsWith("cast:")

    private var adtvIps = setOf<String>()      // the addresses of the TVs with the AD Player on them (from the PC's list)

    suspend fun loadDevices(announce: Boolean) {
        val phones = mutableListOf<Dev>()
        if (videoOK) phones.add(Dev("__video", "$here - the video"))
        phones.add(Dev("__local", if (audioOnly) here else "$here - just the audio"))
        var tvs = listOf<Dev>()
        var other = ""
        try {
            val d = Api.get("/api/play/devices")
            if (d.err().isNotEmpty()) devHelp = d.err()
            adtvIps = d.optJSONArray("devices").objs().filter { it.b("adplayer") && it.s("ip").isNotEmpty() }.map { it.s("ip") }.toSet()
            tvs = d.optJSONArray("devices").objs().map {
                Dev(it.s("id"), it.s("name") + (if (it.s("playing").isNotEmpty()) " (playing ${it.s("playing")})" else "") +
                    (if (it.b("pair")) " - pair it first" else ""), it.b("pair"), it.optLong("last", 0) * 1000)
            }
            val o = d.optJSONArray("other").strs()
            if (o.isNotEmpty()) other = " Connected but can't be controlled from here: ${o.joinToString(", ")}."
        } catch (e: ApiError) {
            if (e.login) throw e
            devHelp = e.message ?: ""
        }
        // (a TV with the AD Player on it is listed once, as the AD Player: its Cast and DLNA entries are left off)
        val adtvIps = adtvIps
        val adtvNames = tvs.filter { it.id.startsWith("adtv-") }.map { it.name.substringBefore(" – AD Player").lowercase() }.toSet()
        tvs = tvs + Cast.routes.filter { Cast.hostOf(it.first) !in adtvIps && it.second.lowercase() !in adtvNames }.map { Dev("cast:${it.first}", "${it.second} (Cast)") }
        // TVs with DLNA the phone found itself (the ones the PC already lists are left to the PC)
        val pcIds = tvs.map { it.id }.toSet()
        tvs = tvs + Dlna.tvs.filter { it.pcKey !in pcIds && it.host !in adtvIps }.map { Dev("pdlna:${it.udn}", "${it.name} (DLNA)") }
        if (isPDlna && pd != null && tvs.none { it.id == dev }) tvs = tvs + Dev(dev, "${pd?.tv?.name ?: "TV"} (DLNA)")   // (playing: kept while the list catches up)
        castHook(); pdHook(); Dlna.scan(announce)
        if (isCast && cst != null && tvs.none { it.id == dev }) tvs = tvs + Dev(dev, "${Cast.name()} (Cast)")   // (casting: kept while the list catches up)
        val used = usedDevs()
        devices = (tvs + phones).withIndex().sortedWith(compareByDescending<IndexedValue<Dev>> { maxOf(it.value.last, used.optLong(it.value.id, 0)) }
            .thenBy { it.index }).map { it.value }          // the ones used last come first
        // a TV the phone finds itself (DLNA or Cast) is chosen again when it turns up: it isn't in the list until the
        // phone's first search for it is over (up to 15 seconds after the app opens)
        val t = System.currentTimeMillis()
        if (pdWant.isEmpty() && pdWantUntil == 0L && (Prefs.dev.startsWith("pdlna:") || Prefs.dev.startsWith("cast:")) && dev == Prefs.dev) {
            pdWant = Prefs.dev; pdWantUntil = t + 15_000
        }
        if (pdWantUntil == 0L) pdWantUntil = 1L
        val want = if (pdWant.isNotEmpty() && devices.any { it.id == pdWant }) pdWant else dev.ifEmpty { Prefs.dev }
        if (t > pdWantUntil || devices.any { it.id == pdWant }) pdWant = ""
        dev = when {
            devices.any { it.id == want } -> want
            tvs.isEmpty() -> phones[0].id
            else -> devices[0].id
        }
        if (pdWant.isEmpty()) Prefs.dev = dev
        if (tvs.isEmpty()) devHelp = "No TV found - it plays on this phone. For a TV, open the AD Player (or Moonfin or Emby) on it once, then press Refresh TV list.$other"
        else if (devHelp.isEmpty() || devHelp.startsWith("No TV")) devHelp = (if (tvs.size > 1) "${tvs.size} TVs found." else "") + other
        if (announce) say(if (tvs.isEmpty()) "No TV found. It will play on this phone." else "${tvs.size} TV${if (tvs.size > 1) "s" else ""} found. Playing on ${devices.first { it.id == dev }.name}.")
        if (!isPhone) refreshTv()
    }

    fun refreshDevices() = launchSafe { loadDevices(true) }

    /** An Apple TV is paired with the PC once: the TV shows a code, she types it in. */
    fun pairStart(d: Dev) = launchSafe {
        say("Asking ${d.name.substringBefore(" - pair")} for a code…")
        val r = Api.post("/api/play/pair", mapOf("device" to d.id))
        if (r.err().isNotEmpty()) { say(r.err()); return@launchSafe }
        say(r.s("message")); pairAsk = d
    }

    fun pairFinish(pin: String) {
        val d = pairAsk ?: return
        pairAsk = null
        launchSafe {
            val r = Api.post("/api/play/pair", mapOf("device" to d.id, "pin" to pin))
            say(r.err().ifEmpty { r.s("message") })
            loadDevices(false)
            if (r.err().isEmpty()) devices.firstOrNull { it.id == d.id && !it.pair }?.let { pickDevice(it.id) }
        }
    }

    private fun usedDevs(): JSONObject = try { JSONObject(Prefs.str("dev_used", "{}")) } catch (e: Exception) { JSONObject() }

    fun pickDevice(id: String) {
        val d = devices.firstOrNull { it.id == id }
        if (d?.pair == true) { pairStart(d); return }
        try { Prefs.put("dev_used", usedDevs().put(id, System.currentTimeMillis()).toString()) } catch (e: Exception) { }
        if (isPhone && id != dev) {
            if (tg != null) tgLeave(true)
            stopPhone(true)
        }
        dev = id
        Prefs.dev = id
        pdWant = ""                  // (her choice now, not the TV from last time)
        if (!isPhone) launchSafe { refreshTv() }
    }

    // ---------------------------------------------------------------- lists
    data class View(val kind: String, val parent: String = "", val title: String = "", val q: String = "", val item: Item? = null, val nav: Boolean = false)

    var what by mutableStateOf(Prefs.what)
    val stack = mutableStateListOf<View>()
    var items by mutableStateOf<List<Item>?>(null)
    var listError by mutableStateOf("")
    var azGo by mutableStateOf(-1)            // a letter chosen in the no-vision layout: the place of its first title in the list
    var azSaid = ""
    var browse by mutableStateOf(false)          // looking for something else while something plays
    private var listGen = 0

    val TITLES = mapOf(
        "continue_shows" to "Shows in progress", "continue_movies" to "Movies in progress",
        "shows" to "Shows with audio description", "movies" to "Movies with audio description",
        "favorites_shows" to "Favorite shows", "favorites_movies" to "Favorite movies",
        "noad_shows" to "Shows without audio description", "noad_movies" to "Movies without audio description",
        "requests" to "Requests for audio description",
        "books_continue" to "Continue listening", "books_all" to "All audiobooks", "books_series" to "Audiobook series",
        "books_authors" to "Audiobook authors"
    )

    fun pickWhat(w: String) {
        what = w
        Prefs.what = w
        openList(if (w == "books") "books_continue" else "continue_$w", quiet = true)
    }

    fun openList(kind: String, parent: String = "", title: String? = null, q: String = "", quiet: Boolean = false) {
        stack.clear()
        stack.add(View(kind, parent, title ?: (if (audioOnly && kind == "shows") "Shows" else if (audioOnly && kind == "movies") "Movies" else TITLES[kind]) ?: "", q, nav = !quiet))
        load(!quiet)
    }

    /** With no vision, a list she opened is a screen of its own (as on the iPhone): Play on, the lists and You step
     *  aside, Back comes first. What's in progress, which opens by itself, stays part of Home. */
    val ownScreen: Boolean get() = !watchUI && (stack.size > 1 || stack.firstOrNull()?.nav == true)

    /** Back to Home: what's in progress for the kind picked. */
    fun home() = openList(if (what == "books") "books_continue" else "continue_$what", quiet = true)

    fun push(v: View) { stack.add(v); load(true) }

    fun back(): Boolean {
        if (stack.size > 1) { stack.removeAt(stack.lastIndex); load(false); return true }
        return false
    }

    fun search(q: String) {
        if (q.isBlank()) { say("Type something to search for."); return }
        if (what == "books") openList("books_search", "", "Audiobooks matching $q", q)
        else openList("search_$what", "", (if (what == "movies") "Movies" else "Shows") + " matching $q", q)
    }

    fun load(announce: Boolean) {
        val v = stack.lastOrNull() ?: return
        val gen = ++listGen
        items = null
        listError = ""
        if (v.kind == "detail") { items = emptyList(); loadSeasons(v, gen); return }
        if (v.kind == "downloads" || v.kind == "about" || v.kind == "lists_prefs" || v.kind == "sound_prefs" || v.kind == "history" || v.kind == "stats") { items = emptyList(); return }
        scope.launch {
            try {
                val url = if (v.kind.startsWith("books_"))
                    "/api/play/books/list?kind=${v.kind}&parent=${enc(v.parent)}&q=${enc(v.q)}"
                else "/api/play/list?kind=${v.kind}&device=${enc(dev)}&parent=${enc(v.parent)}&q=${enc(v.q)}" + (if (v.kind.startsWith("search")) SearchF.query() else "")
                val d = Api.get(url)
                if (gen != listGen) return@launch
                if (d.err().isNotEmpty()) { listError = d.err(); items = emptyList(); if (announce) say(d.err()); return@launch }
                val list = d.optJSONArray("items").objs().map { Item(it) }
                items = list
                if (announce) say(if (list.isEmpty()) "Nothing found." else "${list.size} item${if (list.size == 1) "" else "s"}.")
            } catch (e: ApiError) {
                if (gen != listGen) return@launch
                if (e.login) { signedOut(e.message ?: ""); return@launch }
                listError = e.message ?: ""
                items = emptyList()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (gen == listGen) { listError = "Something went wrong: ${e.message}"; items = emptyList() }
            }
        }
    }

    // ---------------------------------------------------------------- the episode playing: its season
    /** The show and season of the episode playing (for "Back to ..." and where a finished one leaves you). */
    data class EpInfo(val id: String, val seriesId: String, val seasonId: String, val series: String, val season: String) {
        val backLabel get() = "Back to " + (if (series.isNotEmpty()) "$series, " else "") + season
    }
    var npEp by mutableStateOf<EpInfo?>(null)
    var npLast: EpInfo? = null
    /** Until when something new is being started (a stop then isn't the episode ending). */
    var npGoing = 0L
    private var npEpFor = ""
    /** The row to put the screen reader on once its list is shown. */
    var focusId by mutableStateOf("")

    fun playingItemId(): String? = vd?.item ?: loc?.item ?: tvStatus?.takeIf { !isPhone && it.b("playing") }?.s("item_id")?.ifEmpty { null }

    fun npEpSync(id: String?) {
        if (id == null) { npEp = null; npEpFor = ""; return }
        if (id == npEpFor) return
        npEpFor = id; npEp = null
        launchSafe {
            val d = Api.get("/api/play/info?id=${enc(id)}")
            if (npEpFor != id) return@launchSafe
            if (d.err().isNotEmpty() || d.s("type") != "Episode" || d.s("season_id").isEmpty() || d.s("series_id").isEmpty()) { npLast = null; return@launchSafe }
            val se = d.optInt("se", -1)
            val e = EpInfo(id, d.s("series_id"), d.s("season_id"), d.s("series_name"), d.s("season_name").ifEmpty { if (se >= 0) "Season $se" else "the season" })
            npEp = e; npLast = e
        }
    }

    /** That season's episodes (under the show's seasons), the episode picked out; what plays carries on. */
    fun seasonGo(e: EpInfo) {
        stack.clear()
        stack.add(View("seasons", e.seriesId, e.series.ifEmpty { "The show" } + " seasons"))
        stack.add(View("episodes", e.seasonId, (if (e.series.isNotEmpty()) "${e.series}, " else "") + e.season))
        focusId = e.id
        browse = true
        load(false)
    }

    private fun npStarting() { npLast = null; npGoing = System.currentTimeMillis() + 3000 }

    /** Playing alone on this phone: play together from where it is now. */
    fun npTogether() {
        if (tg != null) return
        val pos = exo.currentPosition / 1000.0
        val v = vd; val l = loc; val b = bk
        fun cur(id: String, label: String) = Item(JSONObject().put("id", id).put("label", label).put("resume_ticks", (pos * 1e7).toLong()))
        when {
            v != null || (b != null && b.ready && mode == Mode.BOOK) -> tgTakeAlong()      // carries on here, no pause
            l != null -> tgStartVideo(cur(l.item, l.title), true)
            b != null -> tgStartBook(b.id, b.title, false, bookPos())
            else -> say("Nothing is playing on this phone.")
        }
    }

    // a show's page: its seasons, then the episodes of the chosen one
    var seasons by mutableStateOf(listOf<Item>())
    var seasonIdx by mutableStateOf(-1)
    var episodes by mutableStateOf<List<Item>?>(null)

    private fun loadSeasons(v: View, gen: Int) {
        seasons = emptyList(); seasonIdx = -1; episodes = null
        val it = v.item ?: return
        if (it.type != "Series") return
        launchSafe {
            val d = Api.get("/api/play/list?kind=seasons&parent=${enc(it.id)}")
            if (gen != listGen) return@launchSafe
            val ss = d.optJSONArray("items").objs().map { x -> Item(x) }
            seasons = ss
            if (ss.isEmpty()) { episodes = emptyList(); return@launchSafe }
            val want = Prefs.str("season_${it.id}")
            var pick = ss.indexOfFirst { s -> s.id == want }
            if (pick < 0) pick = ss.indexOfFirst { s -> !s.played }.let { i -> if (i < 0) 0 else i }
            pickSeason(pick)
        }
    }

    fun pickSeason(i: Int) {
        val v = stack.lastOrNull() ?: return
        val s = seasons.getOrNull(i) ?: return
        seasonIdx = i
        Prefs.put("season_${v.item?.id}", s.id)
        episodes = null
        val gen = listGen
        launchSafe {
            val d = Api.get("/api/play/list?kind=episodes&parent=${enc(s.id)}")
            if (gen == listGen) episodes = d.optJSONArray("items").objs().map { Item(it) }
        }
    }

    fun openItem(it: Item) {
        when (it.type) {
            "Series", "Movie" -> push(View("detail", title = it.name, item = it))
            "Season" -> push(View("episodes", it.id, (stack.lastOrNull()?.title ?: "").removeSuffix(" seasons") + ", " + it.label))
            "NewEpisodes" -> push(View("new_eps", it.id, "${it.label}, new with description", it.since.toString()))
            "BookSeries" -> push(View("books_inseries", it.id, it.label))
            "BookAuthor" -> push(View("books_byauthor", it.id, it.label))
            "Book" -> bookPlay(it, true, null)
            "Chapter" -> bookPlay(it, false, it.start)
            "Request" -> {}
            else -> start(it, it.resume.isNotEmpty())
        }
    }

    fun toggleFavorite(it: Item) = launchSafe {
        val d = Api.post("/api/play/favorite", mapOf("item" to it.id, "on" to if (it.favorite) "0" else "1"))
        if (d.err().isNotEmpty()) say(d.err()) else { it.favorite = !it.favorite; say(d.s("message")) }
    }

    fun askForAd(it: Item) = launchSafe {
        val d = Api.post("/api/play/request", mapOf("item" to it.id))
        if (d.err().isNotEmpty()) say(d.err()) else { it.requested = true; say(d.s("message")) }
    }

    // ---------------------------------------------------------------- what plays
    enum class Mode { NONE, AUDIO, VIDEO, BOOK }
    var mode by mutableStateOf(Mode.NONE)
    var mediaReady by mutableStateOf(false)
    var fullscreen by mutableStateOf(false)

    class Loc(val item: String, var title: String, val tg: Boolean) {
        var ready = false; var progress = 0; var hasNext = false; var hasAd = true
        var away = false                // the PC says this phone is away from home (the audio quality setting applies)
        var resumeS = 0.0; var runtime = 0.0; var job = ""; var seeking = false; var local = false
        /** Playing together: made on the go from this second of the video (the player's time starts there). */
        var off = 0.0
        /** The sound track chosen for it (null: by this person's settings). */
        var aidx: Int? = null
    }
    class Vid(val item: String, var title: String, val tg: Boolean) {
        var tok = ""; var hasNext = false; var runtime = 0.0; var mbps = 0.0
        var aidx: Int? = null; var sidx: Int = -1                  // the sound track and subtitles it plays with (-1 = no subtitles)
        var adIdx: Int? = null                                      // the AD track's (null: it has none)
        var direct = false                                          // the film's own file (not made by Emby)
    }

    // ---------------------------------------------------------------- the film's own file (direct play)
    /** Titles whose file didn't play here as it is (this time the app runs): Emby makes them instead. */
    private val directOff = java.util.Collections.synchronizedSet(HashSet<String>())
    /** The sound track to pick in the file once the player has read it: (its place among the file's sound tracks, how
     *  many there are, its name) - and whether to show the PC's subtitles (null: nothing waiting). */
    private var pendingPick: Triple<Int, Int, String>? = null
    private var pendingSub = false

    /** Picks the sound track (and the PC's subtitles, or none of the file's own) when the file's tracks are known. */
    private fun applyPick(tracks: androidx.media3.common.Tracks) {
        val p = pendingPick ?: return
        val aud = tracks.groups.filter { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO }
        if (aud.isEmpty()) return
        pendingPick = null
        val (n, count, label) = p
        val g = (if (aud.size == count) aud.getOrNull(n) else null)
            ?: aud.firstOrNull { label.isNotEmpty() && it.getTrackFormat(0).label == label }
            ?: aud.getOrNull(n)
        val b = exo.trackSelectionParameters.buildUpon()
        if (g != null) b.setOverrideForType(androidx.media3.common.TrackSelectionOverride(g.mediaTrackGroup, 0))
        // subtitles: only the ones the PC gives (word subtitles chosen in Audio and subtitles), never the file's own
        val side = tracks.groups.firstOrNull { it.type == androidx.media3.common.C.TRACK_TYPE_TEXT && it.getTrackFormat(0).id?.contains("adplayer-sub") == true }
        if (pendingSub && side != null) b.setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(androidx.media3.common.TrackSelectionOverride(side.mediaTrackGroup, 0))
        else b.setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, true)
        exo.trackSelectionParameters = b.build()
    }

    /** Plays what the PC answered: the file itself (picking its sound track) or Emby's stream. */
    private fun playVideoAnswer(v: Vid, d: JSONObject, pos: Double, play: Boolean) {
        val dir = d.optJSONObject("direct")
        v.direct = dir != null
        if (dir != null) {
            playUrl(dir.s("url"), v.title, "", pos, play, d.s("sub_vtt"))
            pendingPick = Triple(dir.optInt("audio_n", 0), dir.optInt("audio_count", 0), dir.s("audio_label"))
            pendingSub = d.s("sub_vtt").isNotEmpty()
            applyPick(exo.currentTracks)
        } else playUrl(d.s("url"), v.title, "", pos, play, d.s("sub_vtt"))
    }

    // ---------------------------------------------------------------- sound track and subtitles (as on the web page)
    /** The sound track and subtitles chosen for a video (kept on the phone): (sound track or null = the usual, subtitles or null = off). */
    fun trkGet(id: String): Pair<Int?, Int?> {
        val v = Prefs.str("trk_$id").split(",")
        return v.getOrNull(0)?.toIntOrNull() to v.getOrNull(1)?.toIntOrNull()
    }
    fun trkSet(id: String, a: Int?, s: Int?) = Prefs.put("trk_$id", "${a ?: ""},${s ?: ""}")

    /** The tracks of what's playing: what the PC says it has, and what it plays with now. */
    // (a title's sound tracks and subtitles, kept a while: fetched when its video starts, so Audio and subtitles opens at once)
    private val trackCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, JSONObject>>()
    suspend fun tracksOf(id: String): JSONObject {
        trackCache[id]?.let { (t, j) -> if (System.currentTimeMillis() - t < 60_000) return j }
        val j = Api.get("/api/play/tracks?id=${enc(id)}")
        if (j.err().isEmpty()) trackCache[id] = System.currentTimeMillis() to j
        return j
    }
    /** The sound track it starts with when none was picked for it: by this person's settings, as the PC says. */
    fun trkStart(j: JSONObject): Int? = listOf("start_index", "ad_index", "main_index").firstNotNullOfOrNull { k -> if (j.has(k) && !j.isNull(k)) j.optInt(k) else null }

    /** What it plays with now, or will: (sound track, subtitles; -1 = none). */
    fun trkNow(id: String, j: JSONObject): Pair<Int?, Int> {
        val v = vd?.takeIf { it.item == id && it.tok.isNotEmpty() }
        val (pa, ps) = if (v != null) v.aidx to v.sidx else trkGet(id)
        val a = pa?.takeIf { x -> j.optJSONArray("audio").objs().any { it.optInt("index") == x } } ?: trkStart(j)
        return a to (ps?.takeIf { x -> j.optJSONArray("subs").objs().any { it.optInt("index") == x } } ?: -1)
    }

    /** A sound track or subtitles picked on a title's page: kept for it, and changed at once when it's playing. */
    fun trkPick(id: String, a: Int?, s: Int?) {
        val (oa, os) = trkGet(id)
        val v = vd?.takeIf { it.item == id }
        val onTv = mode == Mode.NONE && !isPhone && tvItem() == id
        if (v != null && mode == Mode.VIDEO) trkUse(id, a ?: v.aidx, s ?: v.sidx)
        else if (onTv || (mode == Mode.AUDIO && loc?.item == id)) trkUse(id, a ?: oa, s ?: os ?: -1)
        else trkSet(id, a ?: oa, s ?: os)
    }

    fun prefetchTracks(id: String) = scope.launch { runCatching { tracksOf(id) } }

    /** Use the sound track / subtitles picked in the Audio and subtitles box (what plays on this phone starts again
     *  where it was; on a TV the PC switches them). */
    fun trkUse(id: String, a: Int?, s: Int) {
        val (oa, os) = trkGet(id)
        trkSet(id, a ?: oa, s)
        val v = vd
        val t = tg
        if (t != null && mode == Mode.VIDEO && v != null && v.item == id) {
            // playing together: this phone loads again; the others wait for it, then all go on at the same moment
            if (a == v.aidx && s == v.sidx) return
            t.aidx = a; t.sidx = s
            say("Changing the " + (if (a != v.aidx) "sound track" else "subtitles") + " - the others wait a moment…")
            tgControl("reload")
            tgStopTimers(t); t.readyIseq = -1
            videoStart(v.item, v.title, false, tgPos = mTime())
            return
        }
        if (mode == Mode.VIDEO && v != null && v.item == id) {
            if (a == v.aidx && s == v.sidx) return
            say("Changing the " + (if (a != v.aidx) "sound track" else "subtitles") + "…")
            videoStart(v.item, v.title, false, at = exo.currentPosition / 1000.0)
            return
        }
        val l = loc
        if (mode == Mode.AUDIO && l != null && l.item == id) {
            // (just the sound: made again with that one, from the same place; a downloaded one has only the one it was made with)
            if (l.tg || l.local || a == null || a == l.aidx) return
            say("Changing the sound track…")
            listenStart(l.item, l.title, false, at = exo.currentPosition / 1000.0)
            return
        }
        if (mode == Mode.NONE && !isPhone) launchSafe {
            if (a != null && a != oa) { val d = Api.post("/api/play/cmd", mapOf("device" to dev, "cmd" to "audio:$a")); say(d.err().ifEmpty { d.s("message") }) }
            if (s != os) { val d = Api.post("/api/play/cmd", mapOf("device" to dev, "cmd" to "sub:$s")); say(d.err().ifEmpty { d.s("message") }) }
            delay(1500); refreshTv()
        }
    }
    /** A book's part: a chapter (num, out of "of") or the opening / end credits (no number). "known": the PC said
     *  which (an older one numbers every part). */
    data class Ch(val start: Double, val end: Double, val title: String, val num: Int? = null, val of: Int = 0, val known: Boolean = false) {
        companion object {
            fun of(o: JSONObject) = Ch(o.d("start"), o.d("end"), o.s("title"),
                if (o.has("num") && !o.isNull("num")) o.optInt("num") else null, o.optInt("of", 0), o.has("num") || o.optBoolean("credits"))
        }
    }

    /** A book's chapters with no numbers from the PC (a copy downloaded before it gave them): numbered here the PC's
     *  way - the opening / end credits ("Opening Credits", "Intro", "Outro"; or a first / last part under a minute or
     *  so named only by a number) get no number, the rest are 1, 2, 3; a part named only by its number is "Chapter 1"... */
    fun numbered(chs: List<Ch>, dur: Double): List<Ch> {
        val n = chs.size
        if (n == 0 || chs.any { it.known }) return chs
        fun creditsTitle(t: String): Boolean {
            val l = t.trim().lowercase()
            return Regex("\\b(?:opening|open|beginning|closing|end|ending|final)\\s+credits?\\b").containsMatchIn(l) ||
                Regex("^\\W*(?:\\d+\\W*)?(?:credits?|intro|outro|audible\\s+intro|audible\\s+outro)\\W*$").matches(l)
        }
        val generic = Regex("^\\s*(?:chapter|chap\\.?|track|ch\\.?)?\\s*0*\\d{1,3}\\s*$", RegexOption.IGNORE_CASE)
        fun len(i: Int): Double {
            val st = chs[i].start
            val e = chs[i].end.takeIf { it > st } ?: if (i + 1 < n) chs[i + 1].start else dur
            return max(0.0, e - st)
        }
        val credits = BooleanArray(n) { creditsTitle(chs[it].title) }
        val byLen = BooleanArray(n)
        if (n >= 3) {
            if (!credits[0] && generic.matches(chs[0].title) && len(0) < 75.0) { credits[0] = true; byLen[0] = true }
            if (!credits[n - 1] && generic.matches(chs[n - 1].title) && len(n - 1) < 90.0) { credits[n - 1] = true; byLen[n - 1] = true }
        }
        val total = credits.count { !it }
        var k = 0
        return chs.mapIndexed { i, c ->
            if (credits[i]) c.copy(title = if (byLen[i]) (if (i == 0) "Opening credits" else "End credits") else c.title, num = null, of = 0, known = true)
            else { k++; c.copy(title = if (generic.matches(c.title)) "Chapter $k" else c.title, num = k, of = total, known = true) }
        }
    }

    /** "Chapter 3 of 20" (or "Opening credits", with no number). */
    fun chShort(ch: List<Ch>, i: Int): String {
        val c = ch.getOrNull(i) ?: return ""
        if (!c.known) return "Chapter ${i + 1} of ${ch.size}"
        return if (c.num == null) c.title else "Chapter ${c.num} of ${c.of}"
    }

    /** As said: "Chapter 3 of 20: The Title." - "Opening credits." */
    fun chName(ch: List<Ch>, i: Int): String {
        val c = ch.getOrNull(i) ?: return ""
        if (c.known && c.num == null) return "${c.title}."
        val short = chShort(ch, i)
        return if (Regex("^chapter\\s+\\d+$", RegexOption.IGNORE_CASE).matches(c.title.trim())) "$short." else "$short: ${c.title}."
    }
    data class Tr(val start: Double, val duration: Double, val url: String)
    class Bk(val id: String, var title: String, val tg: Boolean) {
        var author = ""; var duration = 0.0; var chapters = listOf<Ch>(); var tracks = listOf<Tr>(); var ready = false
        var sleep = "off"; var sleepAt = 0L; var sleepPos = -1.0
        var offline = false             // playing the copy downloaded onto the phone
        var stereo = false              // the PC's stereo copy (the book's own sound didn't play here)
        var away = false                // the PC says this phone is away from home (the audio quality setting applies)
    }

    var loc by mutableStateOf<Loc?>(null)
    var vd by mutableStateOf<Vid?>(null)
    var bk by mutableStateOf<Bk?>(null)
    private var lastSave = 0L

    fun start(it: Item, resume: Boolean, together: Boolean = false) {
        npStarting()
        browse = false
        Api.asPass = ""                 // (her own choice on this TV: played as whoever is signed in here)
        if (rc != null) rcClose(quiet = true)
        if (together) { phoneForTogether(); tgStartVideo(it, resume); return }
        if (tg != null) tgLeave(true)
        when (if (dev == "__video" && it.audioOnly) "__local" else dev) {
            "__video" -> videoStart(it.id, it.label, resume, hint = it.resumeTicks / 1e7)
            "__local" -> listenStart(it.id, it.label, resume, hint = it.resumeTicks / 1e7, any = it.hasAd == false)
            "" -> say("Choose where to play it first.")
            else -> if (isCast) castStartVideo(it, resume) else if (isPDlna) pdStartVideo(it, resume) else tvStart(it, resume)
        }
    }

    private fun playUrl(url: String, title: String, artist: String, startS: Double, play: Boolean, sub: String = "", art: Uri? = null, mediaId: String = "") {
        if (waiting != null || mode == Mode.AUDIO) carLog("the audio starts: " + (if (url.contains(".m3u8")) "the PC's stream" else "a file on the phone") + " at ${startS.toInt()} s, ${if (play) "playing" else "paused"}")
        waiting = null
        mediaReady = false
        // (a sound track or subtitles picked in a file played before don't carry over)
        pendingPick = null; pendingSub = false
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(androidx.media3.common.C.TRACK_TYPE_AUDIO).clearOverridesOfType(androidx.media3.common.C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, false).build()
        val b = MediaItem.Builder().setUri(Api.url(url))
        if (sub.isNotEmpty()) b.setSubtitleConfigurations(listOf(
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(Api.url(sub))).setMimeType(MimeTypes.TEXT_VTT).setId("adplayer-sub")
                .setSelectionFlags(androidx.media3.common.C.SELECTION_FLAG_DEFAULT).setLanguage("und").build()))
        // its name (and picture) for the car, the lock screen and the notification - always, not only with subtitles (the
        // car had no name to show for a film's or episode's audio, and closed its controls)
        if (mediaId.isNotEmpty()) b.setMediaId(mediaId)
        b.setMediaMetadata(MediaMetadata.Builder().setTitle(title).setDisplayTitle(title).setArtist(artist).setArtworkUri(art).build())
            .setLiveConfiguration(MediaItem.LiveConfiguration.Builder().setMinPlaybackSpeed(1f).setMaxPlaybackSpeed(1f).build())
        if (url.contains(".m3u8")) b.setMimeType(MimeTypes.APPLICATION_M3U8)
        PlayerHolder.soundFor(mode)
        exo.setMediaItem(b.build(), (startS * 1000).toLong().coerceAtLeast(0L))
        exo.setPlaybackSpeed(1f)
        exo.prepare()
        exo.playWhenReady = play
        lastSave = System.currentTimeMillis()
    }

    /** Just the audio (the AD track, or the soundtrack when playing together and there's no AD).
     *  any: she chose one without audio description (its soundtrack is played then). */
    fun listenStart(id: String, label: String, resume: Boolean, tgPos: Double? = null, hint: Double = -1.0, any: Boolean = false, at: Double? = null) {
        val off = Offline.done(id, "audio")
        val hold = tgPos == null && off == null
        // (what played before isn't emptied out first when this one is shown at once: the car's controls stay up)
        stopPhone(true, keep = hold)
        val me = Loc(id, label, tgPos != null)
        loc = me; mode = Mode.AUDIO
        if (!me.tg) noteLast("ad:$id", label)
        if (hold) holdPlace(label, id)
        if (off != null) {                                  // downloaded: play it from the phone
            me.title = off.title; me.hasNext = off.hasNext; me.runtime = off.runtime; me.local = true
            me.resumeS = tgPos ?: at ?: if (resume) (if (off.posAt > 0 || hint <= 0) off.pos else hint) else 0.0
            playUrl(Uri.fromFile(java.io.File(off.file)).toString(), me.title, "Audio description", me.resumeS, !me.tg)
            me.ready = true
            if (!me.tg) say("Playing ${me.title} from the download" + (if (me.resumeS > 5) " from ${fmtTime(me.resumeS)}" else "") + ".")
            if (!me.tg && resume) launchSafe {
                flushPlaces()
                reconcile("video", id, off.pos, off.posAt, me.resumeS, { loc === me }, { exo.currentPosition / 1000.0 },
                    { exo.seekTo((it * 1000).toLong()) }, "/api/play/listen/save")
            }
            return
        }
        if (!me.tg) say("Getting the audio of $label ready…")
        launchSafe {
            flushPlaces()
            // the soundtrack is asked for only when playing together or when she chose one without AD
            val abr = if (me.tg) "" else aqAsk("ad:$id")
            me.aidx = if (me.tg) null else trkGet(id).first
            val ask = mapOf("item" to id, "fmt" to "hls", "any" to if (me.tg || any) "1" else "0", "can" to ffmpegCodecs()) +
                (if (abr.isNotEmpty()) mapOf("abr" to abr) else emptyMap()) +
                (me.aidx?.let { mapOf("aidx" to it.toString()) } ?: emptyMap()) +
                // playing together: made on the go from where everyone is - not the whole video first
                (if (me.tg) mapOf("live" to "1", "from" to (tgPos ?: 0.0).toString()) else emptyMap())
            var d = Api.post("/api/play/listen/prepare", ask)
            if (loc !== me) return@launchSafe
            if (d.err().isNotEmpty() && d.s("id").isEmpty()) { say(d.err()); loc = null; mode = Mode.NONE; return@launchSafe }
            me.title = d.s("title").ifEmpty { label }
            me.away = d.b("away")
            waiting?.let { w -> if (me.title.isNotEmpty() && w.title?.toString() != me.title) { waiting = w.buildUpon().setTitle(me.title).setDisplayTitle(me.title).build(); tick++ } }
            me.hasNext = d.b("has_next")
            me.hasAd = d.boolOrNull("has_ad") != false
            me.runtime = d.d("runtime_ticks") / 1e7
            me.resumeS = tgPos ?: at ?: if (resume) d.d("resume_ticks") / 1e7 else 0.0
            me.job = d.s("id")
            var askedAgain = false
            var fails = 0
            while (true) {
                if (loc !== me) return@launchSafe
                if (d.err().isNotEmpty() && d.s("id").isEmpty() && !askedAgain) {
                    // the PC forgot it (it restarted): ask once more
                    askedAgain = true
                    d = Api.post("/api/play/listen/prepare", ask)
                    if (loc !== me) return@launchSafe
                    if (d.s("id").isNotEmpty()) me.job = d.s("id")
                    continue
                }
                if (d.s("state") == "failed" || d.err().isNotEmpty()) {
                    say(d.err().ifEmpty { "Couldn't get the audio ready." }); loc = null; mode = Mode.NONE; return@launchSafe
                }
                // it starts as soon as it's made a little past where it plays from (playing together: made from there)
                me.off = d.d("from")
                val canStart = d.s("url").isNotEmpty() && (d.s("state") == "ready" ||
                        (d.b("playable") && (me.resumeS <= 5 || me.off + d.d("encoded_s") >= me.resumeS + 15)))
                if (canStart) break
                me.progress = d.i("progress"); me.seeking = d.b("playable") && me.resumeS > 5; tick++
                delay(1000)
                d = try {
                    Api.get("/api/play/listen/job/${me.job}").also { fails = 0 }
                } catch (e: ApiError) {
                    if (e.login) throw e
                    if (++fails >= 15) {
                        if (loc === me) { say("Lost the connection to the PC. Press Play to try again."); loc = null; mode = Mode.NONE }
                        return@launchSafe
                    }
                    continue                                    // the connection dropped: ask again
                }
            }
            me.progress = 100; me.seeking = false; tick++
            // (paused from the car or the lock screen while it got ready: it stays paused)
            val go = !me.tg && (waiting == null || exo.playWhenReady)
            playUrl(d.s("url"), me.title, if (me.hasAd) "Audio description" else "Soundtrack", max(0.0, me.resumeS - me.off), go,
                art = ArtProvider.uri("/api/play/img/${me.item}/Primary"), mediaId = "ad:${me.item}")
            me.ready = true
            if (!me.tg) fetchWhole(me)
            if (!me.tg) say((if (!me.hasAd) "$NO_AD " else "") + "Playing ${me.title} on this phone" + (if (me.resumeS > 5) " from ${fmtTime(me.resumeS)}" else "") + ".")
            else if (!me.hasAd) say(NO_AD)
        }
    }

    /** The video (Emby's stream through the PC), with the normal soundtrack. */
    fun videoStart(id: String, label: String, resume: Boolean, tgPos: Double? = null, hint: Double = -1.0, at: Double? = null, trk: Pair<Int?, Int?>? = null) {
        stopPhone(true)
        val me = Vid(id, label, tgPos != null)
        vd = me; mode = Mode.VIDEO
        if (!me.tg) forgetLast()                                // (a video isn't carried on from a headset or the car)
        val off = Offline.done(id, "video")
        if (off != null) {                                  // downloaded: play it from the phone
            me.title = off.title; me.hasNext = off.hasNext; me.runtime = off.runtime
            val pos = tgPos ?: at ?: if (resume) (if (off.posAt > 0 || hint <= 0) off.pos else hint) else 0.0
            playUrl(Uri.fromFile(java.io.File(off.file)).toString(), me.title, "", pos, !me.tg)
            if (!me.tg) say("Playing ${me.title} from the download" + (if (pos > 5) " from ${fmtTime(pos)}" else "") + ".")
            if (!me.tg && resume) launchSafe {
                flushPlaces()
                reconcile("video", id, off.pos, off.posAt, pos, { vd === me }, { exo.currentPosition / 1000.0 },
                    { exo.seekTo((it * 1000).toLong()) }, "/api/play/listen/save")
            }
            return
        }
        if (!me.tg) say("Getting the video of $label ready…")
        stallTimes.clear()
        launchSafe {
            flushPlaces()
            val d = videoPrepare(id, videoMbps(), if (me.tg) (tg?.aidx to tg?.sidx) else trk ?: trkGet(id), together = me.tg)
            if (vd !== me) return@launchSafe
            if (d.err().isNotEmpty()) { say(d.err()); vd = null; mode = Mode.NONE; return@launchSafe }
            me.tok = d.s("tok"); me.title = d.s("title").ifEmpty { label }; me.hasNext = d.b("has_next")
            me.runtime = d.d("runtime_ticks") / 1e7; me.mbps = d.d("mbps")
            me.aidx = if (d.has("aidx") && !d.isNull("aidx")) d.optInt("aidx") else null
            me.sidx = if (d.has("sidx") && !d.isNull("sidx")) d.optInt("sidx", -1) else -1
            me.adIdx = if (d.has("ad_index") && !d.isNull("ad_index")) d.optInt("ad_index") else null
            val pos = tgPos ?: at ?: if (resume) d.d("resume_ticks") / 1e7 else 0.0
            playVideoAnswer(me, d, pos, !me.tg)
            prefetchTracks(id)
            if (!me.tg) say("Playing ${me.title}" + (if (pos > 5) " from ${fmtTime(pos)}" else "") + ".")
        }
    }

    // ---------------------------------------------------------------- staying up on a phone network
    // 1. The listener's audio is downloaded whole in the background, then played from the phone itself.
    // 2. When the connection drops (or the phone moves between Wi-Fi and mobile data) it carries on by itself.
    // 3. Video quality: chosen, or "Auto", which steps down when the video keeps getting stuck.
    private var wholeJob: Job? = null

    /** Something chosen whose audio the PC is still making: shown already (its title, "Getting the audio ready…"),
     *  playing silence, so the car's controls open and stay up - Pause and Stop work from the start - until the audio
     *  takes over in the same place. (Android Auto closed its controls when there was nothing to show for a few seconds,
     *  and didn't open them again once the sound began.) */
    var waiting: MediaMetadata? = null
        private set

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun holdPlace(title0: String, item: String) {
        // (the car sends only which it is: its name from the car's own list, or "Getting the audio ready" until the PC
        // says - never nothing, or the car shows nothing)
        val title = title0.ifEmpty { CarLibrary.titleOf("ad:$item") }.ifEmpty { "Getting the audio ready…" }
        carLog("shows '$title' as Getting the audio ready (silence)")
        waiting = MediaMetadata.Builder().setTitle(title).setDisplayTitle(title)
            .setArtist("Getting the audio ready…").setSubtitle("Getting the audio ready…")
            .setArtworkUri(ArtProvider.uri("/api/play/img/$item/Primary")).build()
        mediaReady = false
        exo.setMediaSource(androidx.media3.exoplayer.source.SilenceMediaSource.Factory().setDurationUs(6L * 3600 * 1_000_000).createMediaSource())
        exo.prepare()
        exo.playWhenReady = true
    }

    /** It didn't come (couldn't be made, stopped, something else started): the silence goes. */
    private fun dropWait() {
        if (waiting == null) return
        waiting = null
        try { exo.stop(); exo.clearMediaItems() } catch (e: Exception) { }
    }

    private fun fetchWhole(me: Loc) {
        wholeJob?.cancel()
        wholeJob = scope.launch {
            var tries = 0
            while (loc === me && tries < 900) {
                tries++
                try {
                    val j = Api.get("/api/play/listen/job/${me.job}")
                    if (j.s("state") == "failed" || j.err().isNotEmpty()) return@launch   // (the PC forgot it, say)
                    val url = j.s("full_url")
                    if (url.isNotEmpty()) {
                        val f = Downloads.get(Api.url(url), "${me.job}.m4a")
                        if (f != null && loc === me) { switchToLocal(me, f); return@launch }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) { }
                delay(if (tries < 30) 4000L else 15000L)
            }
        }
    }

    private fun switchToLocal(me: Loc, f: java.io.File) {
        if (me.local || mode != Mode.AUDIO) return
        carLog("switches to the whole audio, downloaded to the phone")
        val pos = exo.currentPosition
        val play = exo.playWhenReady
        me.local = true
        mediaReady = false
        val mi = MediaItem.Builder().setUri(Uri.fromFile(f))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(me.title).setArtist(if (me.hasAd) "Audio description" else "Soundtrack").build())
            .build()
        exo.setMediaItem(mi, pos)
        exo.prepare()
        exo.playWhenReady = play
    }

    // Video quality (kept on this device): "res-mbps" (res = the picture's height, 2160 = 4K), "auto" or "orig"
    val qualities: List<Pair<String, String>> = buildList {
        add("auto" to "Auto"); add("orig" to "Original (the file as it is)")
        fun addRes(res: String, l: List<Double>) = l.forEach { m ->
            val n = if (m % 1.0 == 0.0) m.toInt().toString() else m.toString()
            add("$res-$n" to (if (res == "2160") "4K" else "${res}p") + " - " + (if (m >= 1) "$n Mbps" else "${(m * 1000).roundToInt()} kbps"))
        }
        addRes("2160", listOf(200.0, 160.0, 140.0, 120.0, 100.0, 80.0, 60.0, 40.0))
        addRes("1080", listOf(60.0, 50.0, 40.0, 30.0, 25.0, 20.0, 15.0, 12.0, 10.0, 8.0, 6.0, 5.0, 4.0))
        addRes("720", listOf(4.0, 3.0, 2.0, 1.5, 1.0)); addRes("480", listOf(1.0, 0.72, 0.42))
        addRes("360", listOf(0.3)); addRes("240", listOf(0.2)); addRes("144", listOf(0.1))
    }
    private val autoSteps = listOf(15.0, 10.0, 8.0, 6.0, 4.0, 2.5, 1.5, 1.0)
    /** (older choices were a number of megabits - all 1080p or less) */
    private fun qualityKey(q: String): String {
        if (q == "auto" || q == "orig" || q.contains('-')) return q
        val n = q.toDoubleOrNull() ?: return "auto"
        return (if (n >= 4) "1080-" else if (n >= 1) "720-" else "480-") + q
    }
    var quality by mutableStateOf(qualityKey(Prefs.str("quality", "auto")))
    var onMobileData = false
    private val stallTimes = mutableListOf<Long>()
    // Audio quality away from home (kept on this device): "auto", "orig" or a bitrate in kbps - books and a show's audio
    // description. Sent to the PC as abr; it's used only away from home (at home always the original sound). Auto: the
    // original, and one step lower for the rest of that book or show when it keeps stopping to load (aqStep, for aqFor).
    val audioQualities = listOf("auto" to "Auto", "orig" to "Original", "256" to "256 kbps", "192" to "192 kbps",
        "128" to "128 kbps", "96" to "96 kbps", "64" to "64 kbps")
    private val aqRates = listOf("256", "192", "128", "96", "64")
    var audioQuality by mutableStateOf(Prefs.str("aquality", "auto").let { q -> if (audioQualities.any { it.first == q }) q else "auto" })
    private var aqStep = ""; private var aqFor = ""
    fun chooseAudioQuality(q: String) {
        audioQuality = q; Prefs.put("aquality", q)
        say("Audio quality away from home: " + (audioQualities.firstOrNull { it.first == q }?.second ?: q) + ". Used from the next book or show.")
    }
    fun audioQualityLabel(): String = audioQualities.firstOrNull { it.first == audioQuality }?.second ?: "Auto"
    /** What's asked of the PC for this book or show ("" = the original). */
    private fun aqAsk(forId: String): String = when (audioQuality) {
        "orig" -> ""
        "auto" -> { if (aqFor != forId) { aqFor = forId; aqStep = "" }; aqStep }
        else -> audioQuality
    }
    private var aqStallSince = 0L

    /** A book or a show's audio stopping to load for 8 seconds, away from home, on Auto: one step lower from where it is. */
    private fun watchAudioStalls() {
        val b = bk; val l = loc
        val away = (mode == Mode.BOOK && b != null && b.ready && b.away && !b.offline && !b.tg) ||
            (mode == Mode.AUDIO && l != null && l.ready && l.away && !l.local && !l.tg)
        if (!away || audioQuality != "auto" || tg != null) { aqStallSince = 0L; return }
        val now = System.currentTimeMillis()
        val stuck = exo.playWhenReady && exo.playbackState == Player.STATE_BUFFERING && now - lastSeekAt > 4000
        if (!stuck) { aqStallSince = 0L; return }
        if (aqStallSince == 0L) { aqStallSince = now; return }
        if (now - aqStallSince < 8000) return
        aqStallSince = 0L
        val next = if (aqStep.isEmpty()) aqRates[0] else aqRates.getOrNull(aqRates.indexOf(aqStep) + 1) ?: return
        aqStep = next
        if (mode == Mode.BOOK && b != null) {
            val at = bookPos()
            say("The connection is slow - playing the book at $next kbps.")
            bookStartPhone(b.id, b.title, false, at)
        } else if (l != null) {
            val at = l.off + exo.currentPosition / 1000.0
            say("The connection is slow - playing the audio at $next kbps.")
            listenStart(l.item, l.title, false, at = at, any = !l.hasAd)
        }
    }

    private var stallSince = 0L
    private var lastSeekAt = 0L

    private fun autoKey() = if (onMobileData) "auto_mobile" else "auto_wifi"

    /** Megabits a second to ask for (0 = the PC's own setting). */
    fun videoMbps(): Double = when (quality) {
        "auto" -> Prefs.str(autoKey()).toDoubleOrNull() ?: 0.0
        "orig" -> 0.0
        else -> quality.substringAfter('-').toDoubleOrNull() ?: 0.0
    }

    private suspend fun videoPrepare(id: String, mbps: Double, trk: Pair<Int?, Int?> = null to null, together: Boolean = false): JSONObject {
        val f = mutableMapOf("item" to id)
        // playing together: the PC asks Emby to make the video and sound from exactly the place asked for (nothing copied
        // from the file as it is - that can only start at the file's keyframe before it, and is then heard early or late)
        if (together) f["tg"] = "1"
        // (which app this is, for the PC's log of how each player's video is timed)
        try { f["app"] = PlayerHolder.app.packageManager.getPackageInfo(PlayerHolder.app.packageName, 0).versionName ?: "" } catch (e: Exception) { }
        if (mbps > 0) f["mbps"] = mbps.toString()
        // the picture's size (Auto: the PC decides), or the file as it is
        if (quality == "orig") f["orig"] = "1" else if (quality.contains('-')) f["res"] = quality.substringBefore('-')
        // (no sound track chosen for it: "-5", the PC starts it by this person's settings - audio description or not, their language)
        f["aidx"] = (trk.first ?: -5).toString()
        trk.second?.let { f["sidx"] = it.toString() }
        if (isTv) f["ch"] = "6"                 // a TV: the sound track in 5.1 (passed on to the soundbar, or played here)
        // the film's own file when this phone or TV can play it: Auto at home, or Original anywhere (the PC decides
        // from what's in the file)
        // (the PC decides whether it's at home - by where the request comes from; a TV set up with the PC's home
        //  address itself counts as at home too)
        if ((quality == "orig" || quality == "auto") && id !in directOff) f.putAll(DirectCaps.form)
        return Api.post("/api/play/video/prepare", f)
    }

    fun qualityLabel(): String {
        val q = qualities.firstOrNull { it.first == quality }?.second ?: "Auto"
        val now = vd?.mbps ?: 0.0
        return if ((quality == "auto" || quality == "orig") && now > 0) "$q (now ${if (now % 1.0 == 0.0) now.toInt().toString() else now.toString()})" else q
    }

    fun chooseQuality(q: String) {
        quality = q
        Prefs.put("quality", q)
        if (q == "auto") Prefs.put(autoKey(), "")
        say("Video quality: " + (qualities.firstOrNull { it.first == q }?.second ?: q) + ".")
        reloadVideo(videoMbps())
    }

    /** The same video again from where it is, at another quality (or after the connection was lost). */
    private fun reloadVideo(mbps: Double) {
        val v = vd ?: return
        if (mode != Mode.VIDEO) return
        val pos = exo.currentPosition / 1000.0
        val play = exo.playWhenReady
        launchSafe {
            // (playing together: the room's sound track and subtitles - not this person's own, as the first load has it)
            val d = videoPrepare(v.item, mbps, if (v.tg) (tg?.aidx to tg?.sidx) else (v.aidx to v.sidx), together = v.tg)
            if (vd !== v) return@launchSafe
            if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
            v.tok = d.s("tok"); v.mbps = d.d("mbps")
            stallTimes.clear(); stallSince = 0L
            playVideoAnswer(v, d, pos, play)
        }
    }

    private fun stepDown() {
        val v = vd ?: return
        if (v.direct) {                                     // the file itself keeps getting stuck: Emby makes it instead
            directOff.add(v.item)
            say("The video keeps stopping - switching to a converted copy.")
            reloadVideo(videoMbps()); return
        }
        val cur = if (v.mbps > 0) v.mbps else 6.0
        val next = autoSteps.firstOrNull { it < cur - 0.01 } ?: return
        Prefs.put(autoKey(), next.toString())
        say("The connection is slow - switching to lower video quality.")
        reloadVideo(next)
    }

    private fun watchStalls() {
        if (mode != Mode.VIDEO || quality != "auto" || !mediaReady) { stallSince = 0L; return }
        val now = System.currentTimeMillis()
        val stuck = exo.playWhenReady && exo.playbackState == Player.STATE_BUFFERING && now - lastSeekAt > 4000
        if (!stuck) { stallSince = 0L; return }
        if (stallSince == 0L) { stallSince = now; stallTimes.add(now) }
        stallTimes.removeAll { now - it > 90_000 }
        if (now - stallSince > 8000 || stallTimes.size >= 3) { stallSince = 0L; stallTimes.clear(); stepDown() }
    }

    private var recoverTries = 0
    private var recovering = false

    /** Something went wrong loading (the connection dropped): try again by itself, from the same place. */
    private fun recover(error: PlaybackException) {
        if (mode == Mode.NONE || recovering) return
        // a book whose own sound didn't play here (the downloaded copy, or what the PC sent): carried on from the PC as
        // its stereo copy, from where it was
        val b = bk
        if (error.errorCode in 4000..5999 && mode == Mode.BOOK && b != null && !b.stereo && b.ready) {
            val at = bookPos()
            say(if (b.offline) "The downloaded copy of ${b.title} didn't play on this phone - playing it from the PC instead."
                else "${b.title} didn't play as it is - playing the PC's stereo copy instead.")
            if (isTv) carLog("TV: ${b.title} didn't play as it is (${error.errorCodeName}: ${error.message ?: ""}${error.cause?.message?.let { " - $it" } ?: ""}) - the PC's stereo copy instead", force = true)
            bookStartPhone(b.id, b.title, false, at, online = true)
            return
        }
        val vv = vd
        if (mode == Mode.VIDEO && vv != null && vv.direct && error.errorCode in 3000..4999) {
            directOff.add(vv.item)
            say("This video's file doesn't play here as it is - playing a converted copy.")
            reloadVideo(videoMbps()); return
        }
        val net = error.errorCode in 2000..2999 || error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
        if (!net && recoverTries >= 2) {
            say("The phone couldn't play it: ${error.errorCodeName.removePrefix("ERROR_CODE_").replace('_', ' ').lowercase()}.")
            return
        }
        recoverTries++
        if (recoverTries > 60) { say("Couldn't get the connection back. Press Play to try again."); return }
        if (recoverTries == 1) say("The connection dropped - carrying on as soon as it's back.")
        recovering = true
        scope.launch {
            delay(min(10_000L, 1000L * recoverTries))
            recovering = false
            if (mode == Mode.NONE || exo.playerError == null) return@launch
            val gone = (error.cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)?.responseCode in listOf(401, 403, 404, 410)
            if (mode == Mode.VIDEO && gone) reloadVideo(vd?.mbps ?: videoMbps())
            else { exo.prepare() }
        }
    }

    /** The phone found a network again: don't wait for the next try. */
    fun networkBack(mobile: Boolean) {
        onMobileData = mobile
        scope.launch { delay(3000); flushPlaces() }
        try { Api.http.connectionPool.evictAll() } catch (e: Exception) { }
        Fetch.networkChanged()
        recheckAddress()
    }

    private var addrJob: Job? = null

    /** On the home Wi-Fi: straight to the PC; elsewhere: the web address. Playing carries on at the new address.
     *  `from`: the address in use before (when a request there has just failed and the player has already moved). */
    fun recheckAddress(from: String? = null) {
        if (Api.base().isEmpty()) return
        addrJob?.cancel()
        addrJob = scope.launch {
            val old = from ?: Api.base()
            val pick = Api.chooseAddress(!onMobileData)
            if (pick != old || from != null) {
                Api.active = pick
                Fetch.networkChanged()                    // downloads carry on at the new address straight away
                // (a request at home that failed, with the home address still the one: nothing to move - the part
                // playing was loaded again for nothing, and was half a second behind the others playing together)
                if (pick != old) moveMedia(old, pick)
                if (screen == "server" && bootError.isNotEmpty()) boot()
            }
            if (mode != Mode.NONE && exo.playerError != null && !recovering) exo.prepare()
        }
    }

    private var homeWatch: Job? = null

    /** While at home with the app open: every 30 seconds, is the home address still there? (Android can keep a
     *  fading Wi-Fi for a while after leaving the house, without saying the network changed.) */
    fun watchHome() {
        if (homeWatch?.isActive == true) return
        Api.onHomeFailed = { home -> scope.launch { recheckAddress(from = home) } }
        homeWatch = scope.launch {
            while (true) {
                delay(30_000)
                if (foreground && Api.atHome && screen == "main") recheckAddress()
            }
        }
    }

    private fun moveMedia(old: String, new: String) {
        if (mode == Mode.NONE || exo.mediaItemCount == 0) return
        val items = (0 until exo.mediaItemCount).map { exo.getMediaItemAt(it) }
        if (items.none { it.localConfiguration?.uri?.toString()?.startsWith(old) == true }) return
        val idx = exo.currentMediaItemIndex
        val pos = exo.currentPosition
        val play = exo.playWhenReady
        val moved = items.map { mi ->
            val u = mi.localConfiguration?.uri?.toString() ?: ""
            if (u.startsWith(old)) mi.buildUpon().setUri(new + u.removePrefix(old)).build() else mi
        }
        // the part playing isn't from the old address (a book part on the phone): it plays on, untouched - only the
        // parts still to come are pointed at the new address
        if (items.getOrNull(idx)?.localConfiguration?.uri?.toString()?.startsWith(old) != true) {
            for (i in items.indices) if (i != idx && moved[i] !== items[i]) exo.replaceMediaItem(i, moved[i])
            carLog("address: moved to ${new.substringAfter("//").substringBefore('/')} - the part playing carries on")
            return
        }
        carLog("address: moved to ${new.substringAfter("//").substringBefore('/')} - loads what's playing from there")
        mediaReady = false
        exo.setMediaItems(moved, idx, pos)
        exo.prepare()
        exo.playWhenReady = play
    }

    /** Plays something from Downloads on this phone. */
    fun playDownload(s: Offline.Saved) {
        browse = false
        if (tg != null) tgLeave(true)
        when (s.kind) {
            "video" -> videoStart(s.id, s.title, true)
            "audio" -> listenStart(s.id, s.title, true)
            else -> bookStartPhone(s.id, s.title, true, null)
        }
    }

    // ---------------------------------------------------------------- from the car (Android Auto)
    private var adoptAt = 0L
    fun adoptNext() { adoptAt = SystemClock.elapsedRealtime() }
    /** True once, just after the car started something: the car's own "load it" is then skipped. */
    fun takeAdopt(): Boolean {
        val yes = adoptAt > 0 && SystemClock.elapsedRealtime() - adoptAt < 5000
        if (yes) adoptAt = 0L
        return yes
    }

    /** Starts "ad:<item>" (just the audio description) or "book:<id>"; true once it's playing. */
    suspend fun playForCar(mediaId: String, title: String): Boolean {
        carSeen(true, "it chose something")
        carLog("the car chose $mediaId '$title'")
        if (tg != null) tgLeave(true)
        val id = mediaId.substringAfter(':')
        when {
            mediaId.startsWith("ad:") -> listenStart(id, title, true)
            mediaId.startsWith("book:") -> bookStartPhone(id, title, true, null)
            else -> return false
        }
        for (i in 0 until 240) {                  // up to 2 minutes for the PC to get the audio ready
            delay(500)
            if (mode == Mode.NONE) return false
            // (its audio still being made: the car is shown it already, "Getting the audio ready…")
            if (exo.mediaItemCount > 0 && (loc?.ready == true || bk?.ready == true || waiting != null)) return true
        }
        return false
    }

    // ---------------------------------------------------------------- carrying on after a restart, and voice
    /** What was last listened to on this phone ("ad:<item>" or "book:<id>", and its title), for the headset's or the
     *  car's Play straight after the phone restarts. */
    fun lastPlayed(): Pair<String, String>? {
        val j = try { JSONObject(Prefs.str("last_play", "{}")) } catch (e: Exception) { return null }
        val id = j.s("id")
        return if (id.startsWith("ad:") || id.startsWith("book:")) id to j.s("title") else null
    }
    private fun noteLast(id: String, title: String) { Prefs.put("last_play", JSONObject().put("id", id).put("title", title).toString()) }
    private fun forgetLast() { Prefs.put("last_play", "") }

    /** "Hey Google, play <title> on AD Player" from the car or the headset: the best match on the PC, on this phone
     *  (just the audio, or the book). Nothing said: carries on with the last one. */
    suspend fun playFromSearch(q: String): Boolean {
        if (q.isBlank()) { val l = lastPlayed() ?: return false; return playForCar(l.first, l.second) }
        val it = findForVoice(q) ?: run { say("Couldn't find $q."); return false }
        return playForCar(if (it.type == "Book") "book:${it.id}" else "ad:${it.id}", it.label)
    }

    /** The same from the phone (the Assistant opening the app): plays it where it plays now. */
    fun voiceSearch(q: String) = launchSafe {
        for (i in 0 until 60) { if (screen == "main") break; delay(500) }
        if (screen != "main") return@launchSafe
        if (q.isBlank()) {
            val l = lastPlayed() ?: run { say("Say what to play."); return@launchSafe }
            val id = l.first.substringAfter(':')
            if (l.first.startsWith("book:")) bookPlay(Item(JSONObject().put("id", id).put("type", "Book").put("label", l.second)), true, null)
            else start(Item(JSONObject().put("id", id).put("type", "Episode").put("label", l.second)), true)
            return@launchSafe
        }
        say("Looking for $q…")
        val it = findForVoice(q) ?: run { say("Couldn't find $q."); return@launchSafe }
        if (it.type == "Book") bookPlay(it, true, null) else start(it, it.resume.isNotEmpty())
    }

    /** The best match for what was said: movies, episodes and shows (a show: its next episode), and audiobooks. */
    private suspend fun findForVoice(q0: String): Item? {
        val q = q0.trim()
        val (av, books) = coroutineScope {
            val a = async { try { Api.get("/api/play/list?kind=search&device=__local&q=${enc(q)}").optJSONArray("items").objs().map { Item(it) } }
                catch (e: ApiError) { if (e.login) throw e; emptyList() } }
            val b = async { try { Api.get("/api/play/books/list?kind=books_search&q=${enc(q)}").optJSONArray("items").objs().map { Item(it) }
                .filter { it.type == "Book" } } catch (e: ApiError) { if (e.login) throw e; emptyList() } }
            a.await() to b.await()
        }
        fun norm(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        val nq = norm(q)
        fun score(it: Item): Double {
            val names = listOf(norm(it.name), norm(it.label), norm(it.seriesName)).filter { n -> n.isNotEmpty() }
            val s = when {
                names.any { n -> n == nq } -> 4.0
                names.any { n -> n.startsWith(nq) } -> 3.0
                names.any { n -> n.contains(nq) } -> 2.0
                names.any { n -> nq.contains(n) } -> 1.0
                else -> 0.0
            }
            return s + if (it.hasAd == false) 0.0 else 0.5
        }
        val best = (av + books).filter { it.type in listOf("Movie", "Episode", "Series", "Book") }.maxByOrNull { score(it) } ?: return null
        if (best.type != "Series") return best
        // a show: the next episode to watch, or else its first one
        Api.get("/api/play/info?id=${enc(best.id)}").optJSONObject("next_up")?.let { return Item(it) }
        val season = Api.get("/api/play/list?kind=seasons&parent=${enc(best.id)}").optJSONArray("items").objs().firstOrNull() ?: return null
        val eps = Api.get("/api/play/list?kind=episodes&parent=${enc(season.s("id"))}").optJSONArray("items").objs().map { Item(it) }
        return eps.firstOrNull { it.hasAd != false } ?: eps.firstOrNull()
    }

    // ---------------------------------------------------------------- audiobooks on the phone
    fun bookPlay(it: Item, resume: Boolean, at: Double?, together: Boolean = false) {
        Api.asPass = ""
        browse = false
        val id = if (it.type == "Chapter") it.book else it.id
        val label = if (it.type == "Chapter") it.bookTitle else it.label
        if (together) { phoneForTogether(); tgStartBook(id, label, resume, at); return }
        // (controlling this book on another device: a chapter or bookmark goes there)
        if (rcOn && rcBook && rc?.s("item") == id && at != null) {
            rcDo("seek", mapOf("pos" to at.toString()), chName(rcChapters, chapterAt(at)).ifEmpty { "Now at ${fmtTime(at)}." }); W.player = true; return
        }
        if (rc != null) rcClose(quiet = true)
        val t = tg
        if (t != null && t.kind == "book" && t.last.s("item") == id && at != null) { tgControl("seek", mapOf("pos" to at.toString())); return }
        if (t != null) tgLeave(true)
        if (isPhone) {
            val b = bk
            if (b != null && b.ready && b.id == id && at != null) {
                bookSeek(at); exo.play()
                val i = chapterAt(at); say(if (i >= 0) chName(b.chapters, i) else "Playing from ${fmtTime(at)}.")
                return
            }
            bookStartPhone(id, label, resume, at)
            return
        }
        if (isCast) { castStartBook(id, label, resume, at); return }
        if (isPDlna) { pdStartBook(id, label, resume, at); return }
        if (!dev.startsWith("dlna-") && !dev.startsWith("adtv-")) {
            say("Audiobooks play on this phone, on a TV with the AD Player, or on a TV whose name ends in DLNA with audio description. Choose one under Play on.")
            return
        }
        launchSafe {
            val f = mutableMapOf("device" to dev, "item" to id, "resume" to if (resume) "1" else "0")
            if (at != null) f["at"] = at.toString()
            val d = Api.post("/api/play/books/start", f)
            say(d.err().ifEmpty { d.s("message") })
            delay(2500); refreshTv()
        }
    }

    fun bookStartPhone(id: String, label: String, resume: Boolean, at: Double?, noplay: Boolean = false, online: Boolean = false) {
        stopPhone(true)
        val me = Bk(id, label, noplay)
        bk = me; mode = Mode.BOOK
        if (!noplay) noteLast("book:$id", label)
        if (!noplay) say("Getting $label ready…")
        launchSafe {
            val off = if (online) null else Offline.done(id, "book")
            me.offline = off != null
            me.stereo = online
            // downloaded: start straight away from the phone's copy (where it was left on the phone), then catch up
            // with Audiobookshelf's place in the background instead of waiting for the PC first
            if (off == null) flushPlaces()
            val abr = aqAsk("book:$id")
            val b = if (off != null) null else Api.get("/api/play/books/book?id=${enc(id)}&can=${if (online) "" else ffmpegCodecs()}" +
                (if (abr.isNotEmpty()) "&abr=$abr" else ""))
            me.away = b?.b("away") == true
            if (bk !== me) return@launchSafe
            if (b != null && b.err().isNotEmpty() && off == null) { say(b.err()); bk = null; mode = Mode.NONE; return@launchSafe }
            val art: Uri
            if (off != null) {
                me.title = off.title; me.author = off.author; me.duration = off.duration
                me.chapters = numbered((try { org.json.JSONArray(off.chapters) } catch (e: Exception) { null }).objs()
                    .map { Ch.of(it) }, off.duration)
                me.tracks = off.partList.map { Tr(it.d("start"), it.d("duration"), Uri.fromFile(java.io.File(it.s("file"))).toString()) }
                art = Uri.fromFile(java.io.File(off.file, "cover.jpg"))
            } else {
                me.title = b!!.s("title"); me.author = b.s("author"); me.duration = b.d("duration")
                me.chapters = numbered(b.optJSONArray("chapters").objs().map { Ch.of(it) }, me.duration)
                // the book in pieces (each part, or 10 minutes of a long file): fetched one at a time onto the phone
                val segs = b.optJSONArray("segs").objs().ifEmpty { b.optJSONArray("tracks").objs() }
                me.tracks = segs.map { Tr(it.d("start"), it.d("duration"), it.s("url")) }
                // (through the phone's own picture link: the lock screen and the car can't send the sign-in)
                art = ArtProvider.uri(b.s("cover")) ?: Uri.parse(Api.url(b.s("cover")))
            }
            if (me.tracks.isEmpty()) { say("That book has no audio."); bk = null; mode = Mode.NONE; return@launchSafe }
            val serverPos = if (b != null && b.err().isEmpty()) (if (b.b("finished")) 0.0 else b.d("position")) else (off?.pos ?: 0.0)
            var pos = at ?: if (resume) max(0.0, serverPos - 2) else 0.0
            if (pos >= me.duration - 2) pos = 0.0
            val i = trackAt(me, pos)
            if (off == null) {
                // the piece it starts in plays straight from the PC at once (it waited for the whole piece first - 55 MB
                // for a book in Atmos, half a minute before it played, longer playing together); the next ones are fetched
                // onto the phone while it plays, and play from there
                Downloads.keepOnlyBook(id, me.tracks.map { it.url })
            }
            val list = me.tracks.mapIndexed { j, t -> bookItem(me, j, art, off == null) }
            mediaReady = false
            PlayerHolder.soundFor(Mode.BOOK)
            exo.setMediaItems(list, i, ((pos - me.tracks[i].start) * 1000).toLong().coerceAtLeast(0L))
            exo.setPlaybackSpeed(if (noplay) 1f else Prefs.bookSpeed)
            exo.prepare()
            exo.playWhenReady = !noplay
            me.ready = true
            lastSave = System.currentTimeMillis()
            bkLastT = if (noplay) 0L else lastSave; bkLastPos = pos; bkLastId = me.id   // (its listening counted from here)
            if (off == null) bookPrefetch(me, art)
            if (!noplay) say("Playing ${me.title}" + (if (me.author.isNotEmpty()) " by ${me.author}" else "") + (if (pos > 5) " from ${fmtTime(pos)}" else "") + ".")
            if (off != null && resume && at == null) {
                flushPlaces()
                reconcile("book", id, off.pos, off.posAt, pos, { bk === me }, { bookPos() }, { bookSeek(it) }, "/api/play/books/save",
                    mapOf("duration" to me.duration.toString()))
            }
        }
    }

    private fun bookItem(me: Bk, j: Int, art: Uri, pieces: Boolean): MediaItem {
        val t = me.tracks[j]
        val f = if (pieces) Downloads.bookPart(me.id, j, t.url).takeIf { it.exists() && it.length() > 1000 } else null
        return MediaItem.Builder().setUri(if (f != null) Uri.fromFile(f).toString() else Api.url(t.url)).setMediaId("part$j")
            .setMediaMetadata(MediaMetadata.Builder().setTitle(me.title).setArtist(me.author).setArtworkUri(art).build())
            .build()
    }

    /** The book part playing (kept for the part fetch, which can't ask the player from its own thread). */
    @Volatile var bkPlaying = -1
        private set

    /** While a book plays: the next pieces are fetched onto the phone, and played from there. */
    private fun bookPrefetch(me: Bk, art: Uri) {
        scope.launch {
            var heldFor = -1; var heldAt = 0L        // the part it waits on before fetching the next one, and since when
            while (bk === me) {
                val cur = exo.currentMediaItemIndex.coerceIn(0, me.tracks.size - 1)
                // (the next two: the one playing comes straight from the PC unless it's on the phone already - not fetched
                // a second time alongside)
                for (j in (cur + 1)..min(cur + 2, me.tracks.size - 1)) {
                    val t = me.tracks[j]
                    val f = Downloads.bookPart(me.id, j, t.url)
                    if (f.exists() && f.length() > 1000) continue
                    // (one download at a time: not while the part playing is still loading from the PC - on a slow Wi-Fi
                    // the two at once held up the playing part and everyone's connection to the PC; a minute and a half
                    // at most, with half a minute ready)
                    if (exo.currentMediaItem?.localConfiguration?.uri?.scheme != "file" && exo.isLoading) {
                        val t = SystemClock.elapsedRealtime()
                        if (heldFor != cur) { heldFor = cur; heldAt = t }
                        if (exo.totalBufferedDuration < 30_000 || t - heldAt < 90_000) break
                    }
                    val t0 = SystemClock.elapsedRealtime()
                    carLog("book: fetching part $j onto the phone (playing part $cur)")
                    bkPlaying = exo.currentMediaItemIndex
                    // (stopped if it starts playing first - it plays from the PC then, and isn't fetched a second time
                    // alongside; the next one is fetched instead)
                    if (Downloads.fetch(Api.url(t.url), f) { bk !== me || bkPlaying >= j } == null) {
                        if (bk === me && bkPlaying >= j) { carLog("book: part $j started playing before it was on the phone - it plays from the PC; fetching it stopped"); continue }
                        carLog("book: part $j didn't arrive - it plays from the PC"); break
                    }
                    carLog("book: part $j on the phone - %.1f MB in %.0f s".format(java.util.Locale.US, f.length() / 1048576.0, (SystemClock.elapsedRealtime() - t0) / 1000.0))
                    if (bk !== me) return@launch
                    if (j != exo.currentMediaItemIndex && j < exo.mediaItemCount) exo.replaceMediaItem(j, bookItem(me, j, art, true))
                }
                delay(5000)
            }
        }
    }

    private fun trackAt(b: Bk, pos: Double): Int {
        var i = b.tracks.size - 1
        while (i > 0 && pos < b.tracks[i].start - 0.01) i--
        return max(0, i)
    }

    fun bookPos(): Double {
        val b = bk ?: return 0.0
        if (!b.ready || b.tracks.isEmpty()) return 0.0
        val i = exo.currentMediaItemIndex.coerceIn(0, b.tracks.size - 1)
        return b.tracks[i].start + exo.currentPosition / 1000.0
    }

    fun bookSeek(pos: Double) {
        val b = bk ?: return
        if (!b.ready) return
        val p = pos.coerceIn(0.0, max(0.0, b.duration - 1))
        val i = trackAt(b, p)
        exo.seekTo(i, ((p - b.tracks[i].start) * 1000).toLong())
    }

    fun chapterAt(pos: Double): Int {
        val c = bk?.chapters ?: if (rcOn) rcChapters else return -1
        var i = -1
        for (n in c.indices) { if (c[n].start <= pos + 0.5) i = n else break }
        return i
    }

    // ---------------------------------------------------------------- bookmarks (Audiobookshelf's own, each person's)
    var bookmarks by mutableStateOf(listOf<JSONObject>())
    var bookmarksFor by mutableStateOf("")

    /** The book playing here or on the TV, and where it is. */
    fun bookHere(): Pair<String, Double>? {
        val b = bk
        if (b != null && b.ready) return b.id to bookPos()
        if (rcOn) return if (rcBook) rc!!.s("item") to rcPos() else null
        val s = tvStatus ?: return null
        if (!s.b("book") || s.s("book_id").isEmpty()) return null
        return s.s("book_id") to s.optLong("pos_ticks") / 1e7
    }

    fun loadBookmarks(bookId: String) = launchSafe {
        if (bookmarksFor != bookId) { bookmarks = emptyList(); bookmarksFor = bookId }
        val d = Api.get("/api/play/books/bookmarks?id=${enc(bookId)}")
        if (d.err().isNotEmpty()) say(d.err()) else if (bookmarksFor == bookId) bookmarks = d.optJSONArray("bookmarks").objs()
    }

    fun addBookmark() {
        val (id, pos) = bookHere() ?: run { say("Bookmarks are for an audiobook that's playing."); return }
        bookmarkCall(id, mapOf("time" to pos.toString()))
    }

    fun renameBookmark(bookId: String, time: Double, title: String) = bookmarkCall(bookId, mapOf("action" to "rename", "time" to time.toString(), "title" to title))
    fun removeBookmark(bookId: String, time: Double) = bookmarkCall(bookId, mapOf("action" to "remove", "time" to time.toString()))

    private fun bookmarkCall(bookId: String, f: Map<String, String>) = launchSafe {
        val d = Api.post("/api/play/books/bookmark", mapOf("item" to bookId) + f)
        say(d.err().ifEmpty { d.s("message") })
        if (d.err().isEmpty()) { bookmarksFor = bookId; bookmarks = d.optJSONArray("bookmarks").objs() }
    }

    /** Go to a bookmark: in the book that's playing, or start the book there. */
    fun playBookmark(bookId: String, title: String, time: Double) {
        val b = bk
        if (rcOn && rcBook && rc?.s("item") == bookId) { rcDo("seek", mapOf("pos" to time.toString()), "Bookmark, ${fmtTime(time)}."); return }
        if (b != null && b.ready && b.id == bookId) { seekTo(time); if (!exo.playWhenReady && tg == null) exo.play(); say("Bookmark, ${fmtTime(time)}."); return }
        bookPlay(Item(JSONObject().put("id", bookId).put("type", "Book").put("label", title)), false, time)
    }

    /** Jump to a place (seconds into the book or video), together or not. */
    fun seekTo(pos: Double) {
        if (tg != null) { tgControl("seek", mapOf("pos" to pos.toString())); return }
        if (rcOn) { rcDo("seek", mapOf("pos" to max(0.0, pos).toString()), "Now at ${fmtTime(max(0.0, pos))}."); return }
        if (mode == Mode.BOOK) bookSeek(pos) else exo.seekTo((max(0.0, pos) * 1000).toLong())
    }

    fun setSpeed(v: Float) {
        if (rcOn) { rcDo("rate", mapOf("rate" to v.toString()), if (v == 1f) "Normal speed." else "Speed $v times."); return }
        if (tg != null) { tgControl("rate", mapOf("rate" to v.toString()), if (v == 1f) "Normal speed." else "Speed $v times."); return }
        Prefs.bookSpeed = v
        exo.setPlaybackSpeed(v)
        say(if (v == 1f) "Normal speed." else "Speed $v times.")
    }

    fun setSleep(v: String) {
        if (!isPhone && tg == null) {
            launchSafe { val d = Api.post("/api/play/cmd", mapOf("device" to dev, "cmd" to "sleep:$v")); say(d.err().ifEmpty { d.s("message") }); refreshTv() }
            return
        }
        val b = bk ?: return
        b.sleep = v; b.sleepAt = 0L; b.sleepPos = -1.0
        when (v) {
            "chapter" -> {
                val c = b.chapters; val i = chapterAt(bookPos())
                b.sleepPos = if (i >= 0) (if (c[i].end > 0) c[i].end else c.getOrNull(i + 1)?.start ?: b.duration) else b.duration
                say("It will pause at the end of this chapter.")
            }
            "off" -> say("Sleep timer off.")
            else -> { b.sleepAt = System.currentTimeMillis() + (v.toIntOrNull() ?: 0) * 60_000L; say("It will pause in $v minutes.") }
        }
    }

    // ---------------------------------------------------------------- saving the place, stopping, the end
    fun savePlace(finished: Boolean = false) {
        lastSave = System.currentTimeMillis()
        val l = loc; val v = vd; val b = bk
        val form: Map<String, String>
        val path: String
        when {
            mode == Mode.AUDIO && l != null && l.ready && mediaReady -> {
                path = "/api/play/listen/save"
                form = mapOf("item" to l.item, "pos" to audioPos().toString(), "finished" to if (finished) "1" else "0")
            }
            mode == Mode.VIDEO && v != null && mediaReady -> {
                path = "/api/play/listen/save"
                form = mapOf("item" to v.item, "pos" to (exo.currentPosition / 1000.0).toString(), "finished" to if (finished) "1" else "0")
            }
            mode == Mode.BOOK && b != null && b.ready && mediaReady -> {
                path = "/api/play/books/save"
                form = mapOf("item" to b.id, "pos" to (if (finished) b.duration else bookPos()).toString(),
                    "duration" to b.duration.toString(), "finished" to if (finished) "1" else "0")
            }
            else -> return
        }
        // (paused, and still where it was then: the place is from when it stopped there, not from now - another device may
        // have gone on since)
        val still = stillFor()
        var f = form + ("at" to (System.currentTimeMillis() / 1000.0 - still).toString())
        if (still > 0 && !finished) f = f + ("ago" to still.toString())
        if (Api.asPass.isNotEmpty()) f = f + ("as_pass" to Api.asPass)      // (sent from a phone: the place is that person's)
        form["item"]?.let { Offline.notePos(it, form["pos"]?.toDoubleOrNull() ?: 0.0) }
        // a book: how long was listened since the last save (kept, for Audiobookshelf's stats, if the PC can't be reached)
        val chunk = if (path == "/api/play/books/save") bookChunk(form["item"] ?: "", form["pos"]?.toDoubleOrNull() ?: 0.0) else null
        scope.launch { sendPlace(path, f, chunk) }
    }

    // ---------------------------------------------------------------- left paused, and gone on with on another device
    private var stillOf: Any? = null; private var stillSince = 0L       // what stands still here (paused), and since when

    private fun onHere(): Any? = when (mode) {
        Mode.AUDIO -> loc?.takeIf { it.ready && mediaReady }
        Mode.VIDEO -> vd?.takeIf { mediaReady }
        Mode.BOOK -> bk?.takeIf { it.ready && mediaReady }
        else -> null
    }
    private fun posHere(): Double = when (mode) { Mode.BOOK -> bookPos(); Mode.AUDIO -> audioPos(); else -> exo.currentPosition / 1000.0 }

    /** Paused here, or moved while paused. */
    private fun standsStill() { val x = onHere(); if (x != null && !exo.playWhenReady) { stillOf = x; stillSince = SystemClock.elapsedRealtime() } }

    /** For how long (seconds) it has stood still where it is - when that's more than a minute, else 0. */
    private fun stillFor(): Double {
        val x = onHere() ?: return 0.0
        if (stillOf !== x || exo.playWhenReady) return 0.0
        return ((SystemClock.elapsedRealtime() - stillSince) / 1000.0).let { if (it > 60) it else 0.0 }
    }

    /** Played again after a while: a newer place from another device (the TV, last night) is carried on from. */
    private fun comeBack() {
        val was = stillOf; stillOf = null
        val me = onHere() ?: return
        if (was !== me || tg != null || rcOn) return
        val gone = (SystemClock.elapsedRealtime() - stillSince) / 1000.0
        if (gone < 60) return
        val book = mode == Mode.BOOK
        val id = if (book) bk?.id else loc?.item ?: vd?.item
        if (id.isNullOrEmpty()) return
        val from = posHere()
        scope.launch {
            val d = try { Api.get("/api/play/place?kind=${if (book) "book" else "video"}&id=${enc(id)}") } catch (e: Exception) { return@launch }
            if (d.err().isNotEmpty() || !d.has("ago") || onHere() !== me || tg != null || stillOf != null) return@launch
            val pos = d.d("pos")
            if (d.b("finished") || pos <= 30 || d.d("ago") > gone - 5 || abs(pos - from) < 30 || abs(posHere() - from) > 20) return@launch
            val to = max(0.0, pos - 2)
            carLog("player: ${fmtTime(to)} is newer (another device) than ${fmtTime(from)} here - going on from there")
            if (mode == Mode.AUDIO) exo.seekTo((max(0.0, to - (loc?.off ?: 0.0)) * 1000).toLong()) else seekTo(to)
            say("Carrying on from ${fmtTime(to)}, where it was left on another device.")
        }
    }

    // ---------------------------------------------------------------- listening while the PC can't be reached (books)
    // Audiobookshelf counts listening (its Listening Sessions and stats) from what the PC tells it. Listening the PC
    // didn't hear about - the phone couldn't reach it - is noted here and sent once it can be reached; the PC gives it to
    // Audiobookshelf as an offline session on the day it was.
    private var bkLastT = 0L; private var bkLastPos = 0.0; private var bkLastId = ""

    /** Seconds really listened between two saves (as the PC works it out): the time between them while the place moved
     *  on (any speed from 0.7 times counts in full); a pause, a jump or a long gap isn't listening. */
    fun listenedBetween(wall: Double, moved: Double): Double =
        if (wall <= 0 || wall > 120 || moved <= 0.3 || moved > wall * 3.5 + 2) 0.0 else min(wall, moved / 0.7)

    private fun bookChunk(item: String, pos: Double): JSONObject? {
        val t = System.currentTimeMillis()
        val c = if (item == bkLastId && bkLastT > 0) {
            val l = listenedBetween((t - bkLastT) / 1000.0, pos - bkLastPos)
            if (l > 0) JSONObject().put("item", item).put("start", (t / 1000.0) - l).put("end", t / 1000.0).put("listened", l)
                .put("from", bkLastPos).put("to", pos) else null
        } else null
        bkLastT = t; bkLastPos = pos; bkLastId = item
        return c
    }

    private fun offlineListens(): org.json.JSONArray = try { org.json.JSONArray(Prefs.str("offline_listens", "[]")) } catch (e: Exception) { org.json.JSONArray() }

    /** A piece listened while the PC couldn't be reached: joined to the one before when it carries straight on (same
     *  book, same day, within 10 minutes). */
    // The first ones being sent to the PC right now: not added to (the minutes added were lost when they were taken off
    // as sent), and not taken off the front for room. One sending at a time.
    private val listensLock = Any()
    private var listensSending = 0
    private val listensFlush = kotlinx.coroutines.sync.Mutex()

    private fun noteOfflineListen(c: JSONObject) = synchronized(listensLock) {
        val a = offlineListens()
        val last = if (a.length() > listensSending) a.optJSONObject(a.length() - 1) else null
        val sameDay = { x: Double, y: Double -> java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).let { f -> f.format(java.util.Date((x * 1000).toLong())) == f.format(java.util.Date((y * 1000).toLong())) } }
        if (last != null && last.s("item") == c.s("item") && c.d("start") - last.d("end") < 600 && sameDay(last.d("start"), c.d("end"))
            && abs(c.d("from") - last.d("to")) < 120) {
            last.put("end", c.d("end")).put("to", c.d("to")).put("listened", last.d("listened") + c.d("listened"))
        } else {
            a.put(c)
            while (a.length() > 500 && listensSending == 0) a.remove(0)
        }
        Prefs.put("offline_listens", a.toString())
    }

    /** The listening noted while the PC couldn't be reached, sent to it (each kept until the PC has answered for it). */
    suspend fun flushOfflineListens() {
        if (!listensFlush.tryLock()) return                 // (already sending: those go with it, the rest next time)
        try {
            val a = synchronized(listensLock) { offlineListens().also { listensSending = it.length() } }
            if (a.length() == 0) return
            var sent = 0
            for (i in 0 until a.length()) {
                val c = a.optJSONObject(i)
                if (c != null) {
                    val form = listOf("item", "start", "end", "listened", "from", "to").associateWith { c.opt(it)?.toString() ?: "" }
                    try { Api.post("/api/play/books/listened", form) } catch (e: Exception) { break }   // (can't reach it: next time)
                }
                sent++
            }
            synchronized(listensLock) {
                val now = offlineListens()
                val keep = org.json.JSONArray(); for (i in sent until now.length()) keep.put(now.opt(i))
                Prefs.put("offline_listens", keep.toString())
            }
        } finally {
            synchronized(listensLock) { listensSending = 0 }
            listensFlush.unlock()
        }
    }

    // ---------------------------------------------------------------- places: the newest one wins
    // Every place saved carries when it was saved. One that couldn't reach the PC (no connection) is kept and sent as
    // soon as the PC can be reached; the PC keeps a newer place from another device rather than take an older one.
    private fun pendingPlaces(): JSONObject = try { JSONObject(Prefs.str("pending_places", "{}")) } catch (e: Exception) { JSONObject() }

    private suspend fun sendPlace(path: String, f: Map<String, String>, chunk: JSONObject? = null) {
        val key = f["item"] ?: return
        var reached = false
        val ok = try { val d = Api.post(path, f); reached = true; d.err().isEmpty() } catch (e: Exception) { false }
        // (couldn't reach the PC: the listening is kept for later; reached it: anything kept goes now)
        if (!reached) chunk?.let { noteOfflineListen(it) } else flushOfflineListens()
        val p = pendingPlaces()
        if (ok) { if (p.has(key) && p.getJSONObject(key).optString("at") == f["at"]) p.remove(key) }
        else p.put(key, JSONObject().put("path", path).put("form", JSONObject(f)))
        Prefs.put("pending_places", p.toString())
    }

    /** Sends the places kept while the PC couldn't be reached (the newest one for each). */
    suspend fun flushPlaces() {
        val p = pendingPlaces()
        for (k in p.keys().asSequence().toList()) {
            val e = p.optJSONObject(k) ?: continue
            val form = e.optJSONObject("form") ?: continue
            val m = form.keys().asSequence().associateWith { form.optString(it) }
            val ok = try { Api.post(e.s("path"), m).err().isEmpty() } catch (x: Exception) { false }
            if (!ok) return                                           // still can't reach it: next time
            val now = pendingPlaces(); if (now.optJSONObject(k)?.optJSONObject("form")?.optString("at") == form.optString("at")) now.remove(k)
            Prefs.put("pending_places", now.toString())
        }
        flushOfflineListens()
    }

    /** A download started from the phone's own place: if the PC's place is newer (another device), go there; if the
     *  phone's is newer, tell the PC. Only when she hasn't moved since it started. */
    private suspend fun reconcile(kind: String, id: String, localPos: Double, localAtMs: Long, startedAt: Double,
                                  stillHere: () -> Boolean, now: () -> Double, seek: (Double) -> Unit, savePath: String,
                                  extra: Map<String, String> = emptyMap()) {
        val d = try { Api.get("/api/play/place?kind=$kind&id=${enc(id)}") } catch (e: Exception) { return }
        if (d.err().isNotEmpty() || !stillHere()) return
        val serverAt = d.d("at"); val serverPos = d.d("pos"); val localAt = localAtMs / 1000.0
        if (serverAt > localAt + 5 && !d.b("finished") && abs(serverPos - localPos) > 30 && abs(now() - startedAt) < 20) {
            val to = max(0.0, serverPos - 2)
            seek(to); say("Carrying on from ${fmtTime(to)}, where it was left on another device more recently.")
        } else if (localAt > serverAt + 5 && localAtMs > 0 && abs(serverPos - localPos) > 5) {
            sendPlace(savePath, mapOf("item" to id, "pos" to localPos.toString(), "at" to localAt.toString()) + extra)
        }
    }

    /** save false: the place was just saved as finished - not saved again as "not finished" (for a book that unfinished it). */
    fun stopPhone(quiet: Boolean, keep: Boolean = false, save: Boolean = true) {
        if (mode != Mode.NONE && save) savePlace()
        if (!keep) waiting = null
        val v = vd
        if (v != null && v.tok.isNotEmpty()) scope.launch { try { Api.post("/api/play/video/stop", mapOf("tok" to v.tok)) } catch (e: Exception) { } }
        wholeJob?.cancel()
        loc = null; vd = null; bk = null
        mode = Mode.NONE
        recoverTries = 0
        mediaReady = false
        fullscreen = false
        if (!keep) try { exo.stop(); exo.clearMediaItems() } catch (e: Exception) { }
        if (!quiet) { tg?.loadPending = false; say("Stopped.") }    // (stopped on purpose: not loaded again)
    }

    private fun onEnded() {
        if (tg != null) { savePlace(true); tgEnded(); return }
        when (mode) {
            Mode.AUDIO, Mode.VIDEO -> {
                savePlace(true)
                val video = mode == Mode.VIDEO
                val item = loc?.item ?: vd?.item ?: return
                val title = loc?.title ?: vd?.title ?: ""
                val more = loc?.hasNext ?: vd?.hasNext ?: false
                // a download that has played to the end: maybe fetch the next one (on Wi-Fi), maybe remove this one
                val kind = if (video) "video" else "audio"
                val saved = Offline.done(item, kind)
                if (saved != null) {
                    if (more && Prefs.str("dl_next_wifi") == "1" && !onMobileData) launchSafe {
                        val nx = Api.get("/api/play/listen/next?item=${enc(item)}" + (if (video) "&kind=video" else "")).optJSONObject("item")
                        if (nx != null && Offline.find(Item(nx).id, kind) == null) Offline.download(Item(nx), kind, saved.quality)
                    }
                    if (Prefs.str("dl_remove_done") == "1") scope.launch { delay(2000); Offline.remove(saved) }
                }
                if (!more) { stopPhone(true, save = false); forgetLast(); say("Finished $title."); return }
                launchSafe {
                    // the video: simply the next episode; just the audio: the next one with audio description
                    val d = Api.get("/api/play/listen/next?item=${enc(item)}" + (if (video) "&kind=video" else ""))
                    val nx = d.optJSONObject("item")
                    if (nx == null) { stopPhone(true, save = false); forgetLast(); say("That was the last episode."); return@launchSafe }
                    val n = Item(nx)
                    say("Next: ${n.label}.")
                    if (video) videoStart(n.id, n.label, false) else listenStart(n.id, n.label, false)
                }
            }
            Mode.BOOK -> {
                val b = bk; val t = b?.title ?: ""; savePlace(true); stopPhone(true, save = false); forgetLast(); say("Finished $t.")
                val saved = b?.let { Offline.done(it.id, "book") }
                if (saved != null && Prefs.str("dl_remove_done") == "1") scope.launch { delay(2000); Offline.remove(saved) }
            }
            else -> {}
        }
    }

    private var bufStartAt = 0L
    val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            val now = SystemClock.elapsedRealtime()
            val took = if (state == Player.STATE_READY && bufStartAt > 0) " - after %.1f s loading".format(java.util.Locale.US, (now - bufStartAt) / 1000.0) else ""
            bufStartAt = if (state == Player.STATE_BUFFERING) now else 0L
            val ahead = if (state == Player.STATE_BUFFERING) ", %.0f s loaded ahead".format(java.util.Locale.US, exo.totalBufferedDuration / 1000.0) else ""
            carLog("player: ${stateName(state)}" + (if (waiting != null) " (the silence while it gets ready)" else "") + " - ${mode.name.lowercase()}, playing ${exo.isPlaying}$ahead$took")
            if (waiting != null) { tick++; return }          // (the silence while it gets ready)
            if (state == Player.STATE_READY) {
                if (recoverTries > 0 && mediaReady) say("Back again.")
                mediaReady = true; recoverTries = 0
            }
            if (state == Player.STATE_ENDED) onEnded()
            tick++
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying && mode != Mode.NONE && exo.playbackState == Player.STATE_READY) savePlace()
            // playing again: the place goes to the PC straight away (so Emby shows it playing, not still paused)
            if (isPlaying && (mode == Mode.VIDEO || mode == Mode.AUDIO) && mediaReady && System.currentTimeMillis() - lastSave > 2000) savePlace()
            tick++
        }
        // playing together: the headphones came out (or another app took the sound) - it pauses for everyone,
        // instead of the phone being started again on its loudspeaker a moment later
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            carLog("player: " + (if (playWhenReady) "play" else "pause") + " (" + when (reason) {
                Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST -> "asked"
                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS -> "another app took the sound"
                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> "the headphones or car disconnected"
                Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE -> "remote"
                Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM -> "end of it"
                else -> "reason $reason"
            } + ")")
            if (playWhenReady) comeBack() else standsStill()
            if (!playWhenReady && tg != null && (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY ||
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS)) tgPauseHere()
        }
        override fun onPlayerError(error: PlaybackException) {
            carLog("player error: ${error.errorCodeName} - ${error.message} ${error.cause?.message ?: ""}".take(280))
            recover(error)
            tick++
        }
        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) { applyPick(tracks) }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            bkPlaying = exo.currentMediaItemIndex
            carLog("player: now '${mediaItem?.mediaMetadata?.title ?: ""}' (${mediaItem?.mediaId ?: "none"}" + (if (exo.isCurrentMediaItemLive) ", live" else "") +
                (if (mediaItem?.localConfiguration?.uri?.scheme == "file") ", from the phone" else if (mediaItem != null) ", from the PC" else "") + ", reason $reason)")
        }
        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) standsStill()
            if (reason == Player.DISCONTINUITY_REASON_SEEK) lastSeekAt = System.currentTimeMillis()
        }
    }

    private fun everySecond() {
        tick++
        Intro.tick()
        // (something is played here now, or together: not controlling any more)
        if (rc != null && !rcOn) rcClose(quiet = true)
        if (waiting != null && (mode != Mode.AUDIO || loc?.ready != false)) dropWait()
        watchStalls()
        watchAudioStalls()
        if (tick % 5 == 0) tvHere()
        // a TV the phone passes a stream on to: its place kept, and the next episode, with the app in the background too
        if (pd != null && tick % 5 == 0 && !(foreground && screen == "main" && isPDlna)) launchSafe { pdTick() }
        if (tick % 2 == 0 && Offline.items.any { it.state == "downloading" }) Offline.poll()
        if (mode != Mode.NONE && exo.isPlaying && System.currentTimeMillis() - lastSave > 30_000) savePlace()
        val b = bk
        if (b != null && b.ready && (b.sleepAt > 0 || b.sleepPos >= 0)) {
            if ((b.sleepAt > 0 && System.currentTimeMillis() >= b.sleepAt) || (b.sleepPos >= 0 && bookPos() >= b.sleepPos - 0.5)) {
                b.sleepAt = 0L; b.sleepPos = -1.0; b.sleep = "off"
                if (tg != null) tgControl("pause") else exo.pause()
                say("Sleep timer: paused.")
            }
        }
    }

    // ---------------------------------------------------------------- the buttons
    fun cmd(c: String) {
        if (tg != null) { tgCmd(c); return }
        if (rcOn) { rcCmd(c); return }
        if (isPhone || mode != Mode.NONE) { phoneCmd(c); return }
        tvCmd(c)
    }

    private fun seekRel(d: Double) {
        if (mode == Mode.BOOK) {
            val b = bk ?: return
            val np = (bookPos() + d).coerceIn(0.0, max(0.0, b.duration - 1))
            bookSeek(np); say((if (d < 0) "Back" else "Forward") + " ${abs(d).toInt()} seconds. Now at ${fmtTime(np)}.")
        } else {
            val np = max(0.0, exo.currentPosition / 1000.0 + d)
            exo.seekTo((np * 1000).toLong()); say((if (d < 0) "Back" else "Forward") + " ${abs(d).toInt()} seconds. Now at ${fmtTime(np)}.")
        }
    }

    fun phoneCmd(c: String) {
        when (c) {
            "volup", "voldown" -> say("Use the phone's volume buttons.")
            "stop" -> stopPhone(false)
            "playpause" -> if (exo.playerError != null) { recoverTries = 0; exo.prepare(); exo.play(); say("Trying again.") }
                else if (exo.playWhenReady) { exo.pause(); say("Paused.") } else { exo.play(); say("Playing.") }
            "pause" -> { exo.pause(); say("Paused.") }
            "unpause", "play" -> { exo.play(); say("Playing.") }
            "back30" -> seekRel(-30.0)
            "back10" -> seekRel(-10.0)
            "fwd30" -> seekRel(30.0)
            "next", "prev" -> {
                if (mode == Mode.BOOK) {
                    val b = bk ?: return
                    val ch = b.chapters
                    if (ch.isEmpty()) { say("This book has no chapters."); return }
                    val pos = bookPos(); var i = chapterAt(pos)
                    if (c == "next") { if (i + 1 >= ch.size) { say("This is the last chapter."); return }; i++ }
                    else { if (i < 0) i = 0 else if (pos - ch[i].start < 5 && i > 0) i-- }
                    bookSeek(ch[i].start); say(chName(ch, i))
                    scope.launch { delay(1500); savePlace() }
                } else if (c == "next") {
                    val item = loc?.item ?: vd?.item ?: return
                    val video = mode == Mode.VIDEO
                    savePlace()
                    launchSafe {
                        val d = Api.get("/api/play/listen/next?item=${enc(item)}" + (if (video) "&kind=video" else ""))
                        val nx = d.optJSONObject("item")
                        if (nx == null) { say("There is no next episode."); return@launchSafe }
                        val n = Item(nx)
                        if (video) videoStart(n.id, n.label, false) else listenStart(n.id, n.label, false)
                    }
                }
            }
        }
    }

    /** The lock screen, notification, headset or the car. True = handled here.
     *  Previous and next are 30 seconds back and forward (a tap on the headset never moves her far from her place;
     *  chapters and episodes are chosen in the app). Stop (Hey Google, the headset, the car) is the app's own Stop. */
    fun onTransport(c0: String): Boolean {
        carLog("asked: $c0")
        val c = when (c0) { "prev" -> "back30"; "next" -> "fwd30"; else -> c0 }
        if (tg != null) { tgCmd(c); return true }
        if (mode == Mode.NONE) return false
        when (c) {
            "back30", "fwd30" -> { phoneCmd(c); return true }       // a book: across its pieces too
            "stop" -> { stopPhone(false); return true }
        }
        return false
    }

    fun onSeek(index: Int, ms: Long): Boolean {
        val t = tg ?: return false
        val pos = if (t.kind == "book") (bk?.tracks?.getOrNull(index)?.start ?: 0.0) + ms / 1000.0 else ms / 1000.0
        tgControl("seek", mapOf("pos" to pos.toString()))
        return true
    }

    // ---------------------------------------------------------------- a TV
    var tvStatus by mutableStateOf<JSONObject?>(null)
    /** What's playing on the TV (its id), or "". */
    fun tvItem(): String { val s = tvStatus ?: return ""; return if (s.b("playing")) s.s("item_id") else "" }

    suspend fun refreshTv() {
        if (isPhone || dev.isEmpty()) return
        if (isCast) { castTick(); return }
        if (isPDlna) { pdTick(); return }
        try {
            tvStatus = Api.get("/api/play/status?device=${enc(dev)}")
        } catch (e: ApiError) {
            if (e.login) throw e
        }
    }

    private fun tvStart(it: Item, resume: Boolean) = launchSafe {
        stopPhone(true)
        say("Starting ${it.label}…")
        val d = Api.post("/api/play/start", mapOf("device" to dev, "item" to it.id, "resume" to if (resume) "1" else "0"))
        say(d.err().ifEmpty { d.s("message") })
        delay(2500); refreshTv()
    }

    private fun tvCmd(c: String) = launchSafe {
        if (dev.isEmpty()) { say("Choose a TV first."); return@launchSafe }
        if (isCast) { castCmd(c); return@launchSafe }
        if (isPDlna) { pdCmd(c); return@launchSafe }
        var real = c
        val st = tvStatus
        if (c == "playpause" && st != null && st.b("playing")) real = if (st.b("paused")) "unpause" else "pause"
        val d = Api.post("/api/play/cmd", mapOf("device" to dev, "cmd" to real))
        say(d.err().ifEmpty { d.s("message").ifEmpty { "Done." } })
        delay(if (real == "next") 2500 else 800)
        refreshTv()
    }


    // ---------------------------------------------------------------- Google Cast (a Chromecast or Google TV)
    /** What this phone is casting: the Cast device fetches it from the PC itself; the phone is its remote. */
    class CastPlay(val kind: String, val item: String, var title: String) {
        var ready = false; var switching = false; var tok = ""; var hasNext = false; var runtime = 0.0
        var author = ""; var duration = 0.0; var cover = ""; var chapters = listOf<Ch>(); var tracks = listOf<JSONObject>()
        var ti = 0; var base = 0.0; var lastSave = 0L
    }
    var cst: CastPlay? = null
    private var castHooked = false

    private fun castHook() {
        if (castHooked) return
        castHooked = true
        Cast.onChange = { launchSafe { loadDevices(false) } }
        Cast.onStatus = { if (isCast) launchSafe { castTick() } }
    }

    private fun castRoute(): String = dev.removePrefix("cast:")

    /** Where the Cast device is in it (seconds). */
    private fun castPos(): Double {
        val c = cst ?: return 0.0
        val p = Cast.positionS()
        return if (c.kind == "book") (c.tracks.getOrNull(c.ti)?.d("start") ?: 0.0) + c.base + p else p
    }

    private fun castChapter(pos: Double): Int {
        val ch = cst?.chapters ?: return -1
        var i = -1
        for ((n, c) in ch.withIndex()) { if (c.start <= pos + 0.5) i = n else break }
        return i
    }

    private fun castErr(): String = "Couldn't reach ${devices.firstOrNull { it.id == dev }?.name ?: "the Cast device"}. Is it on, and on the same Wi-Fi as this phone?"

    private fun castStartVideo(it: Item, resume: Boolean) = launchSafe {
        castHook(); stopPhone(true)
        val old = cst
        if (old != null && old.tok.isNotEmpty()) scope.launch { try { Api.post("/api/play/video/stop", mapOf("tok" to old.tok)) } catch (e: Exception) { } }
        val me = CastPlay("video", it.id, it.label); cst = me
        say("Getting ${it.label} ready to cast…")
        val f = mutableMapOf("item" to it.id)
        val trk = trkGet(it.id)
        f["aidx"] = (trk.first ?: -5).toString()            // by this person's settings (Settings: Sound)
        trk.second?.let { s -> f["sidx"] = s.toString() }
        val q = videoMbps(); if (q > 0) f["mbps"] = q.toString()
        val d = Api.post("/api/play/cast/video", f)
        if (cst !== me) return@launchSafe
        if (d.err().isNotEmpty()) { say(d.err()); cst = null; refreshTv(); return@launchSafe }
        me.tok = d.s("tok"); me.title = d.s("title").ifEmpty { it.label }; me.hasNext = d.b("has_next"); me.runtime = d.d("runtime_ticks") / 1e7
        val pos = if (resume) d.d("resume_ticks") / 1e7 else 0.0
        if (Cast.connect(castRoute()) == null) { say(castErr()); cst = null; refreshTv(); return@launchSafe }
        me.switching = true
        val ok = Cast.load(d.s("url"), d.s("content_type").ifEmpty { "application/x-mpegURL" }, me.title, "", d.s("image"), pos, me.runtime, d.s("sub_vtt"))
        if (cst !== me) return@launchSafe
        me.switching = false
        if (!ok) { say("${Cast.name()} couldn't play it."); castEndStream(me); cst = null; refreshTv(); return@launchSafe }
        me.ready = true; me.lastSave = System.currentTimeMillis()
        say("Playing ${me.title} on ${Cast.name()}" + (if (pos > 5) " from ${fmtTime(pos)}" else "") + ".")
        refreshTv()
    }

    private fun castStartBook(id: String, label: String, resume: Boolean, at: Double?) = launchSafe {
        castHook(); stopPhone(true)
        val me = CastPlay("book", id, label); cst = me
        say("Getting $label ready to cast…")
        val b = Api.post("/api/play/cast/book", mapOf("id" to id))
        if (cst !== me) return@launchSafe
        if (b.err().isNotEmpty()) { say(b.err()); cst = null; refreshTv(); return@launchSafe }
        me.title = b.s("title").ifEmpty { label }; me.author = b.s("author"); me.duration = b.d("duration"); me.cover = b.s("cover")
        me.chapters = numbered(b.optJSONArray("chapters").objs().map { Ch.of(it) }, me.duration)
        me.tracks = b.optJSONArray("tracks").objs()
        if (me.tracks.isEmpty()) { say("That book has no audio."); cst = null; return@launchSafe }
        var pos = at ?: if (resume && !b.b("finished")) max(0.0, b.d("position") - 2) else 0.0
        if (pos >= me.duration - 2) pos = 0.0
        if (Cast.connect(castRoute()) == null) { say(castErr()); cst = null; refreshTv(); return@launchSafe }
        val i = castTrackAt(pos)
        if (!castBookLoad(i, pos - me.tracks[i].d("start"))) return@launchSafe
        say("Playing ${me.title}" + (if (me.author.isNotEmpty()) " by ${me.author}" else "") + " on ${Cast.name()}" + (if (pos > 5) " from ${fmtTime(pos)}" else "") + ".")
    }

    private fun castTrackAt(pos: Double): Int {
        val t = cst?.tracks ?: return 0
        var i = 0
        for ((n, x) in t.withIndex()) { if (x.d("start") <= pos + 0.01) i = n else break }
        return i
    }

    /** One part of the book: as it is when the Cast device plays it, else as MP3 from where it starts. */
    private suspend fun castBookLoad(i: Int, off0: Double): Boolean {
        val me = cst ?: return false
        val t = me.tracks[i]
        val off = off0.coerceIn(0.0, max(0.0, t.d("duration") - 0.5))
        val direct = t.s("cast_url").isNotEmpty()
        me.ti = i; me.base = if (direct) 0.0 else off; me.switching = true
        val url = if (direct) t.s("cast_url") else t.s("tx") + "?t=" + String.format(java.util.Locale.US, "%.1f", off)
        val ok = Cast.load(url, if (direct) t.s("mime").ifEmpty { "audio/mpeg" } else "audio/mpeg", me.title, me.author, me.cover,
            if (direct) off else 0.0, 0.0, book = true)
        if (cst !== me) return false
        me.switching = false
        if (!ok) { say("${Cast.name()} couldn't play it."); cst = null; refreshTv(); return false }
        me.ready = true; me.lastSave = System.currentTimeMillis()
        refreshTv()
        return true
    }

    private suspend fun castBookSeek(pos0: Double) {
        val me = cst ?: return
        val pos = pos0.coerceIn(0.0, max(0.0, me.duration - 1))
        val i = castTrackAt(pos); val t = me.tracks[i]
        if (i == me.ti && t.s("cast_url").isNotEmpty() && !me.switching) Cast.seek(pos - t.d("start"))
        else castBookLoad(i, pos - t.d("start"))
    }

    private fun castSave(finished: Boolean) {
        val me = cst ?: return
        if (!me.ready) return
        me.lastSave = System.currentTimeMillis()
        val form = if (me.kind == "book") mapOf("item" to me.item, "pos" to (if (finished) me.duration else castPos()).toString(),
            "duration" to me.duration.toString(), "finished" to if (finished) "1" else "0")
        else mapOf("item" to me.item, "pos" to castPos().toString(), "finished" to if (finished) "1" else "0")
        val path = if (me.kind == "book") "/api/play/books/save" else "/api/play/listen/save"
        scope.launch { try { Api.post(path, form) } catch (e: Exception) { } }
    }

    private fun castEndStream(me: CastPlay?) {
        val t = me?.tok ?: return
        if (t.isNotEmpty()) scope.launch { try { Api.post("/api/play/video/stop", mapOf("tok" to t)) } catch (e: Exception) { } }
    }

    /** The Cast device's state as the TV status; saves her place now and then; carries on when it finished. */
    private suspend fun castTick() {
        val me = cst
        val name = Cast.name()
        if (me == null) {
            tvStatus = JSONObject().put("playing", false).put("text", if (Cast.session() != null) "Nothing is playing on $name." else "Nothing is playing.")
            return
        }
        if (!me.ready || me.switching) {
            tvStatus = JSONObject().put("playing", true).put("paused", false).put("book", me.kind == "book").put("text", "Starting ${me.title} on $name…")
            return
        }
        when (Cast.ended()) {
            "stopped" -> { castSave(false); castEndStream(me); cst = null; say("Stopped on $name: ${me.title}."); castTick(); return }
            "finished" -> {
                if (me.kind == "book") {
                    if (me.ti + 1 < me.tracks.size) { castBookLoad(me.ti + 1, 0.0); return }
                    castSave(true); cst = null; say("Finished ${me.title}."); castTick(); return
                }
                castSave(true)
                me.switching = true             // (the status comes again while the next one is looked up)
                if (!me.hasNext) { castEndStream(me); cst = null; say("Finished ${me.title}."); castTick(); return }
                val nx = Api.get("/api/play/listen/next?kind=video&item=${enc(me.item)}").optJSONObject("item")
                if (cst !== me) return
                castEndStream(me)
                if (nx != null) { val n = Item(nx); say("Next: ${n.label}."); castStartVideo(n, false) }
                else { cst = null; say("That was the last episode."); castTick() }
                return
            }
        }
        val pos = castPos(); val paused = Cast.paused()
        if (!paused && System.currentTimeMillis() - me.lastSave > 30_000) castSave(false)
        val j = JSONObject().put("playing", true).put("paused", paused).put("title", me.title)
        if (me.kind == "book") {
            val i = castChapter(pos)
            var t = (if (paused) "Paused" else "Playing") + " on $name: ${me.title}" + (if (me.author.isNotEmpty()) " by ${me.author}" else "") + "."
            if (i >= 0) t += " " + chName(me.chapters, i)
            t += " ${fmtTime(pos)} of ${fmtTime(me.duration)}."
            j.put("book", true).put("book_id", me.item).put("pos_ticks", (pos * 1e7).toLong()).put("text", t)
                .put("has_next", me.chapters.isNotEmpty() && i < me.chapters.size - 1).put("has_prev", me.chapters.isNotEmpty())
        } else {
            val len = if (me.runtime > 0) me.runtime else 0.0
            j.put("item_id", me.item).put("has_next", me.hasNext)
                .put("text", (if (paused) "Paused" else "Playing") + " on $name: ${me.title}. ${fmtTime(pos)}" + (if (len > 0) " of ${fmtTime(len)}" else "") + ".")
        }
        tvStatus = j
    }

    private suspend fun castCmd(c: String) {
        val me = cst
        if (c == "stop") {
            if (me != null) { castSave(false); castEndStream(me) }
            cst = null; Cast.end(); say("Stopped."); castTick(); return
        }
        if (me == null || !me.ready) { say(if (me == null) "Nothing is playing on ${Cast.name()}." else "Still getting it ready."); return }
        when (c) {
            "volup", "voldown" -> { val v = Cast.volume(c == "volup"); say(if (v < 0) "Couldn't change the volume." else "Volume $v.") }
            "playpause" -> if (Cast.paused()) { Cast.play(); say("Playing.") } else { Cast.pause(); castSave(false); say("Paused.") }
            "pause" -> { Cast.pause(); castSave(false); say("Paused.") }
            "unpause", "play" -> { Cast.play(); say("Playing.") }
            "back30", "back10", "fwd30" -> {
                val d = when (c) { "back30" -> -30.0; "back10" -> -10.0; else -> 30.0 }
                val np = max(0.0, castPos() + d)
                if (me.kind == "book") castBookSeek(np) else Cast.seek(np)
                say((if (d < 0) "Back" else "Forward") + " ${abs(d).toInt()} seconds. Now at ${fmtTime(np)}.")
            }
            "next", "prev" -> {
                if (me.kind == "book") {
                    val ch = me.chapters
                    if (ch.isEmpty()) { say("This book has no chapters."); return }
                    val pos = castPos(); var i = castChapter(pos)
                    if (c == "next") { if (i + 1 >= ch.size) { say("This is the last chapter."); return }; i++ }
                    else { if (i < 0) i = 0 else if (pos - ch[i].start < 5 && i > 0) i-- }
                    castBookSeek(ch[i].start); say(chName(ch, i))
                } else if (c == "next") {
                    castSave(false)
                    val nx = Api.get("/api/play/listen/next?kind=video&item=${enc(me.item)}").optJSONObject("item")
                    if (nx == null) say("There is no next episode.") else { castEndStream(me); castStartVideo(Item(nx), false) }
                }
            }
            else -> say("That can't be done while casting.")
        }
        delay(600); castTick()
    }

    // ---------------------------------------------------------------- a DLNA TV the phone found (it passes the stream on)
    /** A TV with DLNA on the phone's network (at home or away), found by the phone itself. */
    val isPDlna: Boolean get() = dev.startsWith("pdlna:")

    /** What this phone is playing on such a TV: the PC makes the stream, the phone passes it on to the TV. */
    class PdPlay(val kind: String, val item: String, var title: String, val tv: Dlna.Tv) {
        var ready = false; var switching = false; var hasNext = false; var runtime = 0.0; var start = 0.0
        var author = ""; var chapters = listOf<Ch>(); var aidx: Int? = null
        var lastSave = 0L; var seenPlaying = false; var paused = false; var clock = 0L; var pausedAt = 0L
        var lastPos = 0.0; var lastTick = 0L; var tok = ""
    }
    var pd: PdPlay? = null
    private var pdWant = ""
    private var pdWantUntil = 0L
    private var pdHooked = false
    private val pdLock = kotlinx.coroutines.sync.Mutex()

    private fun pdHook() {
        if (pdHooked) return
        pdHooked = true
        Dlna.onChange = { launchSafe { loadDevices(false) } }
    }

    private fun pdTv(): Dlna.Tv? = Dlna.tv(dev.removePrefix("pdlna:"))

    private fun pdErr(): String = "Couldn't reach ${devices.firstOrNull { it.id == dev }?.name ?: "the TV"}. Is it on, and on the same Wi-Fi as this phone?"

    /** The phone's own address for the TV, and the stream made ready on the PC from [at] (or her place). */
    private suspend fun pdPrepare(me: PdPlay, at: Double?, resume: Boolean): JSONObject? {
        val ip = withContext(Dispatchers.IO) { Dlna.phoneIp(me.tv.host) }
        if (ip == null) { say(pdErr()); return null }
        val port = withContext(Dispatchers.IO) { Dlna.port() }
        val f = mutableMapOf("cid" to Prefs.cid, "base" to "http://$ip:$port", "sink" to me.tv.sink, "resume" to if (resume) "1" else "0")
        at?.let { f["at"] = String.format(java.util.Locale.US, "%.1f", it) }
        val d = if (me.kind == "book") {
            f["id"] = me.item
            Api.post("/api/play/relay/book", f)
        } else {
            f["item"] = me.item
            me.aidx?.let { f["aidx"] = it.toString() }
            val q = videoMbps(); if (q > 0) f["mbps"] = q.toString()
            Api.post("/api/play/relay/video", f)
        }
        if (pd !== me) return null
        if (d.err().isNotEmpty()) { say(d.err()); return null }
        return d
    }

    /** Hands the TV the phone's link (described each way the TV may take it, the way it said it plays first), then Play. */
    private suspend fun pdSend(me: PdPlay, d: JSONObject): Boolean {
        val rel = Dlna.Relay(d.s("path"), Api.url(d.s("path")), "video/mpeg", "")
        val vars = d.optJSONArray("variants").objs()
        val ok = withContext(Dispatchers.IO) {
            try { Dlna.avt(me.tv, "Stop") } catch (e: Exception) { }
            Dlna.cur = rel
            var last: Exception? = null
            for (v in vars) {
                rel.mime = v.s("mime"); rel.features = v.s("features")
                try {
                    Dlna.avt(me.tv, "SetAVTransportURI", listOf("CurrentURI" to d.s("url"), "CurrentURIMetaData" to v.s("meta")))
                    last = null; break
                } catch (e: Exception) { last = e }
            }
            if (last != null) return@withContext last.message ?: "it refused"
            try { Dlna.avt(me.tv, "Play", listOf("Speed" to "1")); "" } catch (e: Exception) { e.message ?: "it didn't start" }
        }
        if (pd !== me) return false
        if (ok.isNotEmpty()) { say("${me.tv.name} couldn't play it ($ok)."); pdEnd(me, false); return false }
        me.tok = d.s("tok"); me.start = d.d("start"); me.clock = System.currentTimeMillis(); me.pausedAt = 0L; me.paused = false
        me.seenPlaying = false; me.ready = true; me.lastSave = System.currentTimeMillis()
        me.lastPos = me.start; me.lastTick = 0L
        return true
    }

    private fun pdStartVideo(it: Item, resume: Boolean) = launchSafe {
        pdHook(); stopPhone(true)
        val tv = pdTv() ?: run { say(pdErr()); return@launchSafe }
        pd?.let { pdEnd(it, true) }
        val me = PdPlay("video", it.id, it.label, tv); pd = me
        me.aidx = trkGet(it.id).first
        say("Getting ${it.label} ready for ${tv.name}…")
        val d = pdPrepare(me, null, resume) ?: run { if (pd === me) pd = null; refreshTv(); return@launchSafe }
        me.title = d.s("title").ifEmpty { it.label }; me.hasNext = d.b("has_next"); me.runtime = d.d("runtime")
        if (d.has("aidx") && !d.isNull("aidx")) me.aidx = d.i("aidx")
        me.switching = true
        if (!pdSend(me, d)) { refreshTv(); return@launchSafe }
        me.switching = false
        RelayService.start(Dlna.ctx(), "Playing ${me.title} on ${tv.name}")
        val st = me.start
        say("Playing ${me.title} on ${tv.name}" + (if (st > 5) " from ${fmtTime(st)}" else "") +
            (if (d.b("has_ad")) ", with audio description." else ". This one has no audio description track."))
        refreshTv()
    }

    private fun pdStartBook(id: String, label: String, resume: Boolean, at: Double?) = launchSafe {
        pdHook(); stopPhone(true)
        val tv = pdTv() ?: run { say(pdErr()); return@launchSafe }
        pd?.let { pdEnd(it, true) }
        val me = PdPlay("book", id, label, tv); pd = me
        say("Getting $label ready for ${tv.name}…")
        val d = pdPrepare(me, at, resume) ?: run { if (pd === me) pd = null; refreshTv(); return@launchSafe }
        me.title = d.s("title").ifEmpty { label }; me.author = d.s("author"); me.runtime = d.d("duration")
        me.chapters = numbered(d.optJSONArray("chapters").objs().map { Ch.of(it) }, me.runtime)
        me.hasNext = me.chapters.size > 1
        me.switching = true
        if (!pdSend(me, d)) { refreshTv(); return@launchSafe }
        me.switching = false
        RelayService.start(Dlna.ctx(), "Playing ${me.title} on ${tv.name}")
        val st = me.start
        say("Playing ${me.title}" + (if (me.author.isNotEmpty()) " by ${me.author}" else "") + " on ${tv.name}" + (if (st > 5) " from ${fmtTime(st)}" else "") + ".")
        refreshTv()
    }

    /** Starts it again from [pos] (the stream can't skip by itself: a new one is made from there). */
    private suspend fun pdSeek(pos0: Double) {
        val me = pd ?: return
        val pos = pos0.coerceIn(0.0, if (me.runtime > 0) max(0.0, me.runtime - 2) else pos0)
        me.switching = true
        val d = pdPrepare(me, pos, false) ?: run { me.switching = false; return }
        pdSend(me, d)
        me.switching = false
    }

    /** Where the TV is (seconds): the stream's start, and how far the TV says it is in it (or the time counted). */
    private fun pdPos(me: PdPlay, rel: Double?): Double {
        val r = if (rel != null && rel > 0) rel else {
            val now = if (me.pausedAt > 0) me.pausedAt else System.currentTimeMillis()
            if (me.clock > 0) (now - me.clock) / 1000.0 else 0.0
        }
        val p = me.start + max(0.0, r)
        return if (me.runtime > 0) min(p, me.runtime) else p
    }

    private fun pdSave(me: PdPlay, finished: Boolean, pos: Double) {
        if (!me.ready) return
        me.lastSave = System.currentTimeMillis()
        val form = if (me.kind == "book") mapOf("item" to me.item, "pos" to (if (finished) me.runtime else pos).toString(),
            "duration" to me.runtime.toString(), "finished" to if (finished) "1" else "0")
        else mapOf("item" to me.item, "pos" to pos.toString(), "finished" to if (finished) "1" else "0")
        val path = if (me.kind == "book") "/api/play/books/save" else "/api/play/listen/save"
        scope.launch { try { Api.post(path, form) } catch (e: Exception) { } }
    }

    /** Stops passing it on (and the TV, unless [keepTv]). */
    private fun pdEnd(me: PdPlay, keepTv: Boolean) {
        if (pd === me) pd = null
        if (pd == null) Dlna.cur = null
        val tok = me.tok
        scope.launch {
            if (!keepTv) withContext(Dispatchers.IO) { try { Dlna.avt(me.tv, "Stop") } catch (e: Exception) { } }
            // (only this link: a new one may already be on its way)
            if (tok.isNotEmpty()) try { Api.post("/api/play/relay/stop", mapOf("cid" to Prefs.cid, "tok" to tok)) } catch (e: Exception) { }
        }
        if (pd == null) RelayService.stop(Dlna.ctx())
    }

    /** The TV's state as the TV status; saves her place now and then; carries on when it finished. */
    private suspend fun pdTick() {
        if (!pdLock.tryLock()) return
        try { pdTickInner() } finally { pdLock.unlock() }
    }

    private suspend fun pdTickInner() {
        val me = pd
        val name = pdTv()?.name ?: devices.firstOrNull { it.id == dev }?.name?.removeSuffix(" (DLNA)") ?: "the TV"
        if (me == null) {
            if (isPDlna) tvStatus = JSONObject().put("playing", false).put("text", "Nothing is playing on $name.")
            return
        }
        if (!me.ready || me.switching) {
            if (isPDlna) tvStatus = JSONObject().put("playing", true).put("paused", false).put("book", me.kind == "book").put("text", "Starting ${me.title} on ${me.tv.name}…")
            return
        }
        val (state, rel) = withContext(Dispatchers.IO) {
            val s = try { Dlna.avt(me.tv, "GetTransportInfo")["CurrentTransportState"] ?: "" } catch (e: Exception) { "?" }
            val r = try { Dlna.avt(me.tv, "GetPositionInfo")["RelTime"]?.let { hmsSecs(it) } } catch (e: Exception) { null }
            s to r
        }
        if (pd !== me || me.switching) return
        when (state) {
            "PLAYING" -> { me.seenPlaying = true; if (me.paused) { me.clock += System.currentTimeMillis() - me.pausedAt; me.pausedAt = 0L }; me.paused = false }
            "PAUSED_PLAYBACK", "PAUSED" -> { if (!me.paused) me.pausedAt = System.currentTimeMillis(); me.paused = true }
        }
        val pos = pdPos(me, rel)
        if (state == "PLAYING" || me.paused) me.lastPos = pos
        val ended = me.seenPlaying && (state == "STOPPED" || state == "NO_MEDIA_PRESENT")
        if (ended) {
            val finished = Dlna.cur?.done == true || (me.runtime > 0 && me.lastPos >= me.runtime - 90)
            if (!finished) { pdSave(me, false, me.lastPos); pdEnd(me, true); say("Stopped on ${me.tv.name}: ${me.title}."); pdTickInner(); return }
            pdSave(me, true, me.runtime)
            if (me.kind == "video" && me.hasNext) {
                me.switching = true
                val nx = Api.get("/api/play/listen/next?kind=video&item=${enc(me.item)}").optJSONObject("item")
                if (pd !== me) return
                pdEnd(me, true)
                if (nx != null) { val n = Item(nx); say("Next: ${n.label}."); pdStartVideo(n, false) } else { say("That was the last episode."); pdTickInner() }
                return
            }
            pdEnd(me, true); say("Finished ${me.title}."); pdTickInner(); return
        }
        if (state == "PLAYING" && System.currentTimeMillis() - me.lastSave > 30_000) pdSave(me, false, pos)
        if (!isPDlna) return
        val paused = me.paused
        val j = JSONObject().put("playing", true).put("paused", paused).put("title", me.title)
        if (me.kind == "book") {
            var i = -1
            for ((n, c) in me.chapters.withIndex()) { if (c.start <= pos + 0.5) i = n else break }
            var t = (if (paused) "Paused" else "Playing") + " on ${me.tv.name}: ${me.title}" + (if (me.author.isNotEmpty()) " by ${me.author}" else "") + "."
            if (i >= 0) t += " " + chName(me.chapters, i)
            t += " ${fmtTime(pos)} of ${fmtTime(me.runtime)}."
            j.put("book", true).put("book_id", me.item).put("pos_ticks", (pos * 1e7).toLong()).put("text", t)
                .put("has_next", me.chapters.isNotEmpty() && i < me.chapters.size - 1).put("has_prev", me.chapters.isNotEmpty())
        } else {
            j.put("item_id", me.item).put("has_next", me.hasNext)
                .put("text", (if (paused) "Paused" else "Playing") + " on ${me.tv.name}: ${me.title}. ${fmtTime(pos)}" + (if (me.runtime > 0) " of ${fmtTime(me.runtime)}" else "") + ".")
        }
        tvStatus = j
    }

    private fun hmsSecs(t: String): Double? {
        val p = t.trim().split(':')
        if (p.size != 3) return null
        val h = p[0].toDoubleOrNull() ?: return null; val m = p[1].toDoubleOrNull() ?: return null; val s = p[2].toDoubleOrNull() ?: return null
        return h * 3600 + m * 60 + s
    }

    private suspend fun pdCmd(c: String) {
        val me = pd
        val tvName = pdTv()?.name ?: "the TV"
        if (c == "stop") {
            if (me != null) { pdSave(me, false, me.lastPos); pdEnd(me, false) }
            else pdTv()?.let { t -> withContext(Dispatchers.IO) { try { Dlna.avt(t, "Stop") } catch (e: Exception) { } } }
            say("Stopped."); pdTick(); return
        }
        if (c == "volup" || c == "voldown") {
            val t = pdTv() ?: run { say(pdErr()); return }
            val v = withContext(Dispatchers.IO) { Dlna.volume(t, c == "volup") }
            say(if (v < 0) "$tvName doesn't let its volume be changed from here." else "Volume $v.")
            return
        }
        if (me == null || !me.ready) { say(if (me == null) "Nothing is playing on $tvName." else "Still getting it ready."); return }
        val pos = me.lastPos
        when (c) {
            "playpause", "pause", "unpause", "play" -> {
                val pause = when (c) { "pause" -> true; "playpause" -> !me.paused; else -> false }
                val err = withContext(Dispatchers.IO) { try { Dlna.avt(me.tv, if (pause) "Pause" else "Play", if (pause) emptyList() else listOf("Speed" to "1")); "" } catch (e: Exception) { e.message ?: "" } }
                if (err.isNotEmpty()) { say("$tvName didn't answer."); return }
                if (pause) { if (!me.paused) me.pausedAt = System.currentTimeMillis(); me.paused = true; pdSave(me, false, pos); say("Paused.") }
                else { if (me.paused && me.pausedAt > 0) { me.clock += System.currentTimeMillis() - me.pausedAt; me.pausedAt = 0L }; me.paused = false; say("Playing.") }
            }
            "back30", "back10", "fwd30" -> {
                val d = when (c) { "back30" -> -30.0; "back10" -> -10.0; else -> 30.0 }
                val np = max(0.0, pos + d)
                say((if (d < 0) "Back" else "Forward") + " ${abs(d).toInt()} seconds…")
                pdSeek(np)
                say("Now at ${fmtTime(np)}.")
            }
            "next", "prev" -> {
                if (me.kind == "book") {
                    val ch = me.chapters
                    if (ch.isEmpty()) { say("This book has no chapters."); return }
                    var i = -1
                    for ((n, x) in ch.withIndex()) { if (x.start <= pos + 0.5) i = n else break }
                    if (c == "next") { if (i + 1 >= ch.size) { say("This is the last chapter."); return }; i++ }
                    else { if (i < 0) i = 0 else if (pos - ch[i].start < 5 && i > 0) i-- }
                    say(chName(ch, i))
                    pdSeek(ch[i].start); pdSave(me, false, ch[i].start)
                } else if (c == "next") {
                    pdSave(me, false, pos)
                    val nx = Api.get("/api/play/listen/next?kind=video&item=${enc(me.item)}").optJSONObject("item")
                    if (nx == null) say("There is no next episode.") else { pdEnd(me, true); pdStartVideo(Item(nx), false) }
                }
            }
            else -> say("That can't be done on a TV the phone found.")
        }
        delay(800); pdTick()
    }

    // ---------------------------------------------------------------- Now playing
    data class St(
        val playing: Boolean, val paused: Boolean, val text: String, val hasNext: Boolean = false,
        val book: Boolean = false, val hasPrev: Boolean = false, val bookId: String = "", val title: String = "",
        val adOff: Boolean = false, val tv: Boolean = false, val video: Boolean = false
    )

    /** Now playing, read top to bottom: its name, the chapter (a book), how it's going and where it is, and the time left.
     *  Playing together too (the shared place). */
    fun playHeader(): List<String> {
        @Suppress("UNUSED_VARIABLE") val t0 = tick
        val st = status()
        val b = bk
        rc?.let { d -> if (rcOn) {
            val (p, len) = posDur(); val l = max(0.0, len - p)
            return listOf(d.s("title") + if (rcAuthor.isNotEmpty()) ", by $rcAuthor" else "", chName(rcChapters, chapterAt(p)),
                "${d.s("status")} ${fmtTimeS(p)} in" + (if (len > 0) ", of ${fmtTime(len)}" else "") + ". On ${rcWhere()}, controlled from here.",
                if (len > 0) "Time left: ${fmtTimeS(l)}." else "")
        } }
        val title = b?.title?.let { t -> t + if (b.author.isNotEmpty()) ", by ${b.author}" else "" } ?: vd?.title ?: loc?.title ?: st.title
        val (pos, total) = headerPos()
        val chapter = if (b != null && b.chapters.isNotEmpty()) chName(b.chapters, chapterAt(pos)) else ""
        val state = if (st.paused) "Paused." else "Playing."
        val where = if (pos > 0 || total > 0) " ${fmtTimeS(pos)} in" + (if (total > 0) ", of ${fmtTime(total)}" else "") + "." else ""
        val left = if (total > 0) {
            val l = max(0.0, total - pos)
            "Time left: ${fmtTimeS(l)}." + if (!st.paused) " Ends at " + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(System.currentTimeMillis() + (l * 1000).toLong())) + "." else ""
        } else ""
        return listOf(title, chapter, state + where, left)
    }

    /** Where it's at and how long it is, as Now playing shows it (playing together too). */
    fun headerPos(): Pair<Double, Double> {
        val b = bk
        return if (tg != null && mediaReady) mTime() to (tg?.last?.d("runtime")?.takeIf { it > 0 } ?: (b?.duration ?: loc?.runtime ?: 0.0)) else posDur()
    }

    /** Where it's at and how long it is, in seconds (what plays on this phone; 0 to 0 otherwise). */
    fun posDur(): Pair<Double, Double> {
        @Suppress("UNUSED_VARIABLE") val t0 = tick
        if (tg != null) return 0.0 to 0.0
        if (rcOn) return rcPos() to (rc?.d("runtime") ?: 0.0)
        return when (mode) {
            Mode.VIDEO -> { val v = vd; (exo.currentPosition / 1000.0) to (if (v != null && v.runtime > 0) v.runtime else max(0.0, exo.duration / 1000.0)) }
            Mode.AUDIO -> audioPos() to (loc?.runtime ?: 0.0)
            Mode.BOOK -> { val b = bk; if (b != null && b.ready) bookPos() to b.duration else 0.0 to 0.0 }
            else -> 0.0 to 0.0
        }
    }

    /** A Join card is there for what the TV plays (its controls aren't shown as well). */
    fun joinCovers(st: St): Boolean {
        if (tg != null || invites.isEmpty()) return false
        val item = tvStatus?.s("item_id") ?: ""
        return invites.any { (item.isNotEmpty() && it.s("item") == item) || (st.title.isNotEmpty() && it.s("title") == st.title) }
    }

    fun status(): St {
        @Suppress("UNUSED_VARIABLE") val t0 = tick
        val t = tg
        if (t != null) return tgStatus(t)
        rc?.let { if (rcOn) return rcStatus(it) }
        when (mode) {
            Mode.VIDEO -> {
                val v = vd ?: return St(false, false, "")
                if (!mediaReady) return St(true, false, "Getting the video of ${v.title} ready…", video = true)
                val len = if (v.runtime > 0) v.runtime else max(0.0, exo.duration / 1000.0)
                return St(true, !exo.playWhenReady, (if (exo.playWhenReady) "Playing" else "Paused") +
                    ": ${v.title}. ${fmtTime(exo.currentPosition / 1000.0)}" + (if (len > 0) " of ${fmtTime(len)}" else "") + ".",
                    hasNext = v.hasNext, video = true)
            }
            Mode.AUDIO -> {
                val l = loc ?: return St(false, false, "")
                if (!l.ready) return St(true, false, if (l.seeking) "Getting to where you left off in ${l.title}…" else "Getting the audio of ${l.title} ready… ${l.progress} percent.")
                return St(true, !exo.playWhenReady, (if (exo.playWhenReady) "Playing" else "Paused") +
                    " on this phone: ${l.title}. ${fmtTime(audioPos())}" + (if (l.runtime > 0) " of ${fmtTime(l.runtime)}" else "") + ".",
                    hasNext = l.hasNext)
            }
            Mode.BOOK -> {
                val b = bk ?: return St(false, false, "")
                if (!b.ready) return St(true, false, "Getting ${b.title} ready…", book = true, bookId = b.id, title = b.title)
                val pos = bookPos(); val i = chapterAt(pos)
                var s = (if (exo.playWhenReady) "Playing" else "Paused") + " on this phone: ${b.title}" + (if (b.author.isNotEmpty()) " by ${b.author}" else "") + "."
                if (i >= 0) s += " " + chName(b.chapters, i)
                s += " ${fmtTime(pos)} of ${fmtTime(b.duration)}."
                val sp = exo.playbackParameters.speed
                if (sp != 1f) s += " Speed $sp times."
                if (b.sleepAt > 0) s += " Pausing in ${max(1L, (b.sleepAt - System.currentTimeMillis()) / 60000)} minutes."
                else if (b.sleepPos >= 0) s += " Pausing at the end of this chapter."
                return St(true, !exo.playWhenReady, s, hasNext = b.chapters.isNotEmpty() && i < b.chapters.size - 1,
                    book = true, hasPrev = b.chapters.isNotEmpty(), bookId = b.id, title = b.title)
            }
            else -> {}
        }
        if (isPhone) return St(false, false, "Nothing is playing on this phone.")
        val s = tvStatus ?: return St(false, false, "")
        if (s.err().isNotEmpty()) return St(false, false, s.err(), tv = true)
        return St(s.b("playing"), s.b("paused"), s.s("text"), hasNext = s.b("has_next"), book = s.b("book"),
            hasPrev = s.b("has_prev"), bookId = s.s("book_id"), title = s.s("title"),
            adOff = s.b("has_ad") && s.boolOrNull("ad") == false, tv = true)
    }

    // ---------------------------------------------------------------- playing together
    class Tg(val room: String) {
        // since when it has been playing here (0: it isn't), whether it was said how it went 15 seconds in, and how many
        // times running it was out of step
        var playsAt = 0L; var laterSaid = false; var fixSeen = 0
        // loading the room's item: when it started, how many tries (a failed load is tried again - it waited for the
        // room's next item, on "getting ready")
        var loadPending = false; var loadAt = 0.0; var loadTries = 0
        var kind = ""; var role = ""; var iseq = 0; var iseqLoaded = 0; var msgSeq = 0; var jseq = 0; var waitingAhead = false
        var last = JSONObject(); var rtt = 0.15
        var readyIseq = -1          // the item the PC has heard this phone is ready with (it then says where to go)
        var held = false            // paused here (headphones out): not started again until the room has paused
        var heldAsk = 0L
        var localHold = false       // paused here only (someone else controls it): Play catches up with the others
        var overAt = 0L; var fixAt = 0L; var fixBlock = 0L      // away from home: the calmer evening out
        var playCall = 0L; var playFrom = 0.0                    // timing a start (how long this player takes to get going)
        var rejoining = false
        // the room's clock: how far this phone's clock is from the PC's, from the quickest of the last 30 beats
        val samples = ArrayList<Pair<Double, Double>>(); var off = 0.0; var clock = false; var lastAt = 0.0
        var fix = false             // evening out a small difference (until within 0.1 s)
        // the moment it was started for already, a little early (goAt's), and whether this start was a timed one
        var goFired = 0.0; var timed = false
        var goAt = 0.0; var goJob: Job? = null; var aheadJob: Job? = null; var tickJob: Job? = null
        var aidx: Int? = null; var sidx: Int? = null     // a sound track / subtitles chosen while playing together
        var lastSeek = 0L
        var seekAt = 0.0            // when it last jumped (how long loading there takes is learnt from it)
    }
    var tg by mutableStateOf<Tg?>(null)
    /** Seconds this phone takes to be ready after a jump (learnt; a slow connection takes longer). */
    private var tgSeekCost = 0.5
    /** Seconds this player takes from being told to play to really playing (learnt; a TV handing its sound to the
     *  soundbar takes longer) - it's told that much early, so it's playing at the moment everyone starts. */
    /** How long after Play the sound really comes here (learnt), so it's told to play that much early: a phone's speaker
     *  and Bluetooth apart (Bluetooth takes about 0.3 s longer - one number for both was wrong for each in turn). */
    private var tgPlayLat: Double
        get() = if (isTv) Prefs.str("tg_play_lat").toDoubleOrNull() ?: 0.1
            else if (btNow()) Prefs.str("tg_play_lat_bt").toDoubleOrNull() ?: 0.3 else Prefs.str("tg_play_lat_sp").toDoubleOrNull() ?: 0.1
        set(v) = Prefs.put(if (isTv) "tg_play_lat" else if (btNow()) "tg_play_lat_bt" else "tg_play_lat_sp", v.toString())
    /** May this phone play, pause, skip or stop for everyone? (the one who started it, or someone they let) */
    val tgCan: Boolean get() { tick; return tg?.last?.optBoolean("can_control", true) ?: true }
    var invites by mutableStateOf(listOf<JSONObject>())
    private val seenInvites = mutableSetOf<String>()
    private var tgJob: Job? = null

    /** Play together works on the phone: with a TV chosen, it moves to the phone first. */
    private fun phoneForTogether() {
        if (!isPhone) pickDevice(if (tgMode() == "video" && devices.any { it.id == "__video" }) "__video" else "__local")
    }

    private fun tgMode() = if (videoOK && dev != "__local") "video" else "audio"

    private fun tgStartVideo(it: Item, resume: Boolean) {
        npStarting()
        if (tg != null) tgLeave(true)
        stopPhone(true)
        say("Starting ${it.label} to play together…")
        launchSafe {
            val pos = if (resume) it.resumeTicks / 1e7 else 0.0
            val d = Api.post("/api/play/together/start", mapOf("cid" to Prefs.cid, "kind" to "video", "item" to it.id,
                "pos" to pos.toString(), "mode" to tgMode(), "title" to it.label, "invite" to "", "dev" to devName))
            if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
            tgBegin(d)
            say("Ready to play ${d.s("title")} together. Choose who to invite. When they join it starts by itself - or press Play to start now.")
            inviteOpen(first = true)
        }
    }

    private fun tgStartBook(id: String, label: String, resume: Boolean, at: Double?) {
        npStarting()
        if (tg != null) tgLeave(true)
        stopPhone(true)
        say("Starting $label to listen together…")
        launchSafe {
            val b = Api.get("/api/play/books/book?id=${enc(id)}&can=${ffmpegCodecs()}")
            if (b.err().isNotEmpty()) { say(b.err()); return@launchSafe }
            var pos = at ?: if (resume && !b.b("finished")) max(0.0, b.d("position") - 2) else 0.0
            if (pos >= b.d("duration") - 2) pos = 0.0
            val d = Api.post("/api/play/together/start", mapOf("cid" to Prefs.cid, "kind" to "book", "item" to id,
                "pos" to pos.toString(), "mode" to "audio", "title" to b.s("title"), "invite" to "", "dev" to devName))
            if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
            tgBegin(d)
            say("Ready to listen to ${d.s("title")} together. Choose who to invite. When they join it starts by itself - or press Play to start now.")
            inviteOpen(first = true)
        }
    }

    fun tgJoin(room: String) {
        npStarting()
        Api.asPass = ""
        val m = tgMode()
        if (!isPhone) pickDevice(if (m == "video" && devices.any { it.id == "__video" }) "__video" else "__local")
        stopPhone(true)
        say("Joining…")
        launchSafe {
            val d = Api.post("/api/play/together/join", mapOf("cid" to Prefs.cid, "room" to room, "mode" to tgMode(), "dev" to devName))
            if (d.err().isNotEmpty()) { say(d.err()); pollInvites(); return@launchSafe }
            tgBegin(d)
            say("Joined ${d.s("by")}: ${d.s("title")}. " + when {
                d.s("role") == "video" -> "You have the video."
                d.s("kind") == "book" -> "Getting the book ready."
                else -> "Getting the audio ready - it starts in step with ${d.s("by")}."
            })
        }
    }

    var inviting by mutableStateOf<List<JSONObject>?>(null)     // the people she can invite (the picker is open)
    var joinWhenReady = ""          // the notification's Join, pressed before the app had signed in

    // ---------------------------------------------------------------- played from a phone (this app on a TV)
    var castWhenReady: android.net.Uri? = null   // sent from a phone before the app had signed in

    /** A phone (or the web page) sent this to the TV: played here, full screen (adplayer://cast?...). */
    fun castPlay(u: android.net.Uri) {
        if (screen != "main") { castWhenReady = u; return }
        val item = u.getQueryParameter("item") ?: return
        if (item.isEmpty()) return
        val title = u.getQueryParameter("title") ?: ""
        val from = u.getQueryParameter("from") ?: ""
        browse = false
        if (tg != null) tgLeave(true)
        Api.asPass = u.getQueryParameter("as") ?: ""     // played as the person who sent it (nothing when it's the TV's own)
        if (u.getQueryParameter("kind") == "book") {
            val at = u.getQueryParameter("at")?.toDoubleOrNull()
            bookStartPhone(item, title.ifEmpty { "the book" }, u.getQueryParameter("resume") == "1", at)
        } else {
            val pos = u.getQueryParameter("pos")?.toDoubleOrNull() ?: 0.0
            val a = u.getQueryParameter("aidx")?.toIntOrNull()
            val sub = u.getQueryParameter("sidx")?.toIntOrNull()
            videoStart(item, title.ifEmpty { "it" }, false, at = pos, trk = a to sub)
        }
        if (from.isNotEmpty()) say("$from sent ${title.ifEmpty { "this" }} to the TV.")
    }

    /** The phone's remote buttons, on what plays here. */
    fun remoteCmd(c: String) {
        if (mode == Mode.NONE) return
        if (tg != null) { tgCmd(c); return }
        val v = vd
        val m = Regex("^(back|fwd)(\\d+)$").find(c)
        when {
            m != null -> seekRel((if (m.groupValues[1] == "back") -1 else 1) * (m.groupValues[2].toDoubleOrNull() ?: 10.0))
            c == "ad" -> if (mode == Mode.VIDEO && v != null) {
                if (v.adIdx == null) say("This one has no audio description track.")
                else if (v.aidx != v.adIdx) { say("Switching to the audio description track…"); videoStart(v.item, v.title, false, at = exo.currentPosition / 1000.0, trk = v.adIdx to v.sidx) }
            }
            c.startsWith("audio:") -> if (mode == Mode.VIDEO && v != null) {
                val a = c.removePrefix("audio:").toIntOrNull() ?: return
                if (a != v.aidx) { say("Changing the sound track…"); videoStart(v.item, v.title, false, at = exo.currentPosition / 1000.0, trk = a to v.sidx) }
            }
            c.startsWith("sub:") -> if (mode == Mode.VIDEO && v != null) {
                val s = c.removePrefix("sub:").toIntOrNull() ?: return
                if (s != v.sidx) { say(if (s < 0) "Subtitles off." else "Changing the subtitles…"); videoStart(v.item, v.title, false, at = exo.currentPosition / 1000.0, trk = v.aidx to s) }
            }
            c.startsWith("sleep:") -> setSleep(c.removePrefix("sleep:"))
            c == "stop" -> { stopPhone(false); Api.asPass = ""; W.player = false }
            else -> phoneCmd(c)
        }
    }

    /** Only people who can sign in to the player; the ones already playing or invited aren't offered again. */
    fun inviteOpen(first: Boolean = false) = launchSafe {
        val t = tg ?: return@launchSafe
        val ppl = Api.get("/api/play/people").optJSONArray("people").objs()
        val have = t.last.optJSONArray("people").objs().filter { it.s("state") != "declined" }.map { it.s("name") }.toSet()
        // on a TV: yourself too (your phone, to take it with you)
        val mine = me?.s("name").orEmpty()
        val self = if (isTv && mine.isNotEmpty() && "$mine's phone" !in have)
            listOf(JSONObject().put("name", mine).put("label", "You - on your phone").put("online", true).put("notify", false)) else emptyList()
        val avail = self + ppl.filter { it.s("name") !in have }
        if (avail.isEmpty()) { if (!first) say(if (ppl.isEmpty()) "Nobody else can sign in to the player." else "Everyone is already invited or playing."); return@launchSafe }
        if (tg === t) inviting = avail
    }

    fun inviteSend(names: List<String>) {
        inviting = null
        val t = tg ?: return
        if (names.isEmpty()) return
        launchSafe {
            val d = Api.post("/api/play/together/invite", mapOf("cid" to Prefs.cid, "room" to t.room, "names" to names.joinToString(",")))
            say(d.err().ifEmpty { d.s("message") })
        }
    }

    /** A TV says what it plays (every 5 s): your own phone shows "Your TV is playing ... - Join". When someone joins,
     *  the PC says so here and the TV carries on, playing together now. */
    private var hereSent = false
    private fun tvHere() {
        // what plays here, alone - a video, a film's AD, a book: told to the PC, so your other devices (and play together
        // partners, on that title) can join it
        val v = vd; val l = loc; val b = bk
        val (kind, item, title) = when {
            mode == Mode.VIDEO && v != null -> Triple("video", v.item, v.title)
            mode == Mode.AUDIO && l != null -> Triple("audio", l.item, l.title)
            mode == Mode.BOOK && b != null && b.ready -> Triple("book", b.id, b.title)
            else -> Triple("", "", "")
        }
        val on = kind.isNotEmpty() && tg == null && isPhone && mediaReady && screen == "main" && Api.asPass.isEmpty()
        if (!on && !hereSent) return
        val pos = if (kind == "book") bookPos() else exo.currentPosition / 1000.0
        scope.launch {
            try {
                val d = if (on) Api.post("/api/play/together/here", mapOf("cid" to Prefs.cid, "item" to item, "title" to title,
                        "pos" to pos.toString(), "playing" to if (exo.playWhenReady) "1" else "0", "dev" to devName,
                        "kind" to kind, "mode" to if (kind == "video") "video" else "audio",
                        // (a TV's playing is shown to your own phones too, to carry on there; a phone's only to partners)
                        "own" to if (isTv) "1" else "0"))
                    else Api.post("/api/play/together/here", mapOf("cid" to Prefs.cid, "stop" to "1"))
                hereSent = on
                val r = d.optJSONObject("room")
                // someone joined (your other device, or a partner): it's playing together now, carrying on - a book or AD
                // audio as it is
                if (r != null && tg == null && kind != "video" && (bk === b && b != null || loc === l && l != null)) {
                    tgBegin(r, adopt = true)
                    say(r.s("status").ifEmpty { "Playing together now." })
                }
                if (r != null && tg == null && vd === v && kind == "video") {
                    tgBegin(r, adopt = true)
                    // Emby's copy loads again, made for playing together - its sound otherwise trails where the
                    // player says it is (by a second or two after starting mid-film); the film's own file doesn't need to
                    if (!v!!.direct && tg != null) {
                        val t = tg!!
                        val pos = exo.currentPosition / 1000.0
                        t.aidx = v.aidx; t.sidx = v.sidx
                        tgControl("reload")
                        tgStopTimers(t); t.readyIseq = -1
                        videoStart(v.item, v.title, false, tgPos = pos)
                    }
                    say(r.s("status").ifEmpty { "Playing together now." })
                }
            } catch (e: Exception) { }
        }
    }

    /** On the TV, while it plays: playing together starts without stopping (everyone watching carries on), and the
     *  phone of whoever steps away - or anyone else - is invited to join it in step. */
    fun tgTakeAlong() {
        if (tg != null) { inviteOpen(); return }
        val v = vd; val b = bk
        val book = mode == Mode.BOOK && b != null && b.ready
        if (!isPhone || !(mode == Mode.VIDEO && v != null || book)) { say(if (isTv) "This works for what plays on this TV." else "This works for what plays on this phone."); return }
        // what plays here carries on - no pause, nothing loaded again; whoever joins loads a little ahead and starts
        // as it gets there
        val pos = if (book) bookPos() else exo.currentPosition / 1000.0
        val speed = exo.playbackParameters.speed
        val playing = exo.playWhenReady
        launchSafe {
            val d = Api.post("/api/play/together/start", mapOf("cid" to Prefs.cid, "kind" to if (book) "book" else "video",
                "item" to if (book) b!!.id else v!!.item, "pos" to pos.toString(), "mode" to if (book) "audio" else "video",
                "title" to if (book) b!!.title else v!!.title, "invite" to "", "dev" to devName, "run" to if (playing) "1" else "0"))
            if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
            tgBegin(d, adopt = true)
            // Emby's copy (away from home) loads again, made for playing together (the same sound track and subtitles);
            // the film's own file doesn't need to
            if (!book && v != null && !v.direct && tg != null) {
                val t = tg!!
                t.aidx = v.aidx; t.sidx = v.sidx
                tgControl("reload")
                tgStopTimers(t); t.readyIseq = -1
                videoStart(v.item, v.title, false, tgPos = pos)
            }
            // a book listened to faster: everyone together at that speed
            if (book && abs(speed - 1f) > 0.01f) tgControl("rate", mapOf("rate" to speed.toString()))
            say((if (playing) "Playing" else "Paused") + " together - it carries on here. Choose who to invite." +
                (if (isTv) " To take it with you, invite yourself on your phone, then choose Leave here." else ""))
            inviteOpen(first = true)
        }
    }

    private fun tgBegin(d: JSONObject, adopt: Boolean = false) {
        val t = Tg(d.s("id"))
        t.kind = d.s("kind"); t.role = d.s("role"); t.msgSeq = d.i("msg_seq"); t.last = d; t.jseq = d.i("jseq")
        if (adopt) { t.iseq = d.i("iseq"); t.iseqLoaded = t.iseq; t.readyIseq = t.iseq }      // what plays here already is it
        skips = 0; stalls = 0
        tg = t
        // keeps the app running in the background until it's left - waiting for the others too (nothing plays yet then)
        if (!isTv) TogetherKeep.start(Dlna.ctx())
        TogetherNote.cancelAll(); invites = emptyList()
        browse = false
        tgApply(d)
        tgJob?.cancel()
        tgJob = scope.launch {
            while (tg === t) {
                delay(1000)
                if (tg === t) tgBeat(t)
            }
        }
        // four times a second: where the others are now, by the room's clock
        t.tickJob = scope.launch {
            while (tg === t) {
                delay(250)
                if (tg === t && t.iseq == t.last.i("iseq") && t.iseqLoaded == t.iseq && mReady()) tgSync(t.last)
            }
        }
    }

    private fun mono() = SystemClock.elapsedRealtime() / 1000.0
    /** The room's clock: each beat brings the PC's time. Half the trip there and back is how late it is; the beats that
     *  came back quickest are the truest, so the quickest of the last 30 says how far this phone's clock is from the PC's. */
    private fun tgClock(t: Tg, t0: Double, t1: Double, srv: Double) {
        val r = t1 - t0
        if (srv <= 0 || r < 0 || r >= 3) return
        t.samples.add(r to srv - (t0 + t1) / 2); if (t.samples.size > 30) t.samples.removeAt(0)
        t.off = t.samples.minBy { it.first }.second; t.clock = true
        val rs = t.samples.map { it.first }.sorted(); t.rtt = rs[rs.size / 2]
    }
    private fun tgHasClock(t: Tg, d: JSONObject) = t.clock && d.d("srv") > 0 && d.has("go_at")
    private fun tgGoing(t: Tg, d: JSONObject) =
        if (tgHasClock(t, d)) d.d("go_at") > 0 && mono() + t.off >= d.d("go_at") - 0.02 else d.b("run")
    /** Where this phone should be right now - a little ahead by how late its sound reaches the ears (Bluetooth). */
    private fun tgTarget(t: Tg, d: JSONObject): Double {
        val base = d.d("rate").let { if (it > 0) it else 1.0 }
        val od = outputDelay() * base
        if (tgHasClock(t, d)) {
            val g = d.d("go_at")
            return (if (g > 0) d.d("pos0") + max(0.0, mono() + t.off - g) * base else d.d("pos0")) + od
        }
        return d.d("pos") + (if (d.b("run")) (t.rtt / 2 + (mono() - t.lastAt)) * base else 0.0) + od
    }

    /** A TV whose sound goes straight to the soundbar: it can't play a touch faster or slower, so the room follows it
     *  (the PC moves the room to where it is) and the phones even out to it. */
    private fun tgLead() = isTv && mode != Mode.NONE && NetStats.passthrough

    private suspend fun tgBeat(t: Tg) {
        val rd = mReady()
        val t0 = mono()
        val told = "ready $rd, loading ${!rd || exo.playbackState == Player.STATE_BUFFERING}, stuck ${mBuf()}, playing ${exo.isPlaying}, held ${t.held || t.localHold}" +
            (if (mode == Mode.BOOK) ", part ${exo.currentMediaItemIndex} " + (if (exo.currentMediaItem?.localConfiguration?.uri?.scheme == "file") "from the phone" else "from the PC") else "")
        if (told != tgTold) { tgTold = told; carLog("together: tells the others: $told") }
        // how far ahead (+) or behind (-) of the others this phone is, by the room's clock
        val off = if (rd && t.iseqLoaded == t.last.i("iseq") && tgHasClock(t, t.last) && tgGoing(t, t.last) && exo.isPlaying)
            mapOf("off" to String.format(java.util.Locale.US, "%.3f", mTime() - tgTarget(t, t.last))) else emptyMap()
        try {
            val d = Api.postQuick("/api/play/together/beat", off + mapOf("cid" to Prefs.cid, "room" to t.room,
                "pos" to (if (rd) mTime() else 0.0).toString(), "ready" to if (rd) "1" else "0",
                "buf" to if (mBuf()) "1" else "0", "iseq" to t.iseqLoaded.toString(),
                // which skip this phone has got to, and whether it is still loading there (everyone waits for it)
                "jseq" to t.jseq.toString(), "ld" to if (!rd || exo.playbackState == Player.STATE_BUFFERING) "1" else "0",
                "sk" to skips.toString(), "stl" to stalls.toString(), "lead" to if (tgLead()) "1" else "0",
                // paused here only (someone else controls it): the others are told, and don't wait for it
                "hold" to if (t.localHold) "1" else "0")
                // how long a beat takes there and back here (the PC allows for it when it works out who is behind) -
                // only once it's been measured
                + (if (t.samples.isNotEmpty()) mapOf("rtt" to String.format(java.util.Locale.US, "%.3f", t.rtt)) else emptyMap()))
            if (tg !== t) return
            tgClock(t, t0, mono(), d.d("srv"))
            if (isTv && d.has("sound_delay")) {
                val sd = d.d("sound_delay").coerceIn(0.0, 0.3)
                if (abs(sd - tvSoundDelay) > 0.005) {
                    // changed (set here, on the web page or by a phone listening): it evens out to it from now on
                    tvSoundDelay = sd; t.fix = true
                    Prefs.put("tv_delay", String.format(java.util.Locale.US, "%.2f", sd))
                }
            }
            tgApply(d, readyBeat = rd)
        } catch (e: ApiError) {
            if (e.login) signedOut(e.message ?: "")
        }
    }

    private fun tgApply(d: JSONObject, readyBeat: Boolean = false) {
        val t = tg ?: return
        if (d.b("gone")) {
            val msg = d.s("msg").ifEmpty { "Playing together has ended." }
            // (over - stopped for everyone, or finished: not a dropped connection to join again)
            if (d.b("left")) tgEnd(null) else if (d.b("over")) tgEnd(msg) else tgRejoin(t, msg)
            return
        }
        if (d.s("id").isEmpty()) return
        // the first answer to "ready": a phone that joined late (or is back) is told there to go to where the others are
        if (readyBeat && d.i("iseq") == t.iseqLoaded) t.readyIseq = t.iseqLoaded
        t.last = d; t.lastAt = mono()
        if (d.s("role").isNotEmpty()) t.role = d.s("role")
        t.kind = d.s("kind")
        val ms = d.i("msg_seq")
        if (ms != t.msgSeq) { t.msgSeq = ms; if (d.s("msg").isNotEmpty() && d.s("msg_by") != Prefs.cid) say(d.s("msg")) }
        val iseq = d.i("iseq")
        if (iseq != t.iseq) { t.iseq = iseq; t.loadTries = 0; tgLoad(d) }
        else if (t.iseqLoaded == iseq && mReady()) { t.loadPending = false; tgSync(d) }
        else if (t.iseqLoaded == iseq && t.loadPending && mono() - t.loadAt > 10 &&
            (mode == Mode.NONE || mono() - t.loadAt > 90)) {
            // it didn't load (the PC busy, the connection dropped as it started): tried again, three times
            if (t.loadTries < 3) { t.loadTries++; say("Trying again to get it ready."); tgLoad(d) }
            else { t.loadPending = false; say("Couldn't get it ready here. Leave playing together and join again to try once more.") }
        }
        tick++
    }

    private fun tgLoad(d: JSONObject) {
        val t = tg ?: return
        val seq = d.i("iseq")
        t.loadPending = true; t.loadAt = mono()
        when {
            t.kind == "book" -> bookStartPhone(d.s("item"), d.s("title"), false, d.d("pos"), noplay = true)
            t.role == "video" -> videoStart(d.s("item"), d.s("title"), false, d.d("pos"))
            else -> listenStart(d.s("item"), d.s("title"), false, d.d("pos"))
        }
        t.iseqLoaded = seq
    }

    private fun mReady(): Boolean {
        val t = tg ?: return false
        if (!mediaReady) return false
        return when {
            t.kind == "book" -> bk?.ready == true && bk?.id == t.last.s("item")
            t.role == "video" -> vd != null
            else -> loc?.ready == true
        }
    }

    private fun mTime(): Double = (if (mode == Mode.BOOK) bookPos() else if (mode == Mode.AUDIO) audioPos() else exo.currentPosition / 1000.0) +
        // (as it started, whatever Android's answers do meanwhile: SoundClock)
        (if (!isTv && exo.isPlaying) SoundClock.off() else 0.0)
    /** Where the audio is, in the video's time (playing together, it can be made on the go from part way: loc.off). */
    fun audioPos(): Double = exo.currentPosition / 1000.0 + (loc?.off ?: 0.0)
    private var bufSince = 0L
    private var seekWait = 0L
    private var seekCost = 0.5
    private var stuck = false
    private var skips = 0
    private var stalls = 0
    private var tgTold = ""

    /** Still loading for more than a second (a quick hiccup isn't reported). Also learns how long a skip takes here. */
    private fun mBuf(): Boolean {
        val b = mReady() && exo.playbackState == Player.STATE_BUFFERING
        val now = SystemClock.elapsedRealtime()
        if (seekWait > 0 && mReady() && !b) {
            seekCost = (seekCost * 0.6 + (now - seekWait) / 1000.0 * 0.4).coerceIn(0.2, 6.0); seekWait = 0L
        }
        if (!b) { bufSince = 0L; stuck = false; return false }
        if (bufSince == 0L) bufSince = now
        if (now - bufSince > 1000 && !stuck) { stuck = true; stalls++ }
        return now - bufSince > 1000
    }

    private fun mSeek(t: Double) {
        seekWait = SystemClock.elapsedRealtime()
        skips++
        val l = loc
        if (mode == Mode.AUDIO && l != null && l.tg && !l.local) {
            // made on the go from l.off: before it, or past what's made so far (not the end) - made from there instead
            val rel = t - l.off
            val made = if (exo.duration > 0) exo.duration / 1000.0 else Double.MAX_VALUE
            if (rel < -1 || (rel > made - 2 && l.off + made < l.runtime - 3)) { listenStart(l.item, l.title, false, max(0.0, t)); return }
            exo.seekTo((max(0.0, rel) * 1000).toLong())
            return
        }
        if (mode == Mode.BOOK) bookSeek(t) else exo.seekTo((max(0.0, t) * 1000).toLong())
    }
    private fun mRate(r: Double) {
        if (abs(exo.playbackParameters.speed - r) > 0.001) {
            exo.setPlaybackSpeed(r.toFloat())
            val t = tg
            val now = SystemClock.elapsedRealtime()
            if (t != null && (abs(r - rateSaid) >= 0.005 && now - rateSaidAt > 5000 || (r == 1.0) != (rateSaid == 1.0))) {
                rateSaid = r; rateSaidAt = now
                val diff = if (mReady() && tgHasClock(t, t.last)) mTime() - tgTarget(t, t.last) else 0.0
                carLog("together: plays at %.3fx (%.2f s %s the room)".format(java.util.Locale.US, r, abs(diff), if (diff < 0) "behind" else "ahead of"))
            }
        }
    }
    private var rateSaid = 1.0; private var rateSaidAt = 0L
    /** Play, timing how long it takes to really get going (from paused only). */
    private fun tgPlay(t: Tg) {
        if (!exo.playWhenReady) { t.playCall = SystemClock.elapsedRealtime(); t.playFrom = mTime() }
        exo.play()
    }
    /** A start being timed: once the place has moved, the time it took less what it has played since is how long it
     *  took to get going (evened out with the ones before; a stall isn't learnt from). */
    private fun tgTimeStart(t: Tg) {
        if (t.playCall == 0L) return
        val now = SystemClock.elapsedRealtime()
        if (now - t.playCall > 5000 || exo.playbackState == Player.STATE_BUFFERING && now - t.playCall > 2500) { t.playCall = 0L; return }
        val played = mTime() - t.playFrom
        if (played < 0.1) return
        if (played > 5) { t.playCall = 0L; return }
        val took = ((now - t.playCall) / 1000.0 - played).coerceIn(0.0, 1.0)
        if (isTv) tgPlayLat = (tgPlayLat + took) / 2         // (a phone: from how a timed start came out, in tgSync)
        t.playCall = 0L
    }

    private fun tgSync(d: JSONObject) {
        val t = tg ?: return
        val base = d.d("rate").let { if (it > 0) it else 1.0 }
        if (!isTv) {
            SoundClock.sample()
            if (!exo.isPlaying) t.playsAt = 0L else if (t.playsAt == 0L) t.playsAt = SystemClock.elapsedRealtime()
            // two seconds after a start: how it started is what is heard; what Android's answer has changed by since then
            // isn't a change in the sound, and nothing is evened out for it
            if (exo.isPlaying && !SoundClock.decided && tgGoing(t, d)) SoundClock.raw()?.let { r ->
                val e = mTime() - tgTarget(t, d)                     // (as the player had it: off() is nothing yet)
                val key = "clock_" + SoundClock.route()
                val known = Prefs.str(key, "0").toDoubleOrNull() ?: 0.0
                if (abs(r) >= 0.08) Prefs.put(key, String.format(java.util.Locale.US, "%.3f", if (known == 0.0) r else known * 0.7 + r * 0.3))
                val h = startHold(e, r, known)
                SoundClock.decide(h)
                // (a timed start that came late or early: told to play that much sooner or later the next time)
                val came = if (abs(r) >= 0.08) e else if (h != 0.0) e - known else e + r
                if (t.timed && abs(came) < 0.6) tgPlayLat = (tgPlayLat - came * 0.6).coerceIn(0.0, 1.0)
                t.timed = false
                carLog("together: started %+.2f s from the room; Android's answer has changed by %+.2f s since (usually %+.2f s) - %s (sound to %s, headphone delay %.2f s, this phone's timing %+.2f s; told to play %.2f s early from now on)".format(
                    java.util.Locale.US, e, r, known, if (h == 0.0) "gone by" else "kept as it started", SoundClock.route(), phoneOutputDelay(), outputDelay() - phoneOutputDelay(), tgPlayLat))
            }
            // (and once more, 15 seconds in: whether it stayed)
            if (t.playsAt == 0L) t.laterSaid = false
            else if (!t.laterSaid && SystemClock.elapsedRealtime() - t.playsAt > 15_000 && tgGoing(t, d)) {
                t.laterSaid = true
                carLog("together: 15 s in, %+.2f s from the room (Android's answer %+.2f s from the player's)".format(java.util.Locale.US, mTime() - tgTarget(t, d), SoundClock.raw() ?: 0.0))
            }
        }
        tgTimeStart(t)
        // paused here only (someone else controls it): stays paused until she presses Play, then catches up
        if (t.localHold) { if (exo.playWhenReady) exo.pause(); return }
        // paused here (headphones out): not started again on the loudspeaker until the room has paused too (asked
        // again every few seconds if the pause didn't get through) or she presses Play
        if (t.held) {
            val now = SystemClock.elapsedRealtime()
            if (!d.b("want")) t.held = false
            else if (now - t.heldAsk > 5000) { t.heldAsk = now; tgControl("pause") }
        }
        // ready, but the PC hasn't answered that yet: it may say to go to where the others are first - nothing is
        // played from here until then (she hasn't heard any of it yet, so nothing is missed)
        if (t.readyIseq != t.iseqLoaded) { if (exo.playWhenReady) exo.pause(); return }
        if (t.seekAt > 0 && exo.playbackState == Player.STATE_READY) {
            val c = mono() - t.seekAt
            if (c in 0.0..30.0) tgSeekCost = (tgSeekCost * 0.6 + c * 0.4).coerceIn(0.2, 6.0)
            t.seekAt = 0.0
        }
        val go = tgGoing(t, d) && !t.held
        val target = tgTarget(t, d)
        val diff = mTime() - target
        // Someone pressed back, forward, a chapter or the next episode: every phone goes there.
        val js = d.i("jseq")
        if (js != t.jseq) {
            t.jseq = js; t.waitingAhead = false; t.fix = false; tgStopTimers(t); t.lastSeek = 0L
            if (go && diff < -0.3) {
                // joining while the others are playing (or back after losing signal): it goes a little ahead of them -
                // by how long loading takes it there - and waits for them at that spot, so it starts with them in one go
                val lead = min(8.0, max(1.0 + 6 * t.rtt, tgSeekCost * 1.3 + 0.3 + t.rtt))
                tgSeekTo(t, target + lead * base, "joining: %.1f s behind the room - goes %.1f s ahead of it to load, and waits there".format(java.util.Locale.US, -diff, lead)); t.waitingAhead = true
                mRate(base)
                if (exo.playWhenReady) exo.pause()
                return
            }
            // (the room waits while every phone gets there, then all start at the same moment)
            if (abs(diff) > 0.5) tgSeekTo(t, target, "a skip for everyone: %.1f s from the room's place".format(java.util.Locale.US, diff))
            mRate(base)
            if (go) tgPlay(t) else exo.pause()
            return
        }
        if (!go) {
            t.waitingAhead = false; t.fix = false; t.aheadJob?.cancel(); t.aheadJob = null
            val g = d.d("go_at")
            // (started for this moment already - early, by as long as the sound takes to come: it runs on. It was paused
            //  again here, a moment before everyone started, and then started late)
            if (tgHasClock(t, d) && g > 0 && t.goFired == g && !t.held && exo.playWhenReady) return
            if (exo.playWhenReady) exo.pause()
            mRate(base)
            if (tgHasClock(t, d) && g > 0 && !t.held) {
                // ready at the place, and started at the moment everyone starts (the room set it a little ahead)
                if (abs(diff) > 0.15) tgSeekTo(t, target, "ready to start: %.2f s from the room's place".format(java.util.Locale.US, diff))
                if (t.goAt != g) {
                    t.goJob?.cancel(); t.goAt = g
                    // (told to play early by how long this player takes to get going)
                    val wait = ((g - (mono() + t.off) - tgPlayLat) * 1000).toLong()
                    t.goJob = scope.launch {
                        if (wait > 0) delay(wait)
                        t.goJob = null
                        if (tg === t && t.last.d("go_at") == g && mReady() && !t.held && !t.localHold) { mRate(base); t.goFired = g; t.timed = true; tgPlay(t) }
                    }
                }
            } else {
                t.goJob?.cancel(); t.goJob = null; t.goAt = 0.0
                if (diff > 0.25) tgSeekTo(t, target, "paused: %.2f s ahead of the room - back to it".format(java.util.Locale.US, diff))                // paused: back to where the room is (never forward)
            }
            return
        }
        if (t.goJob?.isActive == true) return                      // about to start at the moment everyone starts
        // Nobody is ever skipped ahead to catch up (nothing should be missed): a phone that is behind evens it out by
        // playing a touch faster, or - more than a second behind - the PC moves everyone back to it; a phone more than a
        // second ahead waits until the others reach it, and goes again right when they do.
        // (a TV leading isn't held back: the room comes to it - unless it is far ahead, or went ahead on purpose to load)
        val lead = tgLead()
        // (a TV never plays faster or slower - its picture runs at the film's own frame rate, and sound passed whole to
        //  the soundbar can't be: a TV that isn't leading waits when it is a third of a second ahead)
        val aheadAt = if (isTv && !lead) 0.3 else 1.0
        if ((diff > aheadAt && (!lead || diff > 5.0)) || (t.waitingAhead && diff > 0.05)) {
            if (!t.waitingAhead) { t.waitingAhead = true; skips++; carLog("together: %.2f s ahead of the others - waits for them".format(java.util.Locale.US, diff)) }
            if (exo.playWhenReady) exo.pause()
            mRate(base)
            if (t.aheadJob?.isActive != true) t.aheadJob = scope.launch {
                delay(max(0L, ((diff / base - tgPlayLat) * 1000).toLong()))
                t.aheadJob = null
                // (not if paused here meanwhile - Pause, headphones out: it played on the loudspeaker - or not ready)
                if (tg === t && !t.held && !t.localHold && mReady() && tgGoing(t, t.last) &&
                    mTime() - tgTarget(t, t.last) <= 0.1 + tgPlayLat) { t.waitingAhead = false; t.timed = true; tgPlay(t) }
            }
            return
        }
        t.waitingAhead = false
        if (!exo.playWhenReady) tgPlay(t)
        // under 0.05 s apart: left alone; more: a touch faster or slower (1% to 3%, the voices sound the same) until within
        // 0.02 s (in the same room, on speakers, 0.1 s apart is heard as an echo)
        val ad = abs(diff)
        val nowMs = SystemClock.elapsedRealtime()
        // just started: where the sound is isn't known well for the first 2 seconds - nothing is evened out on a guess
        // (it sped up or slowed down for a gap that wasn't there, and had to come back)
        if (!isTv && ad < 1.0 && (t.playsAt == 0L || !SoundClock.settled(nowMs - t.playsAt))) { t.fix = false; t.fixSeen = 0; mRate(base); return }
        // (more than 0.05 s off three times running - one odd reading isn't a gap)
        if (Api.atHome) { if (ad > 0.05) { t.fixSeen++; if (t.fixSeen >= 3 || isTv) t.fix = true } else { t.fixSeen = 0; if (ad < 0.02) t.fix = false } }
        // away from home: calmer - nothing done under half a second (for half a second in a row), stopped at 0.15 s,
        // and a nudge that hasn't closed the gap in a minute given up for half a minute (a connection's ups and downs
        // would otherwise keep the speed changing)
        else if (t.fix) { if (ad <= 0.15 || nowMs - t.fixAt > 60_000) { if (ad > 0.15) t.fixBlock = nowMs + 30_000; t.fix = false } }
        else {
            if (ad > 0.5) { if (t.overAt == 0L) t.overAt = nowMs } else t.overAt = 0L
            if (t.overAt > 0 && nowMs - t.overAt >= 500 && nowMs >= t.fixBlock) { t.fix = true; t.fixAt = nowMs; t.overAt = 0L }
        }
        if (!t.fix || lead || isTv) { mRate(base); return }
        var c = (diff * 0.2).coerceIn(-0.03, 0.03)
        if (abs(c) < 0.01) c = if (c < 0) -0.01 else 0.01
        mRate(base * (1 - Math.round(c * 200) / 200.0))
    }

    private fun tgStopTimers(t: Tg) { t.goJob?.cancel(); t.aheadJob?.cancel(); t.goJob = null; t.aheadJob = null; t.goAt = 0.0; t.goFired = 0.0 }
    private fun tgSeekTo(t: Tg, pos: Double, why: String = "") {
        val n = SystemClock.elapsedRealtime()
        if (n - t.lastSeek < 1200) return
        carLog("together: goes to ${fmtTime(pos)}" + (if (why.isNotEmpty()) " - $why" else ""))
        t.lastSeek = n; t.seekAt = mono(); mSeek(pos)
    }

    // ---------------------------------------------------------------- headphone delay
    val delays = listOf("auto" to "Auto (Bluetooth: 0.2 seconds)", "0" to "None", "0.1" to "0.1 seconds", "0.2" to "0.2 seconds",
        "0.3" to "0.3 seconds", "0.4" to "0.4 seconds", "0.5" to "0.5 seconds")
    var headphoneDelay by mutableStateOf(Prefs.str("hp_delay", "auto"))
    private var btAt = 0L
    private var btOn = false

    fun chooseDelay(v: String) {
        headphoneDelay = v; Prefs.put("hp_delay", v)
        say("Headphone delay: " + (delays.firstOrNull { it.first == v }?.second ?: v) + ".")
    }

    /** Seconds this phone's sound is late (Bluetooth headphones are about 0.2 s behind) - on a TV, its sound delay
     *  as the PC keeps it (a surround system, or 5.1 passed straight through, is heard later than the player says). */
    fun outputDelay(): Double = if (isTv) tvSoundDelay else phoneOutputDelay() + (if (tg != null) tgTv()?.let { phoneOff(it.first) } ?: 0.0 else 0.0)

    private fun phoneOutputDelay(): Double {
        headphoneDelay.toDoubleOrNull()?.let { return it }
        return if (btNow()) 0.2 else 0.0
    }
    /** Does the sound go to Bluetooth now? (looked at every 5 seconds) */
    private fun btNow(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - btAt > 5000) {
            btAt = now
            btOn = try {
                val am = PlayerHolder.app.getSystemService(android.media.AudioManager::class.java)
                // where the sound actually goes now (Android 13 on) - a watch or car that is only connected doesn't count
                val outs = if (android.os.Build.VERSION.SDK_INT >= 33)
                    am.getAudioDevicesForAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).build()).toList()
                else am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).toList()
                outs.any {
                    it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        (android.os.Build.VERSION.SDK_INT >= 31 && (it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            it.type == android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER))
                }
            } catch (e: Exception) { false }
        }
        return btOn
    }

    // ---------------------------------------------------------------- titles in lists (no vision)
    // What a book, show or movie in a list has (TalkBack actions, and the buttons under it), and whether choosing it
    // starts it or opens its About page - chosen in Settings, kept on the PC for each person (every app has the same).
    private val actsBooks = listOf("about", "together", "over", "chapters", "bookmarks", "download")
    private val actsVideo = listOf("about", "together", "over", "watched", "download", "fav", "ask_ad")
    fun listActs(kind: String): List<String> {
        val a = me?.optJSONObject("list_prefs")?.optJSONArray(kind) ?: return if (kind == "books") actsBooks else actsVideo
        return (0 until a.length()).map { a.optString(it) }.filter { !(audioOnly && it == "ask_ad") }
    }
    fun opensAbout(kind: String) = me?.optJSONObject("list_prefs")?.optString(kind + "_open") == "about"
    fun setListPrefs(form: Map<String, String>, said: String) = launchSafe {
        val d = Api.post("/api/play/list_prefs", form)
        if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
        me = me?.let { JSONObject(it.toString()).put("list_prefs", d.optJSONObject("list_prefs")) }
        say(said)
    }
    // ---------------------------------------------------------------- sound (kept on the PC for each person)
    // Shows and movies start with audio description (when they have it) or the usual sound track, in a chosen language
    // when they have it. A sound track chosen for a title still comes first.
    fun startAd(): Boolean = me?.optJSONObject("play_prefs")?.optBoolean("start_ad", true) ?: true
    fun soundLang(): String = me?.optJSONObject("play_prefs")?.optString("lang") ?: ""
    fun soundLangs(): List<Pair<String, String>> {
        val a = me?.optJSONObject("play_prefs")?.optJSONArray("langs")
        val l = if (a == null) emptyList() else (0 until a.length()).mapNotNull { i -> a.optJSONArray(i)?.let { it.optString(0) to it.optString(1) } }
        return listOf("-" to "As the movie or show has it") + l
    }
    fun soundLangLabel(): String = soundLangs().firstOrNull { it.first == soundLang().ifEmpty { "-" } }?.second ?: "As the movie or show has it"
    fun startAdLabel(): String = if (startAd()) "Audio description, when it has it" else "The usual sound track"
    fun setPlayPrefs(form: Map<String, String>, said: String) = launchSafe {
        val d = Api.post("/api/play/play_prefs", form)
        if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
        me = me?.let { JSONObject(it.toString()).put("play_prefs", d.optJSONObject("play_prefs")) }
        say(said)
    }
    fun chooseStartAd(on: Boolean) = setPlayPrefs(mapOf("start_ad" to if (on) "1" else "0"),
        if (on) "Shows and movies start with audio description when they have it." else "Shows and movies start with the usual sound track. Audio description is in Audio and subtitles.")
    fun chooseSoundLang(k: String) = setPlayPrefs(mapOf("lang" to k),
        if (k == "-") "Sound language: as the movie or show has it." else "Sound language: ${soundLangs().firstOrNull { it.first == k }?.second ?: k}, when a show or movie has it.")

    /** A title's About page: what it is and what it's about, then every button for it. */
    fun openAbout(item: Item) = push(View("about", item.id, item.label.ifEmpty { item.name }, item = item))

    /** A book marked as finished, or not finished (it starts again from the beginning). */
    fun bookFinished(item: Item, fin: Boolean) = launchSafe {
        val d = Api.post("/api/play/books/save", mapOf("item" to item.id, "pos" to "0", "duration" to item.j.optDouble("duration", 0.0).toString(),
            "finished" to if (fin) "1" else "0", "at" to (System.currentTimeMillis() / 1000.0).toString()))
        if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
        item.j.put("finished", fin); item.j.put("resume", ""); item.j.put("pct", 0)
        say(if (fin) "Marked as finished." else "Marked as not finished - it starts from the beginning.")
        if (stack.lastOrNull()?.kind != "about") load(false)
    }

    // ---------------------------------------------------------------- deleting (for those allowed to)
    // Shows and movies: by Emby's own right; books: by Audiobookshelf's. Two steps, so it can't happen by accident: what
    // to delete (this one / the season / the show, or the book / the series / everything by the author), then a confirm
    // that names it.
    class DelChoice(val scope: String, val id: String, val label: String, val detail: String, val count: Int)
    class DelAsk(val kind: String, val item: Item, val choices: List<DelChoice>)
    var delAsk by mutableStateOf<DelAsk?>(null)
    var delPick by mutableStateOf<DelChoice?>(null)

    fun canDelete(item: Item): Boolean {
        val cd = me?.optJSONObject("can_delete") ?: return false
        return when (item.type) {
            "Book", "BookSeries", "BookAuthor" -> cd.optBoolean("books")
            "Movie", "Episode", "Season", "Series" -> cd.optBoolean("video")
            else -> false
        }
    }

    fun deleteStart(item: Item) {
        val kind = when (item.type) { "Book" -> "book"; "BookSeries" -> "book_series"; "BookAuthor" -> "book_author"; else -> "video" }
        launchSafe {
            val d = Api.get("/api/play/delete/what?kind=$kind&id=${enc(item.id)}")
            if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
            val cs = d.optJSONArray("choices").objs().map { DelChoice(it.s("scope"), it.s("id"), it.s("label"), it.s("detail"), it.i("count")) }
            if (cs.isEmpty()) { say("Nothing here can be deleted."); return@launchSafe }
            delPick = null; delAsk = DelAsk(kind, item, cs)
        }
    }

    fun deleteCancel() { delAsk = null; delPick = null }

    fun deleteDo() {
        val a = delAsk ?: return; val c = delPick ?: return
        delAsk = null; delPick = null
        say("Deleting…")
        launchSafe {
            val d = Api.post("/api/play/delete", mapOf("kind" to a.kind, "id" to a.item.id, "scope" to c.scope, "target" to c.id, "count" to c.count.toString()))
            if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
            say(d.s("message"))
            // off its page if that's where it was, and the lists again
            if (W.stack.size > 1 && (W.stack.last().id == a.item.id || W.stack.last().id == c.id)) W.back()
            W.refresh++
            if (stack.isNotEmpty()) load(false)
        }
    }

    // ---------------------------------------------------------------- a TV's sound delay
    /** This TV's sound delay (playing together), as the PC keeps it. */
    var tvSoundDelay by mutableStateOf((Prefs.str("tv_delay", "0").toDoubleOrNull() ?: 0.0).coerceIn(0.0, 0.3))
    val tvDelays: List<Pair<String, String>> get() {
        val l = (0..6).map { val v = it * 0.05; String.format(java.util.Locale.US, "%.2f", v) to (if (it == 0) "None" else String.format(java.util.Locale.US, "%.2f seconds", v)) }.toMutableList()
        val cur = String.format(java.util.Locale.US, "%.2f", tvSoundDelay)
        if (l.none { it.first == cur }) l.add(cur to "$cur seconds (measured)")
        return l
    }
    val tvDelayNow: String get() = String.format(java.util.Locale.US, "%.2f", tvSoundDelay)
    fun tvDelayLabel(): String = if (tvSoundDelay <= 0.0) "None" else String.format(java.util.Locale.US, "%.2f seconds", tvSoundDelay)

    /** On a TV: its sound delay, set here (kept on the PC by this TV's name). */
    fun chooseTvDelay(v: String) {
        val secs = v.toDoubleOrNull() ?: return
        tvSoundDelay = secs; Prefs.put("tv_delay", v)
        launchSafe {
            try {
                val d = Api.post("/api/play/sound_delay", mapOf("tv" to TvLink.name(PlayerHolder.app), "secs" to v))
                say(d.err().ifEmpty { "Sound delay: " + tvDelayLabel() + "." })
            } catch (e: ApiError) { say(e.message ?: "") }
        }
    }

    /** The TV playing together with this phone (its name and sound delay), if one is. */
    fun tgTv(): Pair<String, Double>? {
        tick
        val ms = tg?.last?.optJSONArray("members") ?: return null
        for (i in 0 until ms.length()) {
            val m = ms.optJSONObject(i) ?: continue
            if (m.s("tv").isNotEmpty()) return m.s("tv") to m.d("sound_delay")
        }
        return null
    }
    // ---------------------------------------------------------------- the phone's timing with a TV
    /** How much earlier (+) or later (-) this phone plays than the room, when playing together with this TV - set by
     *  Line up with the TV or by hand, and kept on the phone for that TV. */
    var phoneOffs by mutableStateOf(0)       // (bumped when one changes, for the screens)
    private fun phoneOffKey(tv: String) = "phone_off:" + tv.trim().lowercase()
    fun phoneOff(tv: String): Double { phoneOffs; return Prefs.str(phoneOffKey(tv), "0").toDoubleOrNull() ?: 0.0 }
    private fun setPhoneOff(tv: String, v: Double) {
        Prefs.put(phoneOffKey(tv), String.format(java.util.Locale.US, "%.2f", v.coerceIn(-3.0, 3.0)))
        phoneOffs++
        // heard at once: it goes straight to its new place (evening out half a second would take about 20 seconds)
        val t = tg ?: return
        if (mReady() && tgGoing(t, t.last) && t.iseqLoaded == t.last.i("iseq")) {
            t.lastSeek = SystemClock.elapsedRealtime(); t.seekAt = mono(); mSeek(tgTarget(t, t.last))
        } else t.fix = true
    }
    fun phoneOffLabel(v: Double): String = when {
        abs(v) < 0.005 -> "as it is"
        v > 0 -> String.format(java.util.Locale.US, "%.2f s earlier", v)
        else -> String.format(java.util.Locale.US, "%.2f s later", -v)
    }
    val phoneOffChoices = listOf("-0.5" to "Earlier by half a second", "-0.1" to "Earlier by 0.1 s", "-0.05" to "Earlier by 0.05 s",
        "+0.05" to "Later by 0.05 s", "+0.1" to "Later by 0.1 s", "+0.5" to "Later by half a second", "0" to "Back to as it was (no change)")

    /** By hand: the phone's timing with the TV playing together, a step earlier or later (or back to none). */
    fun nudgePhone(step: String) {
        val (tv, _) = tgTv() ?: return
        val cur = phoneOff(tv)
        val v = when (step) { "0" -> 0.0; else -> cur - (step.toDoubleOrNull() ?: return) }   // (earlier = plays further ahead)
        setPhoneOff(tv, v)
        say("This phone with $tv: " + phoneOffLabel(phoneOff(tv)) + ".")
        launchSafe { lineUpLog(tv, "set by hand: " + phoneOffLabel(phoneOff(tv))) }
    }

    var lineUpBusy by mutableStateOf(false)
    class LineUpAsk(val tv: String, val cur: Double, val secs: Double, val behind: Double, val detail: String)
    /** A big change measured: waiting for "use it" (or not). */
    var lineUpAsk by mutableStateOf<LineUpAsk?>(null)

    fun lineUpAnswer(use: Boolean) {
        val a = lineUpAsk ?: return
        lineUpAsk = null
        launchSafe {
            if (use) lineUpSave(a.tv, a.secs, a.behind, a.detail + "; asked: used")
            else { lineUpLog(a.tv, "not used (" + phoneOffLabel(a.secs) + "); " + a.detail); say("Kept as it was.") }
        }
    }

    private suspend fun lineUpSave(tv: String, secs: Double, behind: Double, detail: String) {
        setPhoneOff(tv, secs)
        say(String.format(java.util.Locale.US, "This phone was %.2f seconds %s %s. It now plays %s.", abs(behind), if (behind > 0) "behind" else "ahead of", tv, phoneOffLabel(secs)))
        lineUpLog(tv, "used: " + phoneOffLabel(secs) + "; " + detail)
    }

    /** What the phone heard and did, for the PC's log (so a wrong one can be looked into). */
    private suspend fun lineUpLog(tv: String, detail: String) {
        try { Api.post("/api/play/sound_delay", mapOf("tv" to tv, "secs" to "0", "how" to "phone", "detail" to detail)) } catch (e: ApiError) { }
    }

    /** The room's clock at one moment: where it is at a moment of this phone's clock. */
    private class RoomSnap(val pos0: Double, val goAt: Double, val rate: Double, val off: Double, val seq: Int) {
        fun at(monoT: Double) = pos0 + max(0.0, monoT + off - goAt) * rate
    }
    private fun roomSnap(t: Tg): RoomSnap? {
        val d = t.last
        if (!tgHasClock(t, d) || d.d("go_at") <= 0) return null
        return RoomSnap(d.d("pos0"), d.d("go_at"), d.d("rate").let { if (it > 0) it else 1.0 }, t.off, d.i("seq"))
    }

    /** One listen: the sound heard, and where in the video it was against the PC's sound (seconds behind the room). */
    // (the TV keeps its own time whatever the room does, so while listening to it only a skip or a pause matters; this
    //  phone follows the room, so while listening to it the room mustn't move at all)
    private suspend fun lineUpListen(t: Tg, secs: Int, strict: Boolean): Triple<LineUp.Result, RoomSnap, LineUp.Heard>? {
        val r = roomSnap(t) ?: return null
        val js = t.last.i("jseq")
        val heard = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { LineUp.listen(secs) { mono() } } ?: return null
        val r2 = roomSnap(t) ?: return null
        if (tg !== t || (strict && r2.seq != r.seq) || t.last.i("jseq") != js || !tgGoing(t, t.last) || t.last.i("iseq") != t.iseqLoaded) return null
        val p0 = r.at(heard.monoAt0)
        val refStart = max(0.0, p0 - LineUp.SPAN_S)
        val len = heard.pcm.size.toDouble() / LineUp.RATE + 2 * LineUp.SPAN_S
        val q = "room=${enc(t.room)}&cid=${enc(Prefs.cid)}&from=" + String.format(java.util.Locale.US, "%.3f", refStart) +
            "&len=" + String.format(java.util.Locale.US, "%.3f", len) + ((t.aidx ?: vd?.aidx)?.let { "&aidx=$it" } ?: "")
        val bytes = Api.getBytes("/api/play/together/ref?$q")
        if (bytes == null || bytes.size < LineUp.RATE) return null
        val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            LineUp.measure(heard.pcm, LineUp.bytesToPcm(bytes), p0, refStart)
        }
        return Triple(res, r, heard)
    }

    /**
     * "Line up with the TV": the phone listens to the TV (its own sound off), then to itself, and moves itself - earlier
     * or later - so the two are heard together. Both are heard the same way, through the same microphone, so the only
     * difference left is how far apart the TV and the phone are. The TV isn't changed.
     */
    fun lineUp(act: android.app.Activity?) {
        val t = tg ?: return
        val (tv, _) = tgTv() ?: run { say("There's no TV playing together with this phone."); return }
        if (lineUpBusy) return
        val c = act ?: PlayerHolder.app
        if (androidx.core.content.ContextCompat.checkSelfPermission(c, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            if (act != null) androidx.core.app.ActivityCompat.requestPermissions(act, arrayOf(android.Manifest.permission.RECORD_AUDIO), 7)
            say("The phone needs the microphone to listen to the TV - allow it, then choose Line up with the TV again.")
            return
        }
        if (!tgGoing(t, t.last)) { say("Start playing first - the phone listens to the TV while it plays."); return }
        lineUpBusy = true
        val vol = exo.volume
        val cur = phoneOff(tv)
        launchSafe {
            try {
                // 1. the TV, with this phone's sound off
                say("Listening to $tv for 10 seconds - keep the room quiet…")
                exo.volume = 0f
                kotlinx.coroutines.delay(400)
                val a = lineUpListen(t, 10, strict = false)
                exo.volume = vol
                if (a == null) { say("It paused or moved while listening, or the microphone couldn't be used - try again while it plays."); return@launchSafe }
                val (tvRes, r1, _) = a
                val tvDetail = "the TV: " + tvRes.detail
                if (tvRes.lateS == null) {
                    lineUpLog(tv, "not used (couldn't hear the TV clearly); $tvDetail")
                    say("Couldn't hear $tv clearly enough - nothing changed. Try again during talking, with the TV a little louder or the phone closer to it.")
                    return@launchSafe
                }
                // 2. this phone itself (once it has settled after its sound came back)
                for (i in 0 until 30) { if (!t.fix) break; kotlinx.coroutines.delay(100) }
                kotlinx.coroutines.delay(500)
                say("Now listening to this phone for 6 seconds…")
                kotlinx.coroutines.delay(1500)
                // (the room may move to the TV meanwhile - then this phone settles and it listens again, up to 3 times)
                var b: Triple<LineUp.Result, RoomSnap, LineUp.Heard>? = null
                for (n in 0 until 3) {
                    if (n > 0) { for (i in 0 until 30) { if (!t.fix) break; kotlinx.coroutines.delay(100) }; kotlinx.coroutines.delay(500) }
                    b = lineUpListen(t, 6, strict = true)
                    if (b != null || tg !== t || !tgGoing(t, t.last)) break
                }
                if (b == null) { say("It paused or moved while listening, or the microphone couldn't be used - try again while it plays."); return@launchSafe }
                val (phRes, r2, h2) = b
                val detail = "$tvDetail; this phone: " + phRes.detail
                if (phRes.lateS == null) {
                    lineUpLog(tv, "not used (couldn't hear the phone clearly); $detail")
                    say("Couldn't hear this phone clearly enough - nothing changed. Turn the phone up a little and try again.")
                    return@launchSafe
                }
                // how far behind the TV this phone is, at one moment (allowing for the room having moved in between)
                val w = h2.monoAt0
                val behind = (r1.at(w) - tvRes.lateS) - (r2.at(w) - phRes.lateS)
                val full = String.format(java.util.Locale.US, "the TV %.2f s and the phone %.2f s behind the room; ", tvRes.lateS, phRes.lateS) + detail
                if (abs(behind) < 0.04) { lineUpLog(tv, "already in step; $full"); say("This phone is already in step with $tv."); return@launchSafe }
                val secs = Math.round((cur + behind).coerceIn(-3.0, 3.0) * 100) / 100.0
                // (only noted for now: what it hears can't be trusted to set the timing yet - see the PC's log)
                lineUpLog(tv, "measured, not used: would be " + phoneOffLabel(secs) + "; " + full)
                say(String.format(java.util.Locale.US, "This phone sounded %.2f seconds %s %s. Nothing was changed - to try it, use This phone's timing, %s.",
                    abs(behind), if (behind > 0) "behind" else "ahead of", tv, phoneOffLabel(secs)))
            } catch (e: ApiError) {
                say(e.message ?: "")
            } finally {
                exo.volume = vol
                lineUpBusy = false
            }
        }
    }

    /** The headphones came out (or the sound was taken) while playing together: a pause for everyone. */
    private fun tgPauseHere() {
        val t = tg ?: return
        t.aheadJob?.cancel(); t.aheadJob = null
        if (!tgCan) { t.localHold = true; exo.pause(); say("Paused here only - ${t.last.s("owner").ifEmpty { "someone else" }} controls playing together. Press Play to catch up."); return }
        t.held = true; t.heldAsk = SystemClock.elapsedRealtime()
        tgControl("pause", emptyMap(), "Paused for everyone.")
    }

    /** The PC let go of this phone (no signal for a few minutes): it kept playing, and joins the same room again by
     *  itself, then goes to where the others are. Only when the room has really ended does it stop. */
    private fun tgRejoin(t: Tg, msg: String) {
        if (t.rejoining) return
        t.rejoining = true
        scope.launch {
            val d = try {
                Api.post("/api/play/together/join", mapOf("cid" to Prefs.cid, "room" to t.room, "mode" to tgMode(), "dev" to devName))
            } catch (e: ApiError) {
                t.rejoining = false
                if (e.login && tg === t) signedOut(e.message ?: "")
                return@launch                                   // no connection yet: the next beat tries again
            } catch (e: CancellationException) { throw e } catch (e: Exception) { t.rejoining = false; return@launch }
            if (tg !== t) return@launch
            t.rejoining = false
            if (d.err().isNotEmpty() || d.s("id").isEmpty() || d.b("gone")) { tgEnd(msg); return@launch }
            t.jseq = -1                 // (so it goes straight to where the others are)
            t.msgSeq = d.i("msg_seq")
            say("Back with the others.")
            tgApply(d)
        }
    }

    fun tgControl(action: String, extra: Map<String, String> = emptyMap(), okText: String? = null) {
        val t = tg ?: return
        launchSafe {
            val d = Api.post("/api/play/together/control", mapOf("cid" to Prefs.cid, "room" to t.room, "action" to action) + extra)
            if (tg !== t) return@launchSafe
            if (d.err().isNotEmpty()) say(d.err()) else if (okText != null) say(okText)
            tgApply(d)
        }
    }

    private fun tgEnded() { val t = tg ?: return; tgControl("ended", mapOf("item" to t.last.s("item"))) }

    private fun tgNotYours() = say("Only ${tg?.last?.s("owner")?.ifEmpty { null } ?: "the one who started it"} can do that for everyone - ask them to let you.")

    /** The one who controls it lets someone else control it too (this time, or always), or stops letting them. */
    fun tgAllow(who: String, allow: Boolean, always: Boolean) {
        val t = tg ?: return
        launchSafe {
            val d = Api.post("/api/play/together/allow", mapOf("cid" to Prefs.cid, "room" to t.room, "who" to who, "allow" to if (allow) "1" else "0", "always" to if (always) "1" else "0"))
            say(d.err().ifEmpty { d.s("message") })
            if (tg === t && d.s("id").isNotEmpty()) tgApply(d)
        }
    }

    /** Settings: the people always let control playing together that she starts. */
    val tgAllowList: List<String> get() = me?.optJSONArray("tg_allow").strs()
    fun setTgAllow(name: String, on: Boolean) = launchSafe {
        val d = Api.post("/api/play/tg_allow", mapOf("who" to name, "on" to if (on) "1" else "0"))
        if (d.err().isNotEmpty()) { say(d.err()); return@launchSafe }
        me = me?.let { JSONObject(it.toString()).put("tg_allow", d.optJSONArray("tg_allow")) }
        say(if (on) "$name can always control playing together that you start." else "$name can't control playing together that you start, unless you let them.")
    }
    suspend fun peopleNames(): List<String> = Api.get("/api/play/people").optJSONArray("people").objs().map { it.s("name") }.filter { it.isNotEmpty() }

    fun tgCmd(c0: String) {
        val t = tg ?: return
        val d = t.last
        var c = c0
        if (c == "volup" || c == "voldown") { say("Use the phone's volume buttons."); return }
        // Stop: for everyone by the one who controls it; anyone else leaves (the others carry on) - and is told so
        if (c == "stop") {
            if (tgCan) tgStopAll()
            else { tgLeave(true); say("You left - only ${d.s("owner").ifEmpty { "the one who controls it" }} can stop it for everyone, so the others carry on.") }
            return
        }
        // someone else controls it: Pause pauses here only, Play catches up with the others
        if (!tgCan) {
            if (c == "playpause") c = if (t.localHold) "play" else "pause"
            when (c) {
                "pause" -> { t.localHold = true; exo.pause(); say("Paused here only - ${d.s("owner").ifEmpty { "someone else" }} controls playing together. Press Play to catch up.") }
                "play", "unpause" -> if (t.localHold) { t.localHold = false; t.jseq = -1; say("Catching up with the others.") } else tgNotYours()
                else -> tgNotYours()
            }
            tick++
            return
        }
        if (c == "playpause") c = if (d.b("want") && !d.b("waiting")) "pause" else "play"
        if (c == "unpause") c = "play"
        if (c == "play") t.held = false
        if (c == "play") { tgControl("play", emptyMap(), if (d.b("waiting")) "Starting." else "Playing."); return }
        if (c == "pause") { tgControl("pause", emptyMap(), "Paused."); return }
        val now = if (mReady()) mTime() else d.d("pos")
        if (c == "back30" || c == "fwd30") {
            val np = max(0.0, now + if (c == "back30") -30.0 else 30.0)
            tgControl("seek", mapOf("pos" to np.toString()), (if (c == "back30") "Back" else "Forward") + " 30 seconds. Now at ${fmtTime(np)}.")
            return
        }
        if (t.kind == "book" && (c == "next" || c == "prev")) {
            val ch = bk?.chapters ?: emptyList()
            if (ch.isEmpty()) { say("This book has no chapters."); return }
            var i = chapterAt(now)
            if (c == "next") { if (i + 1 >= ch.size) { say("This is the last chapter."); return }; i++ }
            else { if (i < 0) i = 0 else if (now - ch[i].start < 5 && i > 0) i-- }
            tgControl("seek", mapOf("pos" to ch[i].start.toString()), chName(ch, i))
            return
        }
        if (c == "next") tgControl("next")
    }

    /** Stop for everyone: the other phones stop too (and are told who stopped it). Tried a few times; she's told if
     *  the PC couldn't be reached (the others may then still be playing). */
    fun tgStopAll() {
        val t = tg ?: return
        seenInvites.add(t.room)
        tgJob?.cancel()
        tg = null
        stopPhone(true)
        scope.launch {
            var ok = false
            var no = ""
            for (i in 0 until 4) {
                if (i > 0) delay(2000L * i)
                try {
                    val d = Api.post("/api/play/together/control", mapOf("cid" to Prefs.cid, "room" to t.room, "action" to "stop"))
                    ok = d.b("gone") || d.err().isEmpty()
                    if (!ok) { no = d.err(); break }                 // (the PC said no - not worth asking again)
                } catch (e: ApiError) { if (e.login) break } catch (e: CancellationException) { throw e } catch (e: Exception) { }
                if (ok) break
            }
            // (said no: this phone leaves at least, so it isn't left in it)
            if (no.isNotEmpty()) try { Api.post("/api/play/together/control", mapOf("cid" to Prefs.cid, "room" to t.room, "action" to "leave")) } catch (e: Exception) { }
            say(if (ok) "Stopped for everyone." else if (no.isNotEmpty()) "$no You left; the others carry on." else "Couldn't reach the PC - the others may still be playing.")
            try { pollInvites() } catch (e: Exception) { }
        }
    }

    /** Playing together with someone else in it now (nobody else yet, or they've all left: Stop just stops). */
    val tgShared: Boolean get() { tick; return tg?.last?.optJSONArray("others").strs().isNotEmpty() && tgCan }

    /** What the Stop button says: just Stop (playing together, whoever controls it is then asked: just them, or everyone;
     *  anyone else stops just themselves). */
    val stopLabel: String get() { tick; return "Stop" }

    /** Stop, from the app's own buttons: playing together with others, she's asked first (it stops them too). */
    var askStopAll by mutableStateOf<(() -> Unit)?>(null)
    fun stopPressed(after: () -> Unit = {}) {
        if (tgShared) { askStopAll = after; return }
        cmd("stop"); Api.asPass = ""; after()       // (its place was kept as it stopped)
    }

    /** A TV: the app isn't on the screen any more. Home stops a video (as Back does); so does another input or turning the
     *  TV off while it plays - only one that was paused is still there after the screen saver. Playing together, this TV
     *  leaves and the others carry on. What is only listened to (a book) carries on, and a phone can still send something:
     *  that line is a service of its own. True if it stopped one. */
    fun tvLeft(home: Boolean): Boolean {
        if (!isTv || mode != Mode.VIDEO || (!home && !exo.playWhenReady)) return false
        if (tg != null) tgLeave(true) else stopPhone(true)
        Api.asPass = ""
        W.player = false
        return true
    }

    /** The app was swiped away: playing together and not playing now, it leaves the room - so the others can't
     *  start it again later on a phone with no notification. True if it left. */
    fun leaveIfIdle(playing: Boolean): Boolean {
        val t = tg ?: return false
        val roomPlays = t.last.b("want") && !t.last.b("waiting")
        if (roomPlays && (playing || t.waitingAhead)) return false
        tgLeave(true)
        return true
    }

    fun tgLeave(quiet: Boolean) {
        val t = tg ?: return
        seenInvites.add(t.room)
        tgJob?.cancel()
        tg = null
        stopPhone(true)
        if (!quiet) say("You left playing together.")
        scope.launch {
            try { Api.post("/api/play/together/control", mapOf("cid" to Prefs.cid, "room" to t.room, "action" to "leave")) } catch (e: Exception) { }
            pollInvites()
        }
    }

    private fun tgEnd(msg: String?) {
        tgJob?.cancel()
        tg = null; inviting = null
        stopPhone(true)
        if (msg != null) say(msg)
        scope.launch { pollInvites() }
    }

    private fun tgStatus(t: Tg): St {
        val d = t.last
        val others = d.optJSONArray("others").strs()
        val names = others.joinToString(" and ")
        val ready = mReady()
        val part = when {
            t.kind == "book" -> "the book"
            t.role == "video" -> "the video"
            loc?.ready == true && loc?.hasAd == false -> "the soundtrack (this one has no audio description)"
            else -> "the audio"
        }
        val state = when {
            !ready -> "Getting $part ready" + (loc?.let { if (!it.ready && it.progress > 0) ", ${it.progress} percent" else "" } ?: "") + "."
            d.b("waiting") -> if (others.isNotEmpty()) "Waiting for ${d.optJSONArray("not_ready").strs().joinToString(" and ").ifEmpty { names }} to be ready."
                else "Waiting for someone to join. Press Play to start now."
            d.optJSONArray("hold").strs().isNotEmpty() -> "Waiting a moment for ${d.optJSONArray("hold").strs().joinToString(" and ")} to catch up."
            d.b("want") -> "Playing."
            else -> "Paused."
        }.let { if (ready && d.s("status").isNotEmpty()) d.s("status") else it }
        val pos = if (ready) mTime() else d.d("pos")
        val ch = if (t.kind == "book" && bk?.ready == true && bk?.chapters?.isNotEmpty() == true) chapterAt(pos) else -1
        var text = (if (others.isNotEmpty()) "Together with $names" else "Playing together") + ": ${d.s("title")}. $state ${fmtTime(pos)}" +
            (if (d.d("runtime") > 0) " of ${fmtTime(d.d("runtime"))}" else "") + "."
        if (ch >= 0) text += " " + chName(bk!!.chapters, ch)
        if (ready && t.kind != "book") text += " " + when {
            t.role == "video" -> "You have the video."
            loc?.hasAd == false -> "You hear the soundtrack."
            audioOnly -> ""
            else -> "You hear the audio description."
        }
        val chs = bk?.chapters?.size ?: 0
        return St(true, !(d.b("want") && !d.b("waiting")), text,
            hasNext = if (t.kind == "video") d.b("has_next") else (ch >= 0 && ch < chs - 1),
            book = t.kind == "book", hasPrev = ch >= 0, bookId = d.s("item"), title = d.s("title"),
            video = t.role == "video" && t.kind != "book")
    }

    // ---------------------------------------------------------------- control only
    /** What a partner (or your own TV) plays, controlled from here without joining to listen - what the PC said last. The
     *  same player opens as if it played here: its cover, the time, the chapters, the speed. Nothing plays on this one. */
    var rc by mutableStateOf<JSONObject?>(null)
    var rcChapters by mutableStateOf(listOf<Ch>())
    var rcAuthor by mutableStateOf("")
    private var rcAt = 0L
    private var rcBusy = false
    private var rcJob: Job? = null
    val rcOn: Boolean get() = rc != null && tg == null && mode == Mode.NONE
    val rcBook: Boolean get() = rc?.s("kind") == "book"
    fun rcWhere() = rc?.s("on").orEmpty().ifEmpty { "the other device" }

    /** Where it's at now (counted on from what the PC said last). */
    fun rcPos(): Double {
        val d = rc ?: return 0.0
        val p = d.d("pos") + if (d.b("run")) (SystemClock.elapsedRealtime() - rcAt) / 1000.0 * d.d("rate").let { if (it > 0) it else 1.0 } else 0.0
        val len = d.d("runtime")
        return if (len > 0) minOf(p, len) else p
    }

    private fun rcGot(d: JSONObject) {
        val was = rc?.s("item")
        rcAt = SystemClock.elapsedRealtime(); rc = d
        if (was != d.s("item")) {
            rcChapters = emptyList(); rcAuthor = ""
            if (d.s("kind") == "book") scope.launch {
                try {
                    val b = Api.get("/api/play/books/book?id=${enc(d.s("item"))}")
                    if (rc?.s("item") == d.s("item")) { rcChapters = b.optJSONArray("chapters").objs().map { Ch.of(it) }; rcAuthor = b.s("author") }
                } catch (e: Exception) { }
            }
        }
    }

    fun rcOpen(room: String) = launchSafe {
        val d = Api.post("/api/play/together/remote", mapOf("cid" to Prefs.cid, "room" to room))
        if (d.err().isNotEmpty()) { say(d.err()); pollInvites(); return@launchSafe }
        if (mode != Mode.NONE) stopPhone(true)
        rcBusy = false
        rc = null; rcGot(d)
        browse = false; W.player = true
        say("You control ${d.s("title")} on ${rcWhere()}. Nothing plays here.")
        pollInvites()
        rcJob?.cancel()
        rcJob = scope.launch {
            while (rc != null) {
                delay(1500)
                if (!foreground || rcBusy) continue
                val id = rc?.s("id") ?: break
                try {
                    val x = Api.get("/api/play/together/remote?cid=${enc(Prefs.cid)}&room=${enc(id)}")
                    if (rc?.s("id") != id || rcBusy) continue
                    if (x.b("gone")) { rcEnd(x.s("msg")); break }
                    if (x.s("id").isNotEmpty()) rcGot(x)
                } catch (e: CancellationException) { throw e } catch (e: Exception) { }
            }
        }
    }

    private fun rcEnd(msg: String) {
        val on = rcOn
        rc = null; rcChapters = emptyList()
        if (on) W.player = false
        if (msg.isNotEmpty()) say(msg)
        scope.launch { pollInvites() }
        rcJob?.cancel(); rcJob = null
    }

    /** play, pause, skip (by), seek (pos), rate, next, prev, stop */
    private fun rcDo(action: String, more: Map<String, String> = emptyMap(), done: String = "") {
        val id = rc?.s("id") ?: return
        rcBusy = true
        scope.launch {
            try {
                val x = Api.post("/api/play/together/remote_do", mapOf("cid" to Prefs.cid, "room" to id, "action" to action) + more)
                if (rc?.s("id") != id) return@launch
                if (x.b("gone")) { rcEnd(if (action == "stop") "Stopped." else x.s("msg")); return@launch }
                if (x.s("id").isNotEmpty()) rcGot(x)
                say(x.err().ifEmpty { done.ifEmpty {
                    if (x.s("kind") == "book") chName(rcChapters, chapterAt(x.d("pos"))).ifEmpty { x.s("chapter") } else x.s("title")
                } })
            } catch (e: CancellationException) { throw e } catch (e: Exception) { say("Couldn't reach the PC.") } finally { rcBusy = false }
        }
    }

    private fun rcCmd(c: String) {
        val m = Regex("^(back|fwd)(\\d+)$").find(c)
        val playing = rc?.b("playing") == true
        when {
            m != null -> {
                val by = (if (m.groupValues[1] == "back") -1 else 1) * (m.groupValues[2].toIntOrNull() ?: 30)
                rcDo("skip", mapOf("by" to by.toString()), "${if (by < 0) "Back" else "Forward"} ${abs(by)} seconds. Now at ${fmtTime(max(0.0, rcPos() + by))}.")
            }
            c == "pause" || c == "playpause" && playing -> rcDo("pause", done = "Paused.")
            c == "play" || c == "unpause" || c == "playpause" -> rcDo("play", done = "Playing.")
            c == "next" || c == "prev" || c == "stop" -> rcDo(c)
            else -> say("That can only be changed on the device that plays it.")
        }
    }

    fun rcClose(quiet: Boolean = false) {
        val id = rc?.s("id") ?: return
        rcEnd(if (quiet) "" else "Done. It carries on there.")
        scope.launch { try { Api.post("/api/play/together/remote_do", mapOf("cid" to Prefs.cid, "room" to id, "action" to "leave")) } catch (e: Exception) { } }
    }

    fun rcJoin() { val id = rc?.s("id") ?: return; rc = null; rcChapters = emptyList(); rcJob?.cancel(); rcJob = null; W.player = false; tgJoin(id) }

    private fun rcStatus(d: JSONObject): St {
        val pos = rcPos(); val i = chapterAt(pos)
        return St(true, !d.b("playing"), "Controlling ${rcWhere()}: ${d.s("title")}. ${d.s("status")} ${fmtTime(pos)}" +
            (if (d.d("runtime") > 0) " of ${fmtTime(d.d("runtime"))}" else "") + "." + (if (i >= 0) " " + chName(rcChapters, i) else ""),
            hasNext = d.b("has_next"), book = rcBook, hasPrev = d.b("has_prev"), bookId = if (rcBook) d.s("item") else "", title = d.s("title"))
    }

    private val invNo = mutableSetOf<String>()
    fun inviteLine(r: JSONObject): String {
        val w = (if (r.s("kind") == "book") "listen to " else "watch ") + r.s("title")
        val others = r.optJSONArray("names").strs().filter { it != r.s("by") }
        // a play together partner playing it: theirs to join
        if (r.b("partner")) return "${r.s("by")} is ${if (r.s("kind") == "book" || r.s("mode") == "audio" || audioOnly) "listening to" else "watching"} ${r.s("title")}" +
            (if (r.s("dev").isNotEmpty()) " on their ${r.s("dev")}" else "") + " - you're play together partners. Join to ${if (r.s("kind") == "book") "listen" else "watch"} with them, in step."
        if (r.b("tv")) return "Your ${r.s("dev").ifEmpty { "TV" }} is playing ${r.s("title")}. Join to carry on here, in step with it."
        if (r.b("self")) return "Take ${r.s("title")} with you: Join plays it here, in step with the TV."
        return (if (r.b("invited")) "${r.s("invited_by").ifEmpty { r.s("by") }} invites you to $w together"
                else "${r.s("by")} is playing ${r.s("title")} together") + (if (others.isNotEmpty()) " (with ${others.joinToString(", ")})." else ".")
    }

    fun inviteNo(r: JSONObject) {
        invNo.add(r.s("id")); invites = invites.filter { it.s("id") != r.s("id") }
        TogetherNote.cancel(r.s("id"))
        if (r.b("invited")) launchSafe { Api.post("/api/play/together/decline", mapOf("room" to r.s("id"))) }
        say("Okay.")
    }

    /** Asks to this person to be play together partners (a card each on Home, and a notification once). */
    var partnerAsks by mutableStateOf(listOf<JSONObject>())
    private val seenAsks = mutableSetOf<String>()
    suspend fun pollPartnerAsks() {
        if (me == null || offline) return
        try {
            val l = Api.get("/api/play/partners").optJSONArray("partners").objs().filter { it.b("asked_me") }
            partnerAsks = l
            for (p in l) if (seenAsks.add(p.s("id"))) {
                val line = "${p.s("partner")} asks you to be play together partners for ${p.s("title")}."
                if (foreground) say("$line The answer buttons are on Home.")
                TogetherNote.show("pa:" + p.s("id"), line)
            }
        } catch (e: Exception) { }
    }

    suspend fun pollInvites() {
        try { pollPartnerAsks() } catch (e: Exception) { }
        if (tg != null || me == null) { invites = emptyList(); return }
        try {
            val d = Api.get("/api/play/together/list?cid=${enc(Prefs.cid)}")
            if (tg != null) return
            val rs = d.optJSONArray("rooms").objs().filter { it.s("id") !in invNo && it.s("id") != rc?.s("id") }
            invites = rs
            TogetherNote.keepOnly(rs.map { it.s("id") }.toSet(), partnerAsks.map { it.s("id") }.toSet())
            for (r in rs) {
                if (seenInvites.add(r.s("id") + if (r.b("invited")) ":i" else "")) {     // (again when an invitation comes for a room already listed)
                    if (foreground) say(inviteLine(r) + " The Join button is at the top.")
                    // an invitation: a notification on the phone too, with the app open or not
                    if (r.b("invited")) TogetherNote.show(r.s("id"), inviteLine(r))
                }
            }
        } catch (e: ApiError) {
            if (e.login) signedOut(e.message ?: "")
        }
    }
}
