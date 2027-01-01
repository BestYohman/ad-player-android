package com.bestyohman.adplayer

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import kotlinx.coroutines.delay
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import coil.request.ImageRequest
import org.json.JSONObject
import java.io.File
import kotlin.math.max

/** A dark shade of the cover's own colour, for the player's background (like Emby's). */
fun shadeOf(d: Drawable): Color {
    return try {
        val bm = d.toBitmap(12, 12, Bitmap.Config.ARGB_8888)
        var r = 0L; var g = 0L; var b = 0L
        for (x in 0 until 12) for (y in 0 until 12) { val c = bm.getPixel(x, y); r += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255 }
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV((r / 144).toInt(), (g / 144).toInt(), (b / 144).toInt(), hsv)
        hsv[1] = (hsv[1] * 0.55f).coerceAtMost(0.45f); hsv[2] = 0.36f
        Color(android.graphics.Color.HSVToColor(hsv))
    } catch (e: Exception) { Color(0xFF3B3B33) }
}

/** The audio player (audiobooks, and the audio description on its own): laid out like Emby's music player. */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioScreen(act: MainActivity) {
    val b = Engine.bk
    val l = Engine.loc
    // (control only: what plays on another device, shown and used the same way)
    val rc = if (Engine.rcOn) Engine.rc else null
    @Suppress("UNUSED_VARIABLE") val t = Engine.tick
    val exo = PlayerHolder.exo
    val ctx = LocalContext.current
    val off = b?.let { Offline.done(it.id, "book") }
    val coverFile = off?.let { File(it.file, "cover.jpg") }?.takeIf { it.exists() }
    val coverUrl = when {
        rc != null -> picUrl(if (Engine.rcBook) "/api/play/books/cover/${rc.s("item")}" else "/api/play/img/${rc.s("item")}/Primary", 480)
        b != null -> picUrl("/api/play/books/cover/${b.id}", 480)
        l != null -> picUrl("/api/play/img/${l.item}/Primary", 480)
        else -> ""
    }
    // (a movie or episode listened to, from the PC: its sound track can be changed)
    val trk = b == null && rc == null && l != null && l.ready && !l.tg && !l.local
    var tint by remember(coverUrl) { mutableStateOf(Color(0xFF3B3B33)) }
    val req = remember(coverUrl, coverFile) { ImageRequest.Builder(ctx).data(coverFile ?: coverUrl).allowHardware(false).build() }
    var sheet by remember { mutableStateOf(false) }
    var bmSheet by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }

    // where it's at: in a book, the chapter (the bar) and the whole book (underneath the title)
    val book = b != null || rc != null && Engine.rcBook
    val bookId = b?.id ?: rc?.s("item") ?: ""
    val bookTitle = b?.title ?: rc?.s("title") ?: ""
    val hasNext = book || l?.hasNext == true || rc?.b("has_next") == true
    val pos = if (rc != null) Engine.rcPos() else if (book) Engine.bookPos() else exo.currentPosition / 1000.0
    val total = if (rc != null) max(1.0, rc.d("runtime")) else if (book) b!!.duration else (l?.runtime?.takeIf { it > 0 } ?: max(1.0, exo.duration / 1000.0))
    val ci = if (book) Engine.chapterAt(pos) else -1
    val chs = b?.chapters ?: if (rc != null) Engine.rcChapters else emptyList()
    val segStart = if (ci >= 0) chs[ci].start else 0.0
    val segEnd = if (ci >= 0) (chs[ci].end.takeIf { it > chs[ci].start } ?: chs.getOrNull(ci + 1)?.start ?: total) else total
    val segLen = max(1.0, segEnd - segStart)
    var dragging by remember { mutableStateOf(false) }
    var dragTo by remember { mutableFloatStateOf(0f) }
    val inSeg = if (dragging) dragTo.toDouble() else (pos - segStart).coerceIn(0.0, segLen)
    val title = when {
        book && ci >= 0 -> chs[ci].title
        book -> bookTitle
        rc != null -> rc.s("title")
        else -> l?.title ?: ""
    }
    val sub = when {
        book -> listOf(bookTitle.takeIf { ci >= 0 } ?: "", b?.author ?: Engine.rcAuthor).filter { it.isNotEmpty() }.joinToString(" · ")
        rc != null -> ""
        else -> "Audio description"
    }
    val paused = if (rc != null) !rc.b("playing") else !exo.playWhenReady

    Box(Modifier.fillMaxSize().background(if (Look.low) Brush.verticalGradient(listOf(EBg, EBg)) else Brush.verticalGradient(listOf(tint, Color(0xFF151515))))) {
        if (Engine.isTv) {
            // a TV: everything on one screen, reached with the remote's arrows (it starts on Play / Pause). No volume
            // (the TV's own remote does that) and no Play on; Back closes the player and it keeps playing.
            val ppFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) { delay(150); runCatching { ppFocus.requestFocus() } }
            Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp)) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.fillMaxHeight().aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(if (Look.low) EBtn2 else Color(0x22FFFFFF))) {
                        if (Look.posters) AsyncImage(req, null, Img.loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                            onSuccess = { s -> tint = shadeOf(s.result.drawable) })
                    }
                    Spacer(Modifier.width(36.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = EFg, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (sub.isNotEmpty()) Text(sub, color = ESub, fontSize = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp))
                        Spacer(Modifier.height(20.dp))
                        val frac = (inSeg / segLen).toFloat().coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(ESub.copy(alpha = 0.35f))
                            .semantics { contentDescription = "Position ${clock(inSeg)} of ${clock(segLen)}" }) {
                            Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(EFg))
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                            Text(clock(inSeg), color = ESub, fontSize = 17.sp)
                            Text(when { ci >= 0 -> Engine.chShort(chs, ci); book -> "${clock(total - pos)} left"; else -> "" },
                                color = ESub, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                            Text("-" + clock(segLen - inSeg), color = ESub, fontSize = 17.sp)
                        }
                        if (book && ci >= 0) Text("${clock(total - pos)} left in the book" + (if (b != null && b.sleep != "off") " · sleep timer on" else ""),
                            color = ESub, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                        PlayStateLine(paused, Modifier.padding(top = 4.dp), color = ESub, size = 15.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (Intro.on) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.Center) { WebBtn("Skip intro", main = true) { Intro.skip(); runCatching { ppFocus.requestFocus() } } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    TvBtn(Ic.Prev, if (book) "Previous chapter" else "Previous", enabled = book) { Engine.cmd("prev") }
                    TvBtn(Ic.Replay, "Back 30 seconds") { Engine.cmd("back30") }
                    TvBtn(if (paused) Ic.Play else Ic.Pause, if (paused) "Play" else "Pause", Modifier.focusRequester(ppFocus), big = true) { Engine.cmd("playpause") }
                    TvBtn(Ic.Forward, "Forward 30 seconds") { Engine.cmd("fwd30") }
                    TvBtn(Ic.Next, if (book) "Next chapter" else "Next episode", enabled = hasNext) { Engine.cmd("next") }
                    TvBtn(Ic.Stop, Engine.stopLabel) { Engine.stopPressed { W.player = false } }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    if (chs.isNotEmpty()) TvBtn(Ic.ListIc, "Chapters") { sheet = true }
                    if (trk) TvBtn(Ic.Subtitles, "Audio track") { W.trk = l!!.item }
                    if (book) TvBtn(Ic.Bookmark, "Bookmarks") { bmSheet = true }
                    if (rc == null || book) TvBtn(Ic.Speed, "Speed") { dialog = "speed" }
                    if (rc != null) TvBtn(Ic.Group, if (book) "Join to listen" else "Join") { Engine.rcJoin() }
                    if (rc != null) TvBtn(Ic.Check, "Done controlling") { Engine.rcClose() }
                    if (book && rc == null) TvBtn(Ic.Bedtime, "Sleep timer", tint = if (b?.sleep != null && b.sleep != "off") EGreen else EFg) { dialog = "sleep" }
                    if (book) TvBtn(Ic.Restart, "From the beginning") { Engine.seekTo(0.0) }
                    if (book && rc == null) TvBtn(Ic.Group, if (Engine.tg != null) "Invite people" else "Play together") { Engine.tgTakeAlong() }
                    if (Engine.tg != null) TvBtn(Ic.Logout, "Leave") { Engine.tgLeave(false); W.player = false }
                    TvBtn(Ic.ChevronDown, "Close the player") { W.player = false }
                }
            }
        } else Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { W.player = false }) { Icon(Ic.ChevronDown, "Close the player - it keeps playing", tint = EFg, modifier = Modifier.size(34.dp)) }
                Spacer(Modifier.weight(1f))
                if (rc == null) IconButton(onClick = { dialog = "cast" }) { Icon(Ic.Cast, "Play on", tint = EFg) }
            }
            // the rest scrolls when it's taller than the screen (playing together adds to it); centred when it isn't
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(if (Look.low) EBtn2 else Color(0x22FFFFFF))) {
                if (Look.posters) AsyncImage(req, null, Img.loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                    onSuccess = { s -> tint = shadeOf(s.result.drawable) })
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.size(40.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, color = EFg, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (sub.isNotEmpty()) Text(sub, color = ESub, fontSize = 18.sp, textAlign = TextAlign.Center, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) { Icon(Ic.More, "More", tint = EFg) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (book) {
                            DropdownMenuItem(text = { Text("Start from the beginning") }, leadingIcon = { Icon(Ic.Restart, null) },
                                onClick = { menu = false; Engine.seekTo(0.0) })
                            if (b != null && Offline.find(b.id, "book") == null) DropdownMenuItem(text = { Text("Download") }, leadingIcon = { Icon(Ic.Download, null) }, onClick = {
                                menu = false
                                Offline.downloadBook(Item(JSONObject().put("id", b.id).put("type", "Book").put("label", b.title).put("author", b.author)))
                            })
                        }
                        DropdownMenuItem(text = { Text(if (Engine.tg == null) "Stop playing" else Engine.stopLabel) }, leadingIcon = { Icon(Ic.Stop, null) },
                            onClick = { menu = false; Engine.stopPressed { W.player = false } })
                        if (rc != null) DropdownMenuItem(text = { Text("Done controlling") }, leadingIcon = { Icon(Ic.Check, null) },
                            onClick = { menu = false; Engine.rcClose() })
                        if (Engine.tg != null) DropdownMenuItem(text = { Text("Leave - the others carry on") }, leadingIcon = { Icon(Ic.Logout, null) },
                            onClick = { menu = false; Engine.tgLeave(false); W.player = false })
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Slider(
                value = inSeg.toFloat(), valueRange = 0f..segLen.toFloat(),
                onValueChange = { dragging = true; dragTo = it },
                onValueChangeFinished = { Engine.seekTo(segStart + dragTo); dragging = false },
                colors = SliderDefaults.colors(thumbColor = EFg, activeTrackColor = EFg, inactiveTrackColor = ESub.copy(alpha = 0.35f)),
                thumb = { Box(Modifier.size(14.dp).background(EFg, CircleShape)) },
                track = { s ->
                    val f = ((s.value - s.valueRange.start) / (s.valueRange.endInclusive - s.valueRange.start).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(ESub.copy(alpha = 0.35f))) {
                        Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(EFg))
                    }
                },
                modifier = Modifier.fillMaxWidth().height(30.dp).semantics { contentDescription = "Position ${clock(inSeg)} of ${clock(segLen)}" }
            )
            Row(Modifier.fillMaxWidth()) {
                Text(clock(inSeg), color = ESub, fontSize = 16.sp)
                Text(
                    when {
                        ci >= 0 -> Engine.chShort(chs, ci)
                        book -> "${clock(total - pos)} left"
                        else -> ""
                    }, color = ESub, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
                Text("-" + clock(segLen - inSeg), color = ESub, fontSize = 16.sp)
            }
            if (book && ci >= 0) Text("${clock(total - pos)} left in the book" + (if (b != null && b.sleep != "off") " · sleep timer on" else ""),
                color = ESub, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            PlayStateLine(paused, Modifier.padding(top = 2.dp), color = ESub, size = 13.sp)
            if (Intro.on) WebBtn("Skip intro", main = true, modifier = Modifier.padding(top = 10.dp)) { Intro.skip() }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Small(Ic.Prev, if (book) "Previous chapter" else "Previous", enabled = book) { Engine.cmd("prev") }
                Small(Ic.Replay, "Back 30 seconds") { Engine.cmd("back30") }
                IconButton(onClick = { Engine.cmd("playpause") }, modifier = Modifier.size(64.dp)) {
                    Icon(if (paused) Ic.Play else Ic.Pause, if (paused) "Play" else "Pause", tint = EFg, modifier = Modifier.size(52.dp))
                }
                Small(Ic.Stop, Engine.stopLabel) { Engine.stopPressed { W.player = false } }
                Small(Ic.Forward, "Forward 30 seconds") { Engine.cmd("fwd30") }
                Small(Ic.Next, if (book) "Next chapter" else "Next episode", enabled = hasNext) { Engine.cmd("next") }
            }
            // (no volume on the screen - the phone's own volume buttons; one turned down here before is back up)
            LaunchedEffect(Unit) { if (exo.volume < 1f) exo.volume = 1f }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (trk) Small(Ic.Subtitles, "Audio track") { W.trk = l!!.item }
                else Small(Ic.ListIc, "Chapters", enabled = chs.isNotEmpty()) { sheet = true }
                if (book) Small(Ic.Bookmark, "Bookmarks") { bmSheet = true }
                if (rc == null || book) Small(Ic.Speed, "Speed") { dialog = "speed" }
                if (rc == null) Small(Ic.Bedtime, "Sleep timer", tint = if (b?.sleep != null && b.sleep != "off") EGreen else EFg, enabled = book) { dialog = "sleep" }
                if (book && Engine.isPhone && rc == null) Small(Ic.Group, if (Engine.tg != null) "Invite people" else "Play together") { Engine.tgTakeAlong() }
                if (rc == null) Small(Ic.Settings, "Settings") { dialog = "settings" }
            }
            // control only: listening as well, or done with it
            if (rc != null) Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WhitePill(if (book) "Join to listen" else "Join", Ic.Group, Modifier.weight(1f).heightIn(min = 48.dp), size = 16) { Engine.rcJoin() }
                WhitePill("Done controlling", null, Modifier.weight(1f).heightIn(min = 48.dp), dark = true, size = 16) { Engine.rcClose() }
            }
            // playing together: under the buttons (they stay where they are)
            // (how it's going is said under the time left - not again here)
            if (Engine.tg != null) TogetherBox(EFg, ESub, ELine, Modifier.fillMaxWidth().padding(bottom = 14.dp), status = false)
            }
            }
        }
    }
    if (trk && W.trk.isNotEmpty()) TrackSheet(W.trk) { W.trk = "" }
    if (bmSheet && book) BookmarkSheet(bookId, bookTitle) { bmSheet = false }
    if (sheet && book) {
        val st = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(onDismissRequest = { sheet = false }, sheetState = st, containerColor = ECard) {
            LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
                itemsIndexed(chs) { i, c ->
                    Row(
                        Modifier.fillMaxWidth().clickable { Engine.seekTo(c.start); sheet = false }
                            .background(if (i == ci) Color(0x2252B54B) else Color.Transparent).padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // (the chapter's own number - none for the opening / end credits)
                        Text(if (c.known) (c.num?.toString() ?: "") else "${i + 1}", color = if (i == ci) EGreen else ESub, fontSize = 15.sp, modifier = Modifier.widthIn(min = 34.dp))
                        Text(c.title, color = if (i == ci) EGreen else EFg, fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(clock(c.start), color = ESub, fontSize = 14.sp)
                    }
                }
            }
        }
    }
    when (dialog) {
        "cast" -> PlayOnDialog { dialog = "" }
        "speed" -> {
            val cur = (if (rc != null) rc.d("rate").takeIf { it > 0 }?.toFloat() else if (Engine.tg != null) Engine.tg!!.last.d("rate").takeIf { it > 0 }?.toFloat() else null) ?: exo.playbackParameters.speed
            ChoiceDialog("Speed", listOf("0.75" to "0.75 times", "1.0" to "Normal", "1.1" to "1.1 times", "1.25" to "1.25 times",
                "1.5" to "1.5 times", "1.75" to "1.75 times", "2.0" to "2 times"), cur.toString(),
                { if (book) Engine.setSpeed(it.toFloat()) else exo.setPlaybackSpeed(it.toFloat()) }, { dialog = "" })
        }
        "sleep" -> ChoiceDialog("Sleep timer", listOf("off" to "Off", "15" to "15 minutes", "30" to "30 minutes", "45" to "45 minutes",
            "60" to "1 hour", "chapter" to "End of this chapter"), b?.sleep ?: "off", { Engine.setSleep(it) }, { dialog = "" })
        "settings" -> ChoiceDialog("Settings", buildList {
            add("cast" to "Play on: " + (Engine.devices.firstOrNull { it.id == Engine.dev }?.name ?: "choose"))
            add("delay" to "Headphone delay (playing together): " +
                (Engine.delays.firstOrNull { it.first == Engine.headphoneDelay }?.second ?: Engine.headphoneDelay))
            // the book that's open here: Delete (this book, its series or everything by its author)
            delBook()?.let { add("delete" to "Delete…") }
        }, "", {
            when (it) {
                "cast" -> dialog = "cast"
                "delay" -> dialog = "delay"
                "delete" -> delBook()?.let { b -> Engine.deleteStart(b) }
            }
        }, { if (dialog == "settings") dialog = "" })
        "delay" -> ChoiceDialog("Headphone delay (playing together)", Engine.delays, Engine.headphoneDelay, { Engine.chooseDelay(it) }, { dialog = "" })
    }
}

/** The book playing here, when this person may delete books. */
private fun delBook(): Item? {
    val b = Engine.bk ?: return null
    if (Engine.mode != Engine.Mode.BOOK || b.id.isEmpty()) return null
    val it = Item(org.json.JSONObject().put("type", "Book").put("id", b.id).put("name", b.title))
    return it.takeIf { Engine.canDelete(it) }
}

/** A TV button: its name under it, and a clear outline where the remote is. */
@Composable
private fun TvBtn(icon: ImageVector, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, tint: Color = EFg,
                  big: Boolean = false, onTap: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.width(if (big) 116.dp else 104.dp).clip(shape)
            .background(if (f) EFg.copy(alpha = 0.22f) else Color.Transparent)
            .border(3.dp, if (f) EFg else Color.Transparent, shape)
            .onFocusChanged { f = it.isFocused }
            .clickable(enabled = enabled, onClick = onTap)
            .semantics(mergeDescendants = true) { role = Role.Button }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = if (enabled) tint else ESub.copy(alpha = 0.35f), modifier = Modifier.size(if (big) 44.dp else 30.dp))
        Text(label, color = if (enabled) EFg else ESub.copy(alpha = 0.5f), fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 2,
            modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Small(icon: ImageVector, label: String, enabled: Boolean = true, tint: Color = EFg, onTap: () -> Unit) {
    IconButton(onClick = onTap, enabled = enabled, modifier = Modifier.size(52.dp)) {
        Icon(icon, label, tint = if (enabled) tint else ESub.copy(alpha = 0.35f), modifier = Modifier.size(32.dp))
    }
}

/** A book's bookmarks: add one where it is, jump to one, rename or remove it. */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarkSheet(bookId: String, title: String, close: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(bookId) { Engine.loadBookmarks(bookId) }
    val st = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var renaming by remember { mutableStateOf<JSONObject?>(null) }
    val here = Engine.bookHere()?.takeIf { it.first == bookId }
    ModalBottomSheet(onDismissRequest = close, sheetState = st, containerColor = ECard) {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Bookmarks", color = EFg, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (here != null) WhitePill("Add here", Ic.Bookmark, Modifier.heightIn(min = 44.dp)) { Engine.addBookmark() }
                }
            }
            val list = if (Engine.bookmarksFor == bookId) Engine.bookmarks else emptyList()
            if (list.isEmpty()) item {
                Text(if (here != null) "None yet - Add here keeps the place it's at now." else "No bookmarks in this book yet.",
                    color = ESub, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            }
            itemsIndexed(list) { _, m ->
                var menu by remember { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth().clickable { Engine.playBookmark(bookId, title, m.d("time")); close() }
                        .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Ic.Bookmark, null, tint = EGreen, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(m.s("title"), color = EFg, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOf(m.s("at"), m.s("chapter").takeIf { !m.s("title").contains(it) } ?: "").filter { it.isNotEmpty() }.joinToString(" · "),
                            color = ESub, fontSize = 14.sp)
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Ic.More, "More for the bookmark ${m.s("title")}", tint = EFg) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renaming = m })
                            DropdownMenuItem(text = { Text("Remove") }, onClick = { menu = false; Engine.removeBookmark(bookId, m.d("time")) })
                        }
                    }
                }
            }
        }
    }
    renaming?.let { m ->
        var t by remember(m) { mutableStateOf(m.s("title")) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename the bookmark") },
            text = { androidx.compose.material3.OutlinedTextField(t, { t = it }, singleLine = true, label = { Text("Name") }) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { Engine.renameBookmark(bookId, m.d("time"), t); renaming = null }) { Text("Save") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { renaming = null }) { Text("Cancel") } }
        )
    }
}
