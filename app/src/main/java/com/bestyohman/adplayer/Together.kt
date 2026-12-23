package com.bestyohman.adplayer

import android.app.Notification
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.Locale

/** A phone notification for a play together invitation (while the app is in the background). */
object TogetherNote {
    private const val CHANNEL = "together"      // (invitations, heads-up: the ongoing one has a channel of its own)
    private val posted = mutableSetOf<String>()
    private fun nm() = PlayerHolder.app.getSystemService(NotificationManager::class.java)

    fun show(room: String, text: String) {
        try {
            val c = PlayerHolder.app
            val nm = nm()
            if (Build.VERSION.SDK_INT >= 26) {
                // (made quiet by 1.58's "Playing together" notification when that came first: made again, heads-up)
                val ch = nm.getNotificationChannel(CHANNEL)
                if (ch != null && ch.importance == NotificationManager.IMPORTANCE_LOW && ch.name == "Playing together") nm.deleteNotificationChannel(CHANNEL)
                if (nm.getNotificationChannel(CHANNEL) == null)
                    nm.createNotificationChannel(NotificationChannel(CHANNEL, "Play together invitations", NotificationManager.IMPORTANCE_HIGH))
            }
            val open = PendingIntent.getActivity(c, room.hashCode(), Intent(c, MainActivity::class.java)
                .setData(Uri.parse("adplayer://invite?room=$room")).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val join = PendingIntent.getActivity(c, room.hashCode() + 1, Intent(c, MainActivity::class.java)
                .setData(Uri.parse("adplayer://join?room=$room")).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(c)
            @Suppress("DEPRECATION")
            val n = b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Play together")
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .addAction(Notification.Action.Builder(null, "Join", join).build())
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_SOCIAL)
                .setPriority(Notification.PRIORITY_HIGH)
                .build()
            nm.notify(room.hashCode(), n); posted.add(room)
        } catch (e: Exception) { }
    }

    fun cancel(room: String) { try { nm().cancel(room.hashCode()); posted.remove(room) } catch (e: Exception) { } }
    fun cancelAll() { posted.toList().forEach { cancel(it) } }
    /** Rooms that have ended, and partner asks answered or taken back: their notifications go (a partner ask's
     *  is kept while it's still asked - it went within seconds, taken for a room that had ended). */
    fun keepOnly(rooms: Set<String>, asks: Set<String>) {
        posted.filter { if (it.startsWith("pa:")) it.removePrefix("pa:") !in asks else it !in rooms }.forEach { cancel(it) }
    }
}

/** What's going on while playing together: one line (who paused it, too), what each phone is doing, and Invite. */
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun TogetherBox(fg: Color, sub: Color, line: Color, modifier: Modifier = Modifier, compact: Boolean = false, status: Boolean = true) {
    // (drawn again with each answer from the PC: what it shows isn't kept anywhere Compose watches by itself - without
    //  this it stayed on the first answer, "Loading on this device...", until the app was left and opened again)
    @Suppress("UNUSED_VARIABLE") val tick = Engine.tick
    val t = Engine.tg ?: return
    val d = t.last
    Column(modifier) {
        val st = d.s("status")
        if (status && st.isNotEmpty()) Text(st, color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (compact) return@Column
        val ppl = d.optJSONArray("people").objs()
        if (ppl.isNotEmpty()) FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ppl.forEach { p ->
                val ok = p.s("state") == "playing" || p.s("state") == "ready"
                val ctl = if (p.b("owner")) " (controls it)" else if (p.b("control")) " (can control it)" else ""
                Text((if (p.b("me")) "You" else p.s("name")) + ctl + ": " + p.s("state_text").ifEmpty { p.s("state") }, color = fg, fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).border(if (Look.low) Look.line else 1.dp, if (ok) EGreen else line, RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp))
            }
        }
        var ctlOpen by remember { mutableStateOf(false) }
        // the others, once each (a person on two devices is one)
        val others = ppl.filter { !it.b("me") && !it.b("owner") && it.s("who").isNotEmpty() }.distinctBy { it.s("who") }
        if (!d.optBoolean("can_control", true) && d.s("owner").isNotEmpty())
            Text("${d.s("owner")} controls it - your Pause pauses just you.", color = sub, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { Engine.inviteOpen() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Invite people", color = fg, fontWeight = FontWeight.Bold) }
            if (d.b("is_owner") && others.isNotEmpty()) TextButton(onClick = { ctlOpen = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Who can control it", color = fg) }
        }
        if (ctlOpen) ChoiceDialog("Who can control it", others.flatMap { p ->
            val n = p.s("name"); val w = p.s("who")
            if (p.b("control")) listOf("$w|0|0" to "Stop letting $n control it")
            else listOf("$w|1|0" to "Let $n control it", "$w|1|1" to "Always let $n control it")
        }, "", { k -> val x = k.split("|"); Engine.tgAllow(x[0], x[1] == "1", x[2] == "1") }, { ctlOpen = false })
    }
}

/** Settings: the people always let control playing together that she starts (ticked: always). */
@Composable
fun TgAllowDialog(onClose: () -> Unit) {
    var names by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(Unit) { names = try { Engine.peopleNames() } catch (e: Exception) { emptyList() } }
    @Suppress("UNUSED_VARIABLE") val t = Engine.tick
    val on = Engine.tgAllowList
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Who can control playing together", modifier = Modifier.semantics { heading() }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("When you start playing together, only you (on any of your devices) can play, pause, skip or stop it for everyone. Tick the people who can always do it too. A play together partner you tick can also control what you play from their own phone without joining to listen (Control only).")
                val l = names
                if (l == null) Text("Getting the people…", modifier = Modifier.padding(top = 8.dp))
                else if (l.isEmpty()) Text("Nobody else can sign in to the player.", modifier = Modifier.padding(top = 8.dp))
                else l.forEach { n ->
                    val ticked = on.contains(n.trim().lowercase())
                    Row(Modifier.fillMaxWidth().toggleable(value = ticked, role = Role.Checkbox) { Engine.setTgAllow(n, it) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = ticked, onCheckedChange = null)
                        Text(n, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } }
    )
}

/** Control only: what a partner (or your own TV) plays, controlled from here - nothing plays on this device. */
@Composable
fun RemoteDialog() {
    val d = Engine.rc ?: return
    val book = d.s("kind") == "book"
    val first = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (Engine.isTv) { kotlinx.coroutines.delay(200); runCatching { first.requestFocus() } } }
    @Composable
    fun B(t: String, m: Modifier = Modifier, main: Boolean = false, onTap: () -> Unit) =
        WhitePill(t, null, m.heightIn(min = 52.dp), dark = !main, size = 17, onClick = onTap)
    AlertDialog(
        onDismissRequest = { Engine.rcClose() },
        title = { Text("Controlling ${d.s("on").ifEmpty { "it" }}", modifier = Modifier.semantics { heading() }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(d.s("title"), color = EFg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(d.s("status"), color = EFg, fontSize = 16.sp)
                Text(fmtTime(d.d("pos")) + (if (d.d("runtime") > 0) " of ${fmtTime(d.d("runtime"))}" else "") +
                    (if (d.s("chapter").isNotEmpty()) ". ${d.s("chapter")}" else ""), color = ESub, fontSize = 15.sp)
                B(if (d.b("playing")) "Pause" else "Play", Modifier.fillMaxWidth().focusRequester(first), main = true) { Engine.rcDo(if (Engine.rc?.b("playing") == true) "pause" else "play") }
                B("Back 30 seconds", Modifier.fillMaxWidth()) { Engine.rcDo("skip", -30) }
                B("Forward 30 seconds", Modifier.fillMaxWidth()) { Engine.rcDo("skip", 30) }
                if (d.b("has_prev")) B("Previous chapter", Modifier.fillMaxWidth()) { Engine.rcDo("prev") }
                if (d.b("has_next")) B(if (book) "Next chapter" else "Next episode", Modifier.fillMaxWidth()) { Engine.rcDo("next") }
                B("Stop it there", Modifier.fillMaxWidth()) { Engine.rcDo("stop") }
                B(if (book) "Join to listen" else "Join", Modifier.fillMaxWidth()) { Engine.rcJoin() }
                Text(Engine.rcSaid, color = ESub, fontSize = 15.sp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        },
        confirmButton = { TextButton(onClick = { Engine.rcClose() }) { Text("Done controlling") } }
    )
}

/** Delete: what to delete, then a confirm that names it (it can't be undone). */
@Composable
fun DeleteDialog() {
    val a = Engine.delAsk ?: return
    val c = Engine.delPick
    if (c == null) {
        ChoiceDialog("Delete - what?", a.choices.mapIndexed { i, x -> i.toString() to "${x.label} - ${x.detail}" }, "",
            { Engine.delPick = a.choices.getOrNull(it.toIntOrNull() ?: -1) }, { if (Engine.delPick == null) Engine.deleteCancel() })
        return
    }
    val what = c.label.replaceFirstChar { it.lowercase() }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { Engine.deleteCancel() },
        title = { Text("Delete?") },
        text = { Text("Delete $what: ${c.detail}? It's deleted from " + (if (a.kind == "video") "Emby" else "Audiobookshelf") +
            " and the files are removed from the drive. This can't be undone.") },
        confirmButton = {
            androidx.compose.material3.Button(onClick = { Engine.deleteDo() },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color(0xFFC0392B), contentColor = androidx.compose.ui.graphics.Color.White)) {
                Text(if (c.count > 1) "Delete all ${c.count}" else "Delete it")
            }
        },
        dismissButton = { TextButton(onClick = { Engine.deleteCancel() }) { Text("Cancel") } }
    )
}

/** Who to invite: only people who can sign in to the player. */
@Composable
fun InviteDialog() {
    val ppl = Engine.inviting ?: return
    val picked = remember(ppl) { mutableStateListOf<String>() }
    AlertDialog(
        onDismissRequest = { Engine.inviting = null },
        title = { Text(if (Engine.isTv) "Send it to a phone" else "Invite people to play together", modifier = Modifier.semantics { heading() }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text((if (Engine.isTv) "It keeps playing here. Whoever you pick presses Join on their phone and it plays there too, in step - to step away, or to watch together from somewhere else. " else "") +
                    "They see an invitation in AD Player (and a phone notification when one is set up). Only people who can sign in to the player are listed.",
                    fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                ppl.forEach { p ->
                    val n = p.s("name"); val on = n in picked
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Checkbox) { if (it) picked.add(n) else picked.remove(n) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = on, onCheckedChange = null)
                        Column(Modifier.padding(start = 10.dp)) {
                            Text(p.s("label").ifEmpty { n }, fontWeight = FontWeight.Bold)
                            Text((if (p.b("online")) "Using the app now" else "Not using the app right now") +
                                (if (p.b("notify")) " - gets a phone notification" else ""), fontSize = 13.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { Engine.inviteSend(picked.toList()) }, enabled = picked.isNotEmpty()) { Text("Invite") } },
        dismissButton = { TextButton(onClick = { Engine.inviting = null }) { Text("Not now") } }
    )
}

/** An Apple TV shows a code: she types it in once. */
@Composable
fun PairDialog() {
    val d = Engine.pairAsk ?: return
    var pin by remember(d) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { Engine.pairAsk = null },
        title = { Text("Pair ${d.name.substringBefore(" - pair")}") },
        text = {
            Column {
                Text("Type the code the TV shows.", modifier = Modifier.padding(bottom = 8.dp))
                OutlinedTextField(pin, { pin = it.filter { c -> c.isDigit() }.take(8) }, label = { Text("Code") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
            }
        },
        confirmButton = { TextButton(onClick = { Engine.pairFinish(pin) }, enabled = pin.length >= 4) { Text("Pair") } },
        dismissButton = { TextButton(onClick = { Engine.pairAsk = null }) { Text("Cancel") } }
    )
}

// ------------------------------------------------------------------------------------------- stats for nerds
@OptIn(UnstableApi::class)
object NetStats : AnalyticsListener {
    val loads = ArrayDeque<Pair<Long, Long>>()          // (when, bytes) of each piece loaded
    var dropped = 0L
    var lastLoadMs = 0L
    override fun onLoadCompleted(eventTime: AnalyticsListener.EventTime, loadEventInfo: LoadEventInfo, mediaLoadData: MediaLoadData) {
        synchronized(loads) {
            loads.addLast(System.currentTimeMillis() to loadEventInfo.bytesLoaded)
            while (loads.size > 60) loads.removeFirst()
        }
        lastLoadMs = loadEventInfo.loadDurationMs
    }
    override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) { dropped += droppedFrames }
    /** The sound goes straight on to the soundbar (Dolby, on a TV): it can't be played a touch faster or slower. */
    @Volatile var passthrough = false
    override fun onAudioTrackInitialized(eventTime: AnalyticsListener.EventTime, audioTrackConfig: androidx.media3.exoplayer.audio.AudioSink.AudioTrackConfig) {
        passthrough = !androidx.media3.common.util.Util.isEncodingLinearPcm(audioTrackConfig.encoding)
        // a TV: what sound it got and what it did with it, in the PC's log (why a book played in stereo couldn't be told)
        if (Engine.isTv) {
            val ch = Integer.bitCount(audioTrackConfig.channelConfig)
            tvLog("sound: $soundIn - " + if (passthrough) "passed straight on to the soundbar (${encName(audioTrackConfig.encoding)})"
                else "played here as $ch-channel sound" + (if (decoder.isNotEmpty()) " (decoded by $decoder)" else ""))
        }
    }
    /** What sound is coming in, and what decodes it (for the TV's log line). */
    @Volatile private var soundIn = "?"
    @Volatile private var decoder = ""
    override fun onAudioInputFormatChanged(eventTime: AnalyticsListener.EventTime, format: androidx.media3.common.Format,
                                           decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?) {
        soundIn = (format.sampleMimeType ?: "?").removePrefix("audio/") +
            (if (format.channelCount > 0) ", ${format.channelCount} channels" else "") +
            (if (format.bitrate > 0) ", ${format.bitrate / 1000} kbps" else "")
    }
    override fun onAudioDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
        decoder = decoderName
    }
    override fun onAudioSinkError(eventTime: AnalyticsListener.EventTime, audioSinkError: Exception) {
        if (Engine.isTv) tvLog("sound error (the soundbar / sound output): ${audioSinkError.message ?: audioSinkError.javaClass.simpleName} - with $soundIn")
    }
    override fun onAudioCodecError(eventTime: AnalyticsListener.EventTime, audioCodecError: Exception) {
        if (Engine.isTv) tvLog("sound error (decoding): ${audioCodecError.message ?: audioCodecError.javaClass.simpleName} - with $soundIn")
    }
    private var lastTv = ""; private var lastTvAt = 0L
    private fun tvLog(msg: String) {
        val now = System.currentTimeMillis()
        val same = if ("error" in msg) msg.filterNot { it.isDigit() } else msg   // (the same error with other times in it is the same)
        if (same == lastTv && now - lastTvAt < 60_000) return      // (once, not again for every seek)
        lastTv = same; lastTvAt = now
        Engine.carLog("TV $msg", force = true)
    }
    private fun encName(e: Int): String = when (e) {
        androidx.media3.common.C.ENCODING_AC3 -> "Dolby Digital"
        androidx.media3.common.C.ENCODING_E_AC3 -> "Dolby Digital Plus"
        androidx.media3.common.C.ENCODING_E_AC3_JOC -> "Dolby Digital Plus with Atmos"
        androidx.media3.common.C.ENCODING_AC4 -> "Dolby AC-4"
        androidx.media3.common.C.ENCODING_DOLBY_TRUEHD -> "Dolby TrueHD"
        androidx.media3.common.C.ENCODING_DTS -> "DTS"
        androidx.media3.common.C.ENCODING_DTS_HD -> "DTS-HD"
        else -> "encoding $e"
    }
    fun bytesPerSec(windowMs: Long = 5000): Long {
        val now = System.currentTimeMillis()
        val sum = synchronized(loads) { loads.filter { now - it.first < windowMs }.sumOf { it.second } }
        return sum * 1000 / windowMs
    }
}

private fun kb(n: Long) = if (n >= 1048576) String.format(Locale.US, "%.1f MB", n / 1048576.0) else if (n >= 1024) "${n / 1024} KB" else "$n B"

/** A panel over the video, like YouTube's "Stats for nerds": the phone's side and the PC's side. */
@OptIn(UnstableApi::class)
@Composable
fun StatsOverlay(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val v = Engine.vd ?: return
    var srv by remember { mutableStateOf<JSONObject?>(null) }
    var rtt by remember { mutableStateOf(0L) }
    @Suppress("UNUSED_VARIABLE") val t = Engine.tick
    LaunchedEffect(v.item) { NetStats.dropped = 0 }
    LaunchedEffect(v.tok) {
        while (true) {
            if (v.tok.isNotEmpty()) try {
                val t0 = System.currentTimeMillis()
                val d = Api.get("/api/play/video/stats?tok=${enc(v.tok)}")
                rtt = System.currentTimeMillis() - t0
                if (d.err().isEmpty()) srv = d
            } catch (e: Exception) { }
            delay(3000)
        }
    }
    val exo = PlayerHolder.exo
    val vf = exo.videoFormat; val af = exo.audioFormat
    val L = mutableListOf<String>()
    L += "Video          ${v.title}  [${v.item}]"
    L += "Resolution     ${exo.videoSize.width}x${exo.videoSize.height}" + (vf?.let { if (it.frameRate > 0) String.format(Locale.US, " @ %.2f fps", it.frameRate) else "" } ?: "")
    val dec = exo.videoDecoderCounters
    L += "Frames         ${NetStats.dropped} dropped" + (dec?.let { " of ${it.renderedOutputBufferCount + it.droppedBufferCount}" } ?: "")
    L += "Codecs         ${vf?.codecs ?: vf?.sampleMimeType ?: "?"} / ${af?.codecs ?: af?.sampleMimeType ?: "?"}" +
        (af?.let { if (it.channelCount > 0) ", ${it.channelCount} ch" else "" } ?: "")
    vf?.bitrate?.takeIf { it > 0 }?.let { L += String.format(Locale.US, "Stream         %.1f Mbps", it / 1e6) }
    val bw = try { DefaultBandwidthMeter.getSingletonInstance(PlayerHolder.app).bitrateEstimate } catch (e: Exception) { 0L }
    if (bw > 0) L += "Connection     ${bw / 1000} Kbps"
    L += "Network        ${kb(NetStats.bytesPerSec())}/s over the last 5 s" + (if (NetStats.lastLoadMs > 0) ", last piece in ${NetStats.lastLoadMs} ms" else "")
    L += String.format(Locale.US, "Buffer health  %.1f s", exo.totalBufferedDuration / 1000.0)
    L += "Playback       ${clock(exo.currentPosition / 1000.0)} of ${clock(maxOf(v.runtime, exo.duration / 1000.0))}   speed ${exo.playbackParameters.speed}" +
        (if (!exo.playWhenReady) "   paused" else "")
    Engine.tg?.let { L += "Together       ${it.last.s("status")}" }
    srv?.let { x ->
        x.optJSONObject("emby")?.let { e ->
            L += "Emby           video ${e.s("video")}, audio ${e.s("audio")}" + listOf(e.s("size"), if (e.d("mbps") > 0) "${e.d("mbps")} Mbps" else "",
                if (e.d("fps") > 0) "${e.d("fps")} fps" else "", e.s("hw"), if (e.d("done_pct") > 0) "${e.d("done_pct")}% made" else "")
                .filter { it.isNotEmpty() }.joinToString(", ", prefix = ", ").let { if (it == ", ") "" else it }
            if (e.s("reasons").isNotEmpty()) L += "  why remade   ${e.s("reasons")}"
        }
        x.optJSONObject("source")?.let { so ->
            L += "Source         ${so.s("container")}, ${so.d("mbps")} Mbps, ${so.i("size_mb")} MB"
            if (so.s("video").isNotEmpty()) L += "  video        ${so.s("video")}"
            if (so.s("audio").isNotEmpty()) L += "  sound        ${so.s("audio")}"
            if (so.s("audio_name").isNotEmpty()) L += "  track        ${so.s("audio_name")}"
        }
        L += "From the PC    ${if (x.has("out_kbps")) "${x.i("out_kbps")} Kbps" else "-"}" +
            (if (x.i("seg_kb") > 0) ", pieces ${x.i("seg_kb")} KB in ${x.i("seg_ms")} ms" else "") +
            ", ${kb(x.optLong("bytes", 0))} sent, limit ${x.d("max_mbps")} Mbps" + (if (x.b("sub_burned")) ", subtitles drawn in" else "")
        L += "PC answers in  $rtt ms"
    } ?: run { if (v.tok.isNotEmpty()) L += "Asking the PC…" else L += "(a downloaded video: nothing from the PC)" }
    Box(modifier.widthIn(max = 560.dp).clip(RoundedCornerShape(8.dp)).background(if (Look.low) Color.Black else Color(0xCC000000))
        .then(if (Look.low) Modifier.border(3.dp, Color.White, RoundedCornerShape(8.dp)) else Modifier)
        .semantics(mergeDescendants = true) { }) {
        Text(L.joinToString("\n"), color = Color.White, fontFamily = FontFamily.Monospace, fontSize = if (Look.low) 15.sp else 11.sp, lineHeight = if (Look.low) 20.sp else 15.sp,
            modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 48.dp))
        Box(Modifier.align(Alignment.TopEnd).size(48.dp).clickable(onClick = onClose)
            .clearAndSetSemantics { role = Role.Button; contentDescription = "Close stats" }, contentAlignment = Alignment.Center) {
            Text("×", color = Color.White, fontSize = 24.sp)
        }
    }
}

// ------------------------------------------------------------------------------- play together partners
// Two people paired on a show, a film or a book: whenever either plays it, the other is told (a Join card, and a
// notification) and can join in step. Each can choose "Keep me updated" - their place follows the other's, whoever is
// further on, playing together or not. One asks; it starts when the other says yes.

/** On a title's page: "Play together partner" (or "Partner: Jen"), opening what can be done about it. */
@Composable
fun PartnerButton(kind: String, key: String, title: String, modifier: Modifier = Modifier) {
    if (key.isEmpty() || Engine.offline) return
    var n by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf(false) }
    var ps by remember(key) { mutableStateOf(listOf<JSONObject>()) }
    LaunchedEffect(key, n) {
        ps = try { Api.get("/api/play/partners?kind=$kind&key=${java.net.URLEncoder.encode(key, "UTF-8")}").optJSONArray("partners").objs() } catch (e: Exception) { ps }
    }
    val on = ps.filter { it.b("on") }
    val asks = ps.filter { it.b("asked_me") }
    val label = when {
        asks.isNotEmpty() -> "${asks[0].s("partner")} asks to be partners"
        on.isNotEmpty() -> "Partner: " + on.joinToString(", ") { it.s("partner") }
        else -> "Play together partner"
    }
    ActBtn(Ic.Group, "Partners", "$label - play together partners for $title", modifier, on = on.isNotEmpty(), mark = asks.isNotEmpty(), long = label) { open = true }
    if (open) PartnerDialog(kind, key, title, ps, { open = false }) { n++ }
}

@Composable
private fun PartnerDialog(kind: String, key: String, title: String, ps: List<JSONObject>, onClose: () -> Unit, changed: () -> Unit) {
    val sc = rememberCoroutineScope()
    var people by remember { mutableStateOf<List<String>?>(null) }
    var asking by remember { mutableStateOf(false) }
    fun send(path: String, form: Map<String, String>) {
        sc.launch {
            try { val d = Api.post(path, form); Engine.say(d.err().ifEmpty { d.s("message") }) } catch (e: Exception) { Engine.say("Couldn't reach the PC.") }
            changed()
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Play together partners") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Whenever you or your partner plays $title, the other is told and can join, in step.", color = ESub, fontSize = 15.sp)
                ps.forEach { p ->
                    val who = p.s("partner")
                    Text(when {
                        p.b("on") -> "$who is your partner." + if (p.b("partner_keeps_updated")) " $who's place follows yours." else ""
                        p.b("asked_me") -> "$who asks you to be partners."
                        else -> "Asked $who - waiting for them to say yes."
                    }, color = EFg, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
                    if (p.b("asked_me")) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WhitePill("Say yes", null, Modifier.weight(1f).heightIn(min = 44.dp)) { send("/api/play/partners/answer", mapOf("id" to p.s("id"), "yes" to "1")) }
                        WhitePill("No", null, Modifier.weight(1f).heightIn(min = 44.dp), dark = true) { send("/api/play/partners/answer", mapOf("id" to p.s("id"), "yes" to "0")) }
                    }
                    if (p.b("on")) Row(Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp)
                        .toggleable(p.b("keep_updated"), role = Role.Switch) { v -> send("/api/play/partners/follow", mapOf("id" to p.s("id"), "on" to if (v) "1" else "0")) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Keep me updated", color = EFg, fontSize = 16.sp)
                            Text("Your place follows $who's, whoever is further on.", color = ESub, fontSize = 13.sp)
                        }
                        Switch(p.b("keep_updated"), null)
                    }
                    // (books: a film has no bookmarks. Off unless turned on; a PC before 2.94 doesn't know it)
                    if (p.b("on") && kind == "book" && p.b("keep_updated") && p.has("save_place")) Row(Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp)
                        .toggleable(p.b("save_place"), role = Role.Switch) { v -> send("/api/play/partners/save_place", mapOf("id" to p.s("id"), "on" to if (v) "1" else "0")) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Save my place first", color = EFg, fontSize = 16.sp)
                            Text("Before your place is moved up, where you were is kept as a bookmark.", color = ESub, fontSize = 13.sp)
                        }
                        Switch(p.b("save_place"), null)
                    }
                    if (!p.b("asked_me")) TextButton(onClick = { send("/api/play/partners/end", mapOf("id" to p.s("id"))) }, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text(if (p.b("on")) "Stop being partners" else "Cancel asking", color = ESub)
                    }
                }
                if (asking) {
                    LaunchedEffect(Unit) { people = try { Engine.peopleNames() } catch (e: Exception) { emptyList() } }
                    val have = ps.map { it.s("partner").lowercase() }
                    val list = people?.filter { it.lowercase() !in have }
                    Text("Ask who?", color = EFg, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
                    when {
                        list == null -> Text("Loading…", color = ESub)
                        list.isEmpty() -> Text("There's nobody else to ask.", color = ESub)
                        else -> list.forEach { nm ->
                            TextButton(onClick = { asking = false; send("/api/play/partners/ask", mapOf("kind" to kind, "key" to key, "title" to title, "who" to nm)) },
                                modifier = Modifier.heightIn(min = 44.dp)) { Text("Ask $nm", color = EFg, fontSize = 17.sp) }
                        }
                    }
                } else TextButton(onClick = { asking = true }, modifier = Modifier.padding(top = 10.dp).heightIn(min = 44.dp)) {
                    Text(if (ps.isEmpty()) "Ask someone to be your partner" else "Ask someone else", color = EGreen, fontSize = 17.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } }
    )
}

/** Partnership asks to this person: a card each (on Home), with Say yes / No. */
@Composable
fun PartnerAskCards() {
    val asks = Engine.partnerAsks
    if (asks.isEmpty()) return
    val sc = rememberCoroutineScope()
    asks.forEach { p ->
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp)).background(if (Look.low) EBtn2 else Color(0xFF1E3A1D))
                .then(if (Look.low) Modifier.border(Look.line, ELine, RoundedCornerShape(12.dp)) else Modifier).padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.Group, null, tint = EGreen)
                Text("${p.s("partner")} asks you to be play together partners for ${p.s("title")}: whenever either of you plays it, the other can join.",
                    color = EFg, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fun answer(yes: Boolean) = sc.launch {
                    try { val d = Api.post("/api/play/partners/answer", mapOf("id" to p.s("id"), "yes" to if (yes) "1" else "0")); Engine.say(d.err().ifEmpty { d.s("message") }) }
                    catch (e: Exception) { Engine.say("Couldn't reach the PC.") }
                    Engine.pollPartnerAsks()
                }
                WhitePill("Say yes", null, Modifier.weight(1f).heightIn(min = 44.dp)) { answer(true) }
                WhitePill("No", null, Modifier.weight(1f).heightIn(min = 44.dp), dark = true) { answer(false) }
            }
        }
    }
}
