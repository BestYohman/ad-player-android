package com.bestyohman.adplayer

import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import kotlin.math.roundToInt
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// ======================================================================================================
// The app for people who watch the video: looks and works like the AD Player web page (full vision) - the
// glass bar at the top, the five tabs at the bottom, a home page of rows, a page for each show and movie, and
// the mini player. Changes are made on the web page first, then here. People who only listen keep the plain
// list in Ui.kt, made for TalkBack.
// ======================================================================================================

// The web page's colours: full vision (body.sight-full), or low vision's three screens - dark, light, yellow on black
// (body.sight-low.ls-dark / ls-light / ls-yellow). They follow how she sees the screen, so everything changes at once.
object Look {
    val low: Boolean get() = Engine.sight == "low"
    /** The video's full-screen player is always dark (the picture), so the light screen uses the dark colours there. */
    private val onVideo: Boolean get() = W.player && Engine.mode == Engine.Mode.VIDEO && Engine.vd != null
    private val scr: String get() = Engine.sOpt("screen").let { if (it == "light" && onVideo) "dark" else it }
    val light: Boolean get() = low && scr == "light"
    fun pick(full: Long, dark: Long, light: Long, yellow: Long): Color =
        Color(if (!low) full else when (scr) { "light" -> light; "yellow" -> yellow; else -> dark })
    /** Lines round buttons and cards: thin, or 3 wide for low vision. */
    val line: Dp get() = if (low) 3.dp else 1.dp
    /** Text size for low vision (as on the web page: normal 22, large 26, larger 30, largest 36 against 17). */
    val textScale: Float get() = if (!low) 1f else when (Engine.sOpt("size")) { "normal" -> 1.3f; "larger" -> 1.75f; "largest" -> 2.1f; else -> 1.5f }
    /** Everything else a little bigger too (buttons, posters), so fewer things fit on a line. */
    val zoom: Float get() = if (!low) 1f else when (Engine.sOpt("size")) { "normal" -> 1.0f; "larger" -> 1.16f; "largest" -> 1.24f; else -> 1.08f }
    val posters: Boolean get() = !low || Engine.sOn("posters")
    val focusRing: Boolean get() = low && Engine.sOn("focus")
    /** A TV: everything smaller, by this TV's own size choice (Settings, How you see the screen). */
    val tv: Float get() = if (Engine.isTv) TvSize.scale else 1f
}
val EBg: Color get() = Look.pick(0xFF0B0D11, 0xFF000000, 0xFFFFFFFF, 0xFF000000)
val EFg: Color get() = Look.pick(0xFFFFFFFF, 0xFFFFFFFF, 0xFF000000, 0xFFFFD60A)
val ECard: Color get() = Look.pick(0xFF14171D, 0xFF0A0A0A, 0xFFFFFFFF, 0xFF000000)
val EGreen: Color get() = Look.pick(0xFF2DD4BF, 0xFFFFD60A, 0xFF0033A0, 0xFFFFFFFF)     // the accent (teal; low vision: its button colour)
val ESub: Color get() = Look.pick(0xFFA3ABB8, 0xFFFFFFFF, 0xFF000000, 0xFFFFD60A)
val ELine: Color get() = Look.pick(0xFF2B313C, 0xFFFFFFFF, 0xFF000000, 0xFFFFD60A)
val EBtn2: Color get() = Look.pick(0xFF1D212A, 0xFF141414, 0xFFF2F2F2, 0xFF1A1A00)
val EMain: Color get() = Look.pick(0xFFFFFFFF, 0xFFFFD60A, 0xFF0033A0, 0xFFFFFFFF)      // the main button (white; low vision: its button colour)
val EInk: Color get() = Look.pick(0xFF0B0D11, 0xFF000000, 0xFFFFFFFF, 0xFF000000)       // words on the main button or the accent
val ERed = Color(0xFFE53935)
val EWarn: Color get() = Look.pick(0xFFFFB74D, 0xFFFFB74D, 0xFF8A3B00, 0xFFFFB74D)    // "No audio description"

/** A page in the watch app. */
data class Page(val kind: String, val id: String = "", val title: String = "", val extra: String = "")

object W {
    val stack = mutableStateListOf(Page("home"))
    var tab by mutableStateOf("home")
    var player by mutableStateOf(false)               // the full-screen player is showing
    /** What the full-screen player was last opened for (until it's opened for what just started, the small player
     *  isn't shown - it flashed up for a moment when Play was pressed). */
    var openedFor by mutableStateOf<Any?>(null)
    var refresh by mutableIntStateOf(0)                // bumped when something changed (watched, finished...)
    val cache = mutableStateMapOf<String, JSONObject>()
    val played = mutableStateMapOf<String, Boolean>()  // marked played / not played here (before the lists catch up)
    val lists = HashMap<Page, LazyListState>()
    val grids = HashMap<Page, LazyGridState>()
    var toast by mutableStateOf("")
    var trk by mutableStateOf("")                      // the Audio and subtitles box is open for this video
    var toastSeq by mutableIntStateOf(0)
    var barH by mutableIntStateOf(0)                   // how high the small player and the menu at the bottom are (px)

    fun go(p: Page) { stack.add(p) }
    fun back(): Boolean {
        if (player) {
            player = false
            // an episode: its show's page, on that episode's season (what plays carries on in the small player)
            Engine.npEp?.let { e ->
                Prefs.put("season_${e.seriesId}", e.seasonId)
                val pg = Page("item", e.seriesId, e.series, "Series")
                if (stack.lastOrNull() != pg) go(pg)
            }
            return true
        }
        if (stack.size > 1) { lists.remove(stack.last()); grids.remove(stack.last()); stack.removeAt(stack.lastIndex); return true }
        if (tab != "home") { openTab("home"); return true }
        return false
    }
    fun openTab(t: String, p: Page = Page(t)) {
        tab = t
        stack.clear(); lists.clear(); grids.clear()
        stack.add(p)
    }
    fun list(p: Page): LazyListState = lists.getOrPut(p) { LazyListState() }
    /** The open page back at its top (a TV: the remote went up to the menu). */
    /** The page back to its top (waits until it's there). */
    suspend fun toTop(p: Page) {
        runCatching { lists[p]?.let { if (it.firstVisibleItemIndex != 0 || it.firstVisibleItemScrollOffset != 0) it.animateScrollToItem(0) } }
        runCatching { grids[p]?.let { if (it.firstVisibleItemIndex != 0 || it.firstVisibleItemScrollOffset != 0) it.animateScrollToItem(0) } }
        if (p.kind == "books") grids.filterKeys { it.kind == "books" }.values.forEach { g -> runCatching { g.animateScrollToItem(0) } }
    }

    fun scrollTop(snap: Boolean = false) {
        val p = stack.lastOrNull() ?: return
        Engine.scope.launch {
            if (snap) {
                lists[p]?.let { l -> if (l.firstVisibleItemIndex != 0 || l.firstVisibleItemScrollOffset != 0) runCatching { l.scrollToItem(0) } }
                grids[p]?.let { g -> if (g.firstVisibleItemIndex != 0 || g.firstVisibleItemScrollOffset != 0) runCatching { g.scrollToItem(0) } }
                return@launch
            }
            runCatching { lists[p]?.animateScrollToItem(0) }; runCatching { grids[p]?.animateScrollToItem(0) }
            if (p.kind == "books") grids.filterKeys { it.kind == "books" }.values.forEach { g -> runCatching { g.animateScrollToItem(0) } }
        }
    }
    fun grid(p: Page): LazyGridState = grids.getOrPut(p) { LazyGridState() }
    fun isPlayed(it: Item) = played[it.id] ?: it.played

    fun open(it: Item) {
        when (it.type) {
            "Series", "Movie", "Season", "Episode" -> go(Page("item", it.id, it.name, it.type))
            "NewEpisodes" -> go(Page("list", "new_eps", "${it.name}, new with description", "&parent=${enc(it.id)}&since=${it.since}"))
            "BoxSet", "Folder", "CollectionFolder" -> go(Page("children", it.id, it.name))
            "Book" -> go(Page("book", it.id, it.label, it.j.toString()))
            else -> Engine.start(it, it.resume.isNotEmpty())
        }
    }

    fun markPlayed(it: Item, on: Boolean) {
        played[it.id] = on
        Engine.launchSafe {
            val d = Api.post("/api/play/played", mapOf("item" to it.id, "on" to if (on) "1" else "0"))
            if (d.err().isNotEmpty()) { played.remove(it.id); Engine.say(d.err()) } else { Engine.say(words(d.s("message"), it)); refresh++ }
        }
    }
}

/** Gets a page's data from the PC (shown at once from the last time, then brought up to date). */
@Composable
fun rememberData(path: String?): Pair<JSONObject?, String> {
    var d by remember(path) { mutableStateOf(path?.let { W.cache[it] }) }
    var err by remember(path) { mutableStateOf("") }
    LaunchedEffect(path, W.refresh, Engine.offline) {
        if (path == null) return@LaunchedEffect
        try {
            val j = Api.get(path)
            if (j.err().isNotEmpty()) { if (d == null) err = j.err() } else { W.cache[path] = j; d = j; err = "" }
        } catch (e: ApiError) {
            if (e.login) Engine.signedOut(e.message ?: "") else if (d == null) err = e.message ?: ""
        } catch (e: Exception) {
            if (d == null) err = "Something went wrong: ${e.message}"
        }
    }
    return d to err
}

fun JSONObject.itemList(k: String = "items"): List<Item> = optJSONArray(k).objs().map { Item(it) }

fun picUrl(src: String, w: Int): String = if (src.isEmpty()) "" else Api.url(src) + (if ("/books/" in src) "" else "?w=$w")

// ------------------------------------------------------------------------------------------- the frame
@Composable
fun WatchApp(act: MainActivity) {
    val view = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        WindowCompat.getInsetsController(act.window, view).apply {
            val light = Look.light
            isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light
        }
    }
    MaterialTheme(
        colorScheme = if (Look.light) lightColorScheme(
            primary = EGreen, onPrimary = EInk, secondary = EGreen, onSecondary = EInk, background = EBg, onBackground = EFg, surface = EBg, onSurface = EFg,
            surfaceVariant = ECard, surfaceContainer = ECard, surfaceContainerHigh = EBtn2, surfaceContainerHighest = EBtn2, surfaceContainerLow = EBtn2,
            onSurfaceVariant = ESub, outline = ELine
        ) else darkColorScheme(
            primary = EGreen, onPrimary = EInk, secondary = EGreen, onSecondary = EInk, background = EBg, onBackground = EFg, surface = EBg, onSurface = EFg,
            surfaceVariant = ECard, surfaceContainer = ECard, surfaceContainerHigh = EBtn2, surfaceContainerHighest = EBtn2, surfaceContainerLow = EBtn2,
            onSurfaceVariant = ESub, outline = ELine
        )
    ) {
        val vd = Engine.vd
        val bk = Engine.bk
        val loc = Engine.loc
        val nowId = Engine.playingItemId()
        LaunchedEffect(nowId) { Engine.npEpSync(nowId) }
        LaunchedEffect(vd) { if (vd != null) { W.player = true; W.openedFor = vd } }
        LaunchedEffect(bk) { if (bk != null) { W.player = true; W.openedFor = bk } }
        LaunchedEffect(loc) { if (loc != null) { W.player = true; W.openedFor = loc } }
        val video = Engine.mode == Engine.Mode.VIDEO && vd != null
        val audio = (Engine.mode == Engine.Mode.BOOK && bk != null) || (Engine.mode == Engine.Mode.AUDIO && loc != null) || Engine.rcOn
        val showPlayer = W.player && (video || audio)
        LaunchedEffect(showPlayer, video) { act.playerMode(showPlayer && video) }
        LaunchedEffect(Engine.message) {
            if (Engine.message.isNotEmpty()) { W.toast = Engine.message; val n = ++W.toastSeq; delay(3500); if (W.toastSeq == n) W.toast = "" }
        }
        BackHandler(enabled = W.player || W.stack.size > 1 || W.tab != "home" || (Engine.isTv && !TvNav.navIn)) {
            when {
                // a TV: Back first hides the player's buttons, then ends the video (no small player to go to)
                Engine.isTv && W.player && video -> if (TvNav.hideControls?.invoke() != true) Engine.stopPressed { W.player = false }
                // a TV, on a menu page: Back goes up to the menu first (as on other TV apps); Back again leaves
                Engine.isTv && !W.player && W.stack.size == 1 && !TvNav.navIn -> runCatching { TvNav.navFr.requestFocus() }
                else -> W.back()
            }
        }
        val dn = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(dn.density * Look.zoom * Look.tv, dn.fontScale * Look.textScale / Look.zoom)
        ) {
        if (!Pip.on) { InviteDialog(); PairDialog(); DeleteDialog() }      // (not in the small window)
        if (showPlayer && video) {
            val z = minOf(Look.zoom, 1.08f); val t = minOf(Look.textScale, 1.4f)
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(dn.density * z * Look.tv, dn.fontScale * t / z)
            ) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides
                    (if (Engine.isTv) TvFocusIndication else androidx.compose.foundation.LocalIndication.current)) {
                    PlayerScreen(act)          // (it has its own Audio and subtitles box - not a second one here)
                }
            }
            return@CompositionLocalProvider
        }
        if (showPlayer) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides
                (if (Engine.isTv) TvFocusIndication else androidx.compose.foundation.LocalIndication.current)) { AudioScreen(act) }
            return@CompositionLocalProvider
        }
        if (Engine.isTv) LaunchedEffect(W.stack.size, W.tab, W.stack.lastOrNull()) { delay(300); if (W.stack.lastOrNull()?.kind != "search") act.hideKeyboard() }
        if (Engine.isTv) Surface(Modifier.fillMaxSize(), color = EBg) {
            // a title's page: its picture fills the whole screen behind it (evenly darkened, so the words read)
            if (TvNav.backdrop.isNotEmpty() && W.stack.lastOrNull()?.kind == "item") Box(Modifier.fillMaxSize()) {
                AsyncImage(picUrl(TvNav.backdrop, 1920), null, Img.loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                Box(Modifier.fillMaxSize().background(Color(0x990B0D11)))
            }
            // a TV: the menu down the side, the page beside it (the remote's arrows move between them)
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides TvFocusIndication) {
                // the menu is the top of the page: as the page moves down, the menu goes up and off the screen with it (the
                // first part of a page moving - the menu and the page go up together, the gap between them kept), then the
                // page scrolls on. Back at the page's top, or the remote up on the menu, it comes back. No dark band
                // behind it: Home's big picture goes up behind it (as a title's picture does).
                val page = W.stack.last()
                var navH by remember { mutableIntStateOf(0) }
                var gone by remember { mutableFloatStateOf(0f) }               // how much of the menu has gone up (px)
                LaunchedEffect(page) { gone = 0f }
                // up on the menu: the page goes back to its top first, then the menu comes down with it - as if scrolled
                // up to the top, the gap between the menu and the page's buttons always kept (it never lands on them)
                LaunchedEffect(TvNav.navIn) {
                    if (!TvNav.navIn) return@LaunchedEffect
                    // (only when she went up to the menu: as a page opens, the remote can be on the menu for an instant by
                    //  itself - that sent a page Back returns to, to its top, away from what it was opened from)
                    delay(80)
                    if (!TvNav.navIn || TvNav.keyAt < TvNav.openAt) return@LaunchedEffect
                    W.toTop(page)
                    if (gone > 0f) androidx.compose.animation.core.animate(gone, 0f) { v, _ -> gone = v }
                    delay(600); if (TvNav.navIn) W.scrollTop(snap = true)     // (right to the top, in case a scroll left it short)
                }
                // a page brought back to its top some other way (it jumps there): the menu comes back too
                LaunchedEffect(page) {
                    delay(800)                                                   // (the page's list made by then)
                    androidx.compose.runtime.snapshotFlow {
                        val l = W.lists[page]; val g = W.grids[page]
                        (l == null || l.firstVisibleItemIndex == 0 && l.firstVisibleItemScrollOffset == 0) &&
                            (g == null || g.firstVisibleItemIndex == 0 && g.firstVisibleItemScrollOffset == 0) && (l != null || g != null)
                    }.collect { top -> if (top && gone > 0f && !TvNav.navIn) { delay(150); androidx.compose.animation.core.animate(gone, 0f) { v, _ -> gone = v } } }
                }
                val conn = remember {
                    object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                        override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                            if (available.y >= 0f || TvNav.navIn) return androidx.compose.ui.geometry.Offset.Zero
                            val c = minOf(-available.y, navH - gone)
                            if (c <= 0f) return androidx.compose.ui.geometry.Offset.Zero
                            gone += c; return androidx.compose.ui.geometry.Offset(0f, -c)
                        }
                        override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                            if (available.y <= 0f) return androidx.compose.ui.geometry.Offset.Zero
                            val c = minOf(available.y, gone)
                            if (c <= 0f) return androidx.compose.ui.geometry.Offset.Zero
                            gone -= c; return androidx.compose.ui.geometry.Offset(0f, c)
                        }
                    }
                }
                // Home's big picture starts at the very top, behind the menu; every other page starts below it
                val behind = page.kind == "home" && !Look.low
                Box(Modifier.fillMaxSize().nestedScroll(conn).onPreviewKeyEvent { e ->
                    if (e.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) TvNav.keyAt = System.currentTimeMillis()
                    false
                }) {
                    // a page that opens (not from the menu): the remote goes into it - to the card it was on before, or else
                    // its first button or card (tried for a moment, as the page's things arrive from the PC)
                    LaunchedEffect(page) {
                        val fromMenu = TvNav.fromMenu; TvNav.fromMenu = false
                        TvNav.openAt = System.currentTimeMillis(); TvNav.want = null
                        if (fromMenu) return@LaunchedEffect
                        TvNav.want = TvNav.last[page]
                        TvNav.restoreUntil = TvNav.openAt + 1500
                        val wait = if (TvNav.last[page] != null) 6 else 0
                        repeat(20) { i ->
                            delay(100)
                            if (TvNav.pageHas) return@LaunchedEffect
                            if (i >= wait) runCatching { TvNav.pageFr.requestFocus() }
                        }
                    }
                    Box(Modifier.fillMaxSize().layout { m, c ->
                        val y = (if (behind) 0 else navH) - gone.roundToInt()
                        val h = (c.maxHeight - y).coerceAtLeast(0)
                        val pl = m.measure(c.copy(minHeight = h, maxHeight = h))
                        layout(c.maxWidth, c.maxHeight) { pl.place(0, y) }
                    }.focusRequester(TvNav.pageFr).onFocusChanged { TvNav.pageHas = it.hasFocus }.focusGroup()) {
                        Box(Modifier.fillMaxSize()) {
                            androidx.compose.runtime.CompositionLocalProvider(LocalPage provides page) { key(page) { PageContent(page) {} } }
                        }
                        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().widthIn(max = 900.dp)) {
                            if (W.toast.isNotEmpty()) Toast(W.toast)
                            Box(Modifier.onSizeChanged { W.barH = it.height }) { MiniPlayer() }
                        }
                    }
                    // the menu, over the top of the page (drawn after it, so it's on top)
                    Box(Modifier.fillMaxWidth().onFocusChanged { TvNav.navIn = it.hasFocus }.layout { m, c ->
                        val pl = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
                        if (pl.height != navH) navH = pl.height
                        layout(pl.width, pl.height) { pl.place(0, -gone.roundToInt()) }
                    }) { TvTopNav() }
                }
            }
        } else Surface(Modifier.fillMaxSize(), color = EBg) {
            Box(Modifier.fillMaxSize()) {
                val page = W.stack.last()
                key(page) { PageContent(page) {} }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(if (Look.low) EBg else Color.Transparent).navigationBarsPadding()) {
                    if (W.toast.isNotEmpty()) Toast(W.toast)
                    Column(Modifier.onSizeChanged { W.barH = it.height }) {
                        MiniPlayer()
                        BottomNav()
                    }
                }
            }
        }
        if (W.trk.isNotEmpty()) TrackSheet(W.trk) { W.trk = "" }
        }
    }
}

@Composable
private fun Toast(t: String) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(
            t, color = if (Look.low) EBg else EInk, style = MaterialTheme.typography.bodyMedium, fontWeight = if (Look.low) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.align(Alignment.Center).background(if (Look.low) EFg else Color(0xF2F2F4F7), RoundedCornerShape(14.dp))
                .then(if (Look.low) Modifier.border(Look.line, EBg, RoundedCornerShape(14.dp)) else Modifier).padding(horizontal = 18.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun PageContent(p: Page, openDrawer: () -> Unit) {
    when (p.kind) {
        "home" -> WebHome(p)
        "favorites" -> HomePage(p, true, openDrawer)
        "library", "children", "list" -> GridPage(p, openDrawer)
        "item" -> if (p.extra == "Season") SeasonPage(p, openDrawer) else DetailPage(p, openDrawer)
        "search" -> SearchPage(p, openDrawer)
        "downloads" -> DownloadsPage(p, openDrawer)
        "movies" -> LibTab("movies", openDrawer)
        "libtab" -> LibTab(p.id, openDrawer)
        "books" -> BooksPage(p, openDrawer)
        "book" -> BookPage(p, openDrawer)
        "settings" -> SettingsPage(p, openDrawer)
        "history" -> HistoryPage(openDrawer)
        "stats" -> StatsPage(openDrawer)
        "nowplaying" -> NowPlayingPage(p, openDrawer)
        else -> HomePage(p, false, openDrawer)
    }
}

/** The bar at the top, as on the web page: a floating glass bar with the logo, "AD Player", Search and Play on (Back
 *  in front when a page was opened from another). A page's name is its big heading under the bar. */
@Composable
private fun TopBar(title: String?, openDrawer: () -> Unit, solid: Boolean = true, heading: Boolean = true, floating: Boolean = false, name: Boolean = true) {
    var castOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        // floating (Home, a show's page): the bar stays a glass bar over the page as it scrolls, as on the web page - no
        // black strip behind it; only a soft shade under the phone's status bar so its clock stays readable
        val strip = when {
            Look.low -> if (solid) Modifier.background(EBg) else Modifier
            floating -> if (solid) Modifier.background(Brush.verticalGradient(0f to Color(0xB30B0D11), 1f to Color.Transparent)) else Modifier
            solid -> Modifier.background(EBg)
            else -> Modifier
        }
        if (!Engine.isTv) Box(Modifier.fillMaxWidth().then(strip).statusBarsPadding().padding(start = 10.dp, end = 10.dp, top = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(20.dp))
                    .background(if (Look.low) EBg else if (floating && solid) Color(0xEB12151C) else if (solid) Color(0xF212151C) else Color(0x5C12151C))
                    .border(Look.line, if (Look.low) ELine else Color(0x17FFFFFF), RoundedCornerShape(20.dp)).padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (W.stack.size > 1) { GlassButton(Ic.Back, "Back") { W.back() }; Spacer(Modifier.width(8.dp)) }
                if (!name) Spacer(Modifier.weight(1f))                            // (a title's page: just its buttons)
                else LogoMark()
                if (!name) {}
                else if (Look.low && W.stack.size > 1) Spacer(Modifier.weight(1f))     // no room for the name beside Back at these sizes
                else Text("AD Player", color = EFg, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 10.dp).semantics { heading() })
                if (Look.low && !wideScreen()) {
                    val n = SCREENS[(SCREENS.indexOfFirst { it.first == Engine.sOpt("screen") }.coerceAtLeast(0) + 1) % SCREENS.size]
                    GlassButton(Ic.Contrast, "Screen: ${SCREENS.first { it.first == Engine.sOpt("screen") || it == SCREENS.last() }.second.lowercase()}. Press for ${n.second.lowercase()}.") {
                        Engine.sightSave(mapOf("screen" to n.first), "Screen: ${n.second.lowercase()}.")
                    }
                    Spacer(Modifier.width(8.dp))
                }
                GlassButton(Ic.Search, "Search") { if (W.stack.last().kind != "search") W.go(Page("search")) }
                Spacer(Modifier.width(8.dp))
                GlassButton(Ic.Cast, "Play on: " + (Engine.devices.firstOrNull { it.id == Engine.dev }?.name ?: "choose"), wide = true) { castOpen = true }
            }
        }
        if (Look.low && wideScreen()) LowTools()
        if (heading && solid && !title.isNullOrEmpty()) Text(
            title, color = EFg, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 33.sp,
            modifier = Modifier.fillMaxWidth().background(EBg).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp).semantics { heading() }
        )
    }
    if (castOpen) PlayOnDialog { castOpen = false }
}

private val SCREENS = listOf("dark" to "Dark", "light" to "Light", "yellow" to "Yellow on black")
@Composable
private fun wideScreen() = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 760

/** Low vision on a wide screen: smaller text, larger text and the screen's colours, under the bar at the top (as on the web page). */
@Composable
private fun LowTools() {
    val sizes = listOf("normal" to "Normal", "large" to "Large", "larger" to "Larger", "largest" to "Largest")
    val screens = listOf("dark" to "Dark", "light" to "Light", "yellow" to "Yellow on black")
    val si = sizes.indexOfFirst { it.first == Engine.sOpt("size") }.coerceAtLeast(0)
    val sc = screens.indexOfFirst { it.first == Engine.sOpt("screen") }.coerceAtLeast(0)
    Row(Modifier.fillMaxWidth().background(EBg).padding(start = 10.dp, end = 10.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WebBtn("A\u2212", label = "Smaller text, now ${sizes[si].second}") {
            if (si == 0) Engine.say("Text size is already the smallest (normal).") else Engine.sightSave(mapOf("size" to sizes[si - 1].first), "Text size: ${sizes[si - 1].second.lowercase()}.")
        }
        WebBtn("A+", label = "Larger text, now ${sizes[si].second}") {
            if (si >= sizes.size - 1) Engine.say("Text size is already the largest.") else Engine.sightSave(mapOf("size" to sizes[si + 1].first), "Text size: ${sizes[si + 1].second.lowercase()}.")
        }
        val n = screens[(sc + 1) % screens.size]
        WebBtn("Screen: ${screens[sc].second.substringBefore(" ")}", label = "Screen: ${screens[sc].second.lowercase()}. Press for ${n.second.lowercase()}.",
            modifier = Modifier.weight(1f)) { Engine.sightSave(mapOf("screen" to n.first), "Screen: ${n.second.lowercase()}.") }
    }
}

/** A thick outline on what has the focus (a keyboard or switch access), low vision's "Extra-thick outline" setting. */
@Composable
fun Modifier.focusRing(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(14.dp)): Modifier {
    if (!Look.focusRing) return this
    var f by remember { mutableStateOf(false) }
    return this.onFocusChanged { f = it.isFocused }.then(if (f) Modifier.border(6.dp, EGreen, shape) else Modifier)
}

/** The web page's logo: headphones on a teal tile. */
@Composable
fun LogoMark(size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(12.dp))
            .background(if (Look.low) Brush.linearGradient(listOf(EFg, EFg)) else Brush.linearGradient(listOf(Color(0xFF5EEAD4), Color(0xFF2DD4BF), Color(0xFF0F9E8E)))),
        contentAlignment = Alignment.Center
    ) { Icon(Ic.Headphones, null, tint = if (Look.low) EBg else Color(0xFF0B0D11), modifier = Modifier.size(size * 0.62f)) }
}

/** A round glass button in the top bar (Search, Play on, Back). */
@Composable
fun GlassButton(icon: ImageVector, label: String, wide: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.height(if (Look.low) 52.dp else 44.dp).width(if (wide) 58.dp else if (Look.low) 52.dp else 44.dp).focusRing()
            .clip(RoundedCornerShape(if (wide) 26.dp else 12.dp))
            .background(if (Look.low) EBtn2 else Color(0x12FFFFFF))
            .border(Look.line, if (Look.low) ELine else Color(0x14FFFFFF), RoundedCornerShape(if (wide) 26.dp else 12.dp))
            .clickable(onClick = onClick).semantics { contentDescription = label; role = Role.Button },
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = EFg, modifier = Modifier.size(22.dp)) }
}

/** A round button sitting right on a picture (a title's page): see-through dark, so it shows on a bright picture. */
@Composable
private fun PicButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(46.dp).focusRing().clip(CircleShape).background(Color(0x59000000))
            .clickable(onClick = onClick).semantics { contentDescription = label; role = Role.Button },
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
}

@Composable
fun PlayOnDialog(onClose: () -> Unit) {
    LaunchedEffect(Unit) { Engine.refreshDevices() }
    ChoiceDialog("Play on", Engine.devices.map { it.id to it.name }, Engine.dev, { Engine.pickDevice(it) }, onClose)
}

@Composable
private fun BottomNav() {
    if (W.player) return
    Box(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp, top = 4.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (Look.low) EBg else Color(0xE612151C))
                .border(Look.line, if (Look.low) ELine else Color(0x1AFFFFFF), RoundedCornerShape(24.dp)).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Triple("home", "Home", Ic.Home), Triple("shows", "Shows", Ic.Tv), Triple("movies", "Movies", Ic.Movie),
                Triple("books", "Books", Ic.Headphones), Triple("you", "Settings", Ic.Settings)
            ).forEach { (k, l, ic) ->
                val on = W.tab == k
                Column(
                    Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (on) (if (Look.low) EMain else Color(0x242DD4BF)) else Color.Transparent)
                        .clickable {
                            when (k) {
                                "shows" -> W.openTab(k, Page("libtab", "tvshows"))
                                "movies" -> W.openTab(k, Page("libtab", "movies"))
                                "books" -> W.openTab(k, Page("books"))
                                "you" -> W.openTab(k, Page("settings"))
                                else -> W.openTab(k)
                            }
                        }
                        .semantics { contentDescription = l + if (on) ", selected" else ""; role = Role.Tab },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    val c = if (Look.low) (if (on) EInk else EFg) else if (on) EGreen else ESub
                    Icon(ic, null, tint = c, modifier = Modifier.size(24.dp))
                    val fs = (12f * minOf(1f, 1.45f / Look.textScale)).sp
                    // (a longer name like "Settings" gets a little smaller rather than cut off with big text)
                    androidx.compose.foundation.text.BasicText(l, Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp), maxLines = 1,
                        style = androidx.compose.ui.text.TextStyle(color = c, fontSize = fs, fontWeight = if (on || Look.low) FontWeight.Bold else FontWeight.Medium),
                        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = fs, stepSize = 0.5.sp))
                }
            }
        }
    }
}

/** What's playing, above the tabs (as on the web page): the picture, its name and where it's at, and Stop, Back 10,
 *  Play/Pause, Forward 30 and Next. Tap the picture or the name for the player. */
@Composable
private fun MiniPlayer() {
    val st = Engine.status()
    if (!st.playing || W.player) return
    if (W.stack.lastOrNull()?.kind == "nowplaying") return
    // just started here: the full-screen player is opening (not this first)
    val cur: Any? = Engine.vd ?: Engine.bk ?: Engine.loc
    if (cur != null && W.openedFor !== cur) return
    val v = Engine.vd; val b = Engine.bk
    val rc = if (Engine.rcOn) Engine.rc else null
    val pic = when {
        rc != null -> if (Engine.rcBook) "/api/play/books/cover/${rc.s("item")}" else "/api/play/img/${rc.s("item")}/Primary"
        b != null -> "/api/play/books/cover/${b.id}"
        v != null -> "/api/play/img/${v.item}/Primary"
        Engine.loc != null -> "/api/play/img/${Engine.loc!!.item}/Primary"
        else -> ""
    }
    val title = b?.title ?: v?.title ?: Engine.loc?.title ?: st.title.ifEmpty { st.text }
    val (pos, len) = Engine.posDur()
    val where = (if (st.paused) "Paused" else "Playing") + when {
        rc != null -> " on " + Engine.rcWhere()
        st.tv -> " on " + (Engine.devices.firstOrNull { it.id == Engine.dev }?.name ?: "the TV")
        Engine.tg != null -> " together"
        len > 0 -> " · ${clock(pos)} / ${clock(len)}"
        else -> ""
    }
    val spoken = title + ", " + (if (st.paused) "paused" else "playing") + when {
        rc != null -> " on " + Engine.rcWhere()
        st.tv -> " on " + (Engine.devices.firstOrNull { it.id == Engine.dev }?.name ?: "the TV")
        Engine.tg != null -> " together"
        else -> ""
    }           // (what TalkBack says when it changes: never the clock, which would be read every second)
    val open = { if (v != null || b != null || Engine.loc != null || rc != null) W.player = true else W.go(Page("nowplaying")) }
    val local = Engine.mode != Engine.Mode.NONE && Engine.tg == null
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Column(
        Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp))
            .background(if (Look.low) EBtn2 else Color(0xF012151C)).border(Look.line, if (Look.low) ELine else Color(0x1AFFFFFF), RoundedCornerShape(20.dp))
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = open).clearAndSetSemantics { contentDescription = spoken; liveRegion = LiveRegionMode.Polite; onClick("Open the player") { open(); true } }
                .padding(start = 10.dp, end = 14.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!Look.low) Box(Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(EBtn2)) {
                if (pic.isNotEmpty() && Look.posters) AsyncImage(picUrl(pic, 160), null, Img.loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f).padding(start = if (Look.low) 6.dp else 12.dp)) {
                Text(title, color = EFg, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(where, color = if (Look.low) EFg else ESub, fontSize = 13.sp, maxLines = 1)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), horizontalArrangement = if (Look.low) Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally) else Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            MiniBtn(Ic.Stop, Engine.stopLabel) { Engine.stopPressed() }
            MiniBtn(Ic.Replay, if (local) "Back 10 seconds" else "Back 30 seconds") { Engine.cmd(if (local) "back10" else "back30") }
            Box(
                Modifier.size(if (Look.low) 54.dp else 52.dp).clip(if (Look.low) RoundedCornerShape(14.dp) else CircleShape).background(EMain).clickable { Engine.cmd("playpause") }
                    .semantics { contentDescription = if (st.paused) "Play" else "Pause"; role = Role.Button },
                contentAlignment = Alignment.Center
            ) { Icon(if (st.paused) Ic.Play else Ic.Pause, null, tint = EInk, modifier = Modifier.size(30.dp)) }
            MiniBtn(Ic.Forward, "Forward 30 seconds") { Engine.cmd("fwd30") }
            if (st.hasNext && !st.book) MiniBtn(Ic.Next, "Next episode") { Engine.cmd("next") }
            else if (st.book && st.hasNext) MiniBtn(Ic.Next, "Next chapter") { Engine.cmd("next") }
            val tid = trkItem()
            if (tid.isNotEmpty() && !Engine.audioOnly) MiniBtn(Ic.Subtitles, "Audio and subtitles") { W.trk = tid }
        }
        if (len > 0) Box(Modifier.fillMaxWidth().height(if (Look.low) 5.dp else 3.dp).background(if (Look.low) ESub.copy(alpha = 0.35f) else Color(0x40FFFFFF))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((pos / len).toFloat().coerceIn(0f, 1f)).background(EGreen))
        }
    } }
}

/** The video whose sound track and subtitles can be changed now: on this phone, or on the TV. */
fun trkItem(): String = when {
    Engine.tg != null -> if (Engine.tg?.kind != "book" && Engine.mode == Engine.Mode.VIDEO) Engine.vd?.item ?: "" else ""
    Engine.mode == Engine.Mode.VIDEO -> Engine.vd?.item ?: ""
    Engine.mode == Engine.Mode.NONE && !Engine.isPhone -> Engine.tvItem()
    else -> ""
}

/** The Audio and subtitles box, as on the web page: comes up from the bottom; what's picked is used when it closes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackSheet(id: String, close: () -> Unit) {
    var t by remember(id) { mutableStateOf<JSONObject?>(null) }
    var err by remember(id) { mutableStateOf("") }
    var a by remember(id) { mutableStateOf<Int?>(null) }
    var sv by remember(id) { mutableIntStateOf(-1) }
    LaunchedEffect(id) {
        try {
            val j = Engine.tracksOf(id)
            if (j.err().isNotEmpty()) { err = j.err(); return@LaunchedEffect }
            val (ca, cs) = Engine.trkNow(id, j)
            a = ca; sv = cs
            t = j
        } catch (e: Exception) { err = e.message ?: "Couldn't reach the PC." }
    }
    val done = { if (t != null) { if (Engine.loc?.item == id) Engine.trkPick(id, a, null) else Engine.trkUse(id, a, sv) }; close() }
    // a TV: the remote starts on the sound track it plays with
    val curFr = remember { androidx.compose.ui.focus.FocusRequester() }
    if (Engine.isTv) LaunchedEffect(t == null) { if (t != null) for (k in 0 until 8) { delay(120); if (runCatching { curFr.requestFocus() }.isSuccess) break } }
    val first = remember(t) { a }
    val sound = Engine.loc?.item == id                       // (just the sound: no subtitles)
    val st = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = done, sheetState = st, containerColor = ECard) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            item { Text("Audio and subtitles", color = EFg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() }) }
            val j = t
            if (j == null) { item { Text(err.ifEmpty { "Loading…" }, color = ESub, modifier = Modifier.padding(vertical = 12.dp)) }; return@LazyColumn }
            item { Text("Audio", color = ESub, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() }) }
            val audio = j.optJSONArray("audio").objs()
            if (audio.isEmpty()) item { Text("No sound tracks found", color = ESub) }
            items(audio) { x -> TrkRadio(x.s("label"), a == x.optInt("index"), if (x.optInt("index") == first) Modifier.focusRequester(curFr) else Modifier) { a = x.optInt("index") } }
            if (!sound) item { Text("Subtitles", color = ESub, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() }) }
            val subs = j.optJSONArray("subs").objs()
            if (sound) Unit
            else if (subs.isEmpty()) item { Text("None in this file", color = ESub) }
            else {
                item { TrkRadio("Off", sv < 0) { sv = -1 } }
                items(subs) { x -> TrkRadio(x.s("label"), sv == x.optInt("index")) { sv = x.optInt("index") } }
            }
            item { Box(Modifier.padding(top = 18.dp)) { WebBtn("Done", main = true, modifier = Modifier.fillMaxWidth()) { done() } } }
        }
    }
}

/** On a title's page, right under its buttons: the sound track and the subtitles it will play with, each a button to
 *  change it. (While it plays, it's changed there at once.) [plain]: the no-vision layout's own buttons. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackLine(id: String, t: JSONObject?, modifier: Modifier = Modifier, plain: Boolean = false, sound: Boolean = false) {
    val audio = t?.optJSONArray("audio").objs(); val subs = if (sound) emptyList() else t?.optJSONArray("subs").objs()
    if (t == null || audio.isEmpty() && subs.isEmpty()) return
    var seq by remember { mutableIntStateOf(0) }
    var open by remember(id) { mutableStateOf("") }
    val playing = Engine.vd?.takeIf { it.item == id }
    val (a, s) = remember(id, t, seq, playing, playing?.aidx, playing?.sidx, Engine.mediaReady) { Engine.trkNow(id, t) }
    val an = audio.firstOrNull { it.optInt("index") == a }?.s("label") ?: audio.firstOrNull()?.s("label") ?: "None found"
    val sn = if (subs.isEmpty()) "None in this file" else subs.firstOrNull { it.optInt("index") == s }?.s("label") ?: "Off"
    if (plain) {
        // (only one: said, nothing to press)
        if (audio.size > 1) OutlinedButton(onClick = { open = "a" }, modifier = modifier.fillMaxWidth()) { Text("Audio: $an. Change", Modifier.fillMaxWidth()) } else Text("Audio: $an.")
        if (sound) Unit
        else if (subs.isNotEmpty()) OutlinedButton(onClick = { open = "s" }, modifier = modifier.fillMaxWidth()) { Text("Subtitles: $sn. Change", Modifier.fillMaxWidth()) } else Text("Subtitles: none in this file.")
    } else FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = if (Look.low) 1 else Int.MAX_VALUE) {
        TrackBtn(Ic.VolumeOn, "Audio", an, audio.size > 1) { open = "a" }
        TrackBtn(Ic.Subtitles, "Subtitles", sn, subs.isNotEmpty()) { open = "s" }
    }
    if (open == "a") ChoiceDialog("Audio", audio.map { it.optInt("index").toString() to it.s("label") }, a.toString(), { Engine.trkPick(id, it.toInt(), null); seq++ }, { open = "" })
    if (open == "s") ChoiceDialog("Subtitles", listOf("-1" to "Off") + subs.map { it.optInt("index").toString() to it.s("label") }, s.toString(), { Engine.trkPick(id, null, it.toInt()); seq++ }, { open = "" })
}

@Composable
private fun TrackBtn(icon: ImageVector, what: String, now: String, many: Boolean, onClick: () -> Unit) {
    val tv = tvPill()
    val shape = if (tv != null) TvPillShape else RoundedCornerShape(if (Look.low) 14.dp else 12.dp)
    val ink = tv?.ink ?: EFg
    val look = if (Look.low) Modifier.fillMaxWidth() else Modifier
    Row(
        look.heightIn(min = if (Look.low) 64.dp else 52.dp).then(if (many) Modifier.focusRing(shape) else Modifier).clip(shape)
            .then(if (many) Modifier.background(tv?.bg ?: EBtn2).border(Look.line, tv?.line ?: ELine, shape).pillClick(tv, onClick) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = "$what: $now" + if (many) ". Change" else ""; if (many) role = Role.Button }
            .padding(horizontal = if (!many) 4.dp else if (tv != null) 22.dp else 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f, fill = false).padding(start = 12.dp)) {
            Text(what, color = if (tv?.focused == true) ink else ESub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clearAndSetSemantics { })
            Text(now, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = if (Look.low) 4 else 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics { })
        }
        if (many) Icon(Ic.Chevron, null, tint = ink, modifier = Modifier.padding(start = 8.dp).size(20.dp))
    }
}

@Composable
private fun TrkRadio(label: String, on: Boolean, mod: Modifier = Modifier, onPick: () -> Unit) {
    Row(
        mod.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) (if (Look.low) EBtn2 else Color(0x242DD4BF)) else Color.Transparent)
            .then(if (on && Look.low) Modifier.border(Look.line, EGreen, RoundedCornerShape(12.dp)) else Modifier)
            .clickable(onClick = onPick).semantics(mergeDescendants = true) { role = Role.RadioButton; selected = on }
            .padding(horizontal = if (Engine.isTv) 18.dp else 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (on) EGreen else ESub, CircleShape), contentAlignment = Alignment.Center) {
            if (on) Box(Modifier.size(11.dp).clip(CircleShape).background(EGreen))
        }
        Text(label, color = EFg, fontSize = 16.sp, modifier = Modifier.padding(start = 14.dp))
    }
}

@Composable
private fun MiniBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(if (Look.low) 54.dp else 48.dp).clip(if (Look.low) RoundedCornerShape(14.dp) else CircleShape)
            .then(if (Look.low) Modifier.border(Look.line, ELine, RoundedCornerShape(14.dp)) else Modifier)
            .clickable(onClick = onClick).semantics { contentDescription = label; role = Role.Button },
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = EFg, modifier = Modifier.size(if (Look.low) 28.dp else 26.dp)) }
}

// ------------------------------------------------------------------------------------------- the drawer
@Composable
private fun Drawer(close: () -> Unit) {
    val home = W.cache["/api/play/home"]
    val libs = home?.optJSONArray("libraries").objs()
    ModalDrawerSheet(drawerContainerColor = Color(0xFF1A1A1A)) {
        Column(Modifier.statusBarsPadding().padding(16.dp)) {
            Text(Engine.me?.s("name") ?: "", color = EFg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(if (Api.atHome) "At home" else "Away from home", color = ESub, fontSize = 13.sp)
        }
        HorizontalDivider(color = Color(0xFF333333))
        @Composable fun entry(label: String, icon: ImageVector, go: () -> Unit) {
            NavigationDrawerItem(
                label = { Text(label) }, selected = false, icon = { Icon(icon, null) },
                onClick = { close(); go() },
                colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent, unselectedTextColor = Color.White, unselectedIconColor = Color.White),
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            entry("Home", Ic.Home) { W.openTab("home") }
            libs.forEach { l ->
                if (l.s("type") == "books") entry("Audiobooks", Ic.Book) { W.openTab("books", Page("books")) }   // the PC lists it with the libraries
                else entry(l.s("name"), if (l.s("type") == "tvshows") Ic.Tv else Ic.Movie) { W.openTab("lib", Page("library", l.s("id"), l.s("name"))) }
            }
            if (home == null) entry("Audiobooks", Ic.Book) { W.openTab("books", Page("books")) }        // not loaded yet
            entry("Favorites", Ic.HeartFull) { W.openTab("home", Page("favorites")) }
            entry("Downloads", Ic.Download) { W.openTab("downloads") }
            if (!Engine.audioOnly) entry("Without audio description", Ic.Ear) { W.openTab("lib", Page("list", "noad", "Without audio description")) }
            if (!Engine.audioOnly) entry("Requests for audio description", Ic.Ear) { W.openTab("lib", Page("list", "requests", "Requests for audio description")) }
            entry("Settings", Ic.Settings) { W.go(Page("settings")) }
            entry("Sign out", Ic.Logout) { Engine.signOut() }
        }
    }
}

// ------------------------------------------------------------------------------------------- shared pieces
@Composable
fun RowTitle(text: String, onMore: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onMore != null) Modifier.clickable(onClick = onMore) else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp).semantics { heading() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = EFg, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        if (onMore != null) Icon(Ic.Chevron, null, tint = EFg, modifier = Modifier.size(30.dp))
    }
}

/** A picture with Emby's marks: watched tick, episodes still to watch, how far in, no AD. */
@Composable
fun Poster(item: Item?, src: String, w: Int, modifier: Modifier, fallback: String = "", round: Dp = 12.dp, icon: ImageVector? = null) {
    Box(modifier.clip(RoundedCornerShape(round)).background(ECard)) {
        if (src.isEmpty() || icon != null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (icon != null) Icon(icon, null, tint = EFg, modifier = Modifier.fillMaxSize(0.4f))
            else Text(fallback.ifEmpty { item?.name ?: "" }, color = ESub, textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp), fontSize = 14.sp)
        }
        if (src.isNotEmpty() && !Look.posters) Box(Modifier.fillMaxSize().background(EBtn2), contentAlignment = Alignment.Center) {
            Text(fallback.ifEmpty { item?.name ?: "" }, color = EFg, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp), fontSize = 16.sp)
        }
        else if (src.isNotEmpty()) AsyncImage(picUrl(src, w), null, Img.loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (item != null) {
            val played = W.isPlayed(item)
            when {
                played -> Badge(Modifier.align(Alignment.BottomEnd)) { Icon(Ic.Check, null, tint = EInk, modifier = Modifier.size(16.dp)) }
                item.unplayed > 0 -> Badge(Modifier.align(Alignment.TopEnd)) { Text("${item.unplayed}", color = EInk, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
            if (item.hasAd == true && !item.audioOnly && item.type != "Book") AdMark(Modifier.align(Alignment.TopStart).padding(8.dp))
            if (item.pct in 1..99 && !played) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color(0x66000000))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(item.pct / 100f).background(EGreen))
            }
        }
    }
}

@Composable
private fun Badge(modifier: Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.padding(6.dp).heightIn(min = 26.dp).widthIn(min = 26.dp).clip(CircleShape).background(EGreen).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PosterCard(item: Item, width: Dp, wide: Boolean = false, square: Boolean = false, sub: String? = null,
               onLong: (() -> Unit)? = null, fkey: String = item.id, outer: Modifier = Modifier, onTap: () -> Unit = { W.open(item) }) {
    val ep = item.type == "Episode"
    val title = if (ep) item.seriesName.ifEmpty { item.name } else item.name.ifEmpty { item.label }
    val subtitle = sub ?: when {
        ep -> item.epTitle()
        item.type == "NewEpisodes" -> item.newEps()
        item.type == "Series" -> item.years
        item.type == "Book" -> item.author
        else -> item.year
    }
    val g = rememberTvGrow()
    Column(
        (if (g != null) Modifier.growCard(g) else Modifier.tvGrow()).width(width).then(outer).tvFocusKey(fkey)
            .combinedClickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = growInd(g), onClick = onTap, onLongClick = onLong)
            .clearAndSetSemantics { contentDescription = item.spoken(); role = Role.Button; onClick { onTap(); true } },
        horizontalAlignment = Alignment.Start
    ) {
        val src = when {
            wide -> item.thumb.ifEmpty { item.backdrop.ifEmpty { item.poster } }
            else -> item.poster.ifEmpty { item.thumb }
        }
        // (a TV: a bigger picture for its big screen; the words kept in from the edges, clear of the highlight's outline)
        val tv = Engine.isTv
        Poster(item, src, if (wide) (if (tv) 1280 else 800) else (if (tv) 480 else 320), Modifier.growPic(g).fillMaxWidth().aspectRatio(if (wide) 16f / 9f else if (square) 1f else 2f / 3f), title)
        val side = if (tv && g == null) 12.dp else 0.dp
        Text(title, color = EFg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = if (Look.low) 4 else 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.growBelow(g).fillMaxWidth().padding(top = 8.dp, start = side, end = side))
        if (subtitle.isNotEmpty()) Text(subtitle, color = ESub, fontSize = 13.sp, maxLines = if (Look.low) 3 else 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.growBelow(g).fillMaxWidth().padding(start = side, end = side))
        if (tv) Spacer(Modifier.height(10.dp))
    }
}

fun LazyListScope.posterRow(title: String, list: List<Item>, width: Dp, wide: Boolean = false, square: Boolean = false,
                            onMore: (() -> Unit)? = null, click: ((Item) -> Unit)? = null) {
    if (list.isEmpty()) return
    item { RowTitle(title, onMore) }
    item {
        LazyRow(Modifier.fillMaxWidth().tvRow(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = tvRowTop), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list) { it ->
                PosterCard(it, width, wide, square,
                    onLong = if (it.type == "Episode" && it.seriesId.isNotEmpty()) ({ W.go(Page("item", it.seriesId, it.seriesName, "Series")) }) else null,
                    fkey = title + "|" + it.id, onTap = { if (click != null) click(it) else W.open(it) })
            }
            if (onMore != null && Engine.isTv) item { SeeAllCard(title, width, wide, square, onMore) }
        }
    }
}

/** A TV: room above a row's covers for the one that grows, clear of the row's name. */
private val tvRowTop: Dp get() = if (tvPills) 14.dp else 0.dp

/** A TV: "See all" as the last card of a row. */
@Composable
fun SeeAllCard(title: String, width: Dp, wide: Boolean = false, square: Boolean = false, onClick: () -> Unit) {
    val g = rememberTvGrow()
    Column(Modifier.growCard(g).width(width).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = growInd(g), onClick = onClick)
        .semantics(mergeDescendants = true) { contentDescription = "See all: $title"; role = Role.Button }) {
        Box(Modifier.growPic(g).fillMaxWidth().aspectRatio(if (wide) 16f / 9f else if (square) 1f else 2f / 3f).clip(RoundedCornerShape(12.dp)).background(EBtn2)
            .border(Look.line, ELine, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Ic.Chevron, null, tint = EFg, modifier = Modifier.size(34.dp))
                Text("See all", color = EFg, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun Loading(err: String) {
    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        if (err.isNotEmpty()) Text(err, color = ESub, textAlign = TextAlign.Center) else CircularProgressIndicator(color = EGreen)
    }
}

@Composable
private fun OfflineNote() {
    if (!Engine.offline) return
    Column(Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(10.dp)).background(if (Look.low) EBtn2 else Color(0xFF3A1F1F))
        .then(if (Look.low) Modifier.border(Look.line, ELine, RoundedCornerShape(10.dp)) else Modifier).padding(14.dp)) {
        Text("Can't reach the PC - what's downloaded still plays.", color = EFg)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 6.dp)) {
            Text("Try again", color = EGreen, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { Engine.boot() })
            Text("Downloads", color = EGreen, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { W.openTab("downloads") })
        }
    }
}

/** "Version 1.9.0 is ready": what's new, and Install. */
@Composable
fun UpdateCard() {
    if (Update.available.isEmpty()) return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var more by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(16.dp)).background(ECard)
        .border(1.dp, ELine, RoundedCornerShape(16.dp)).padding(16.dp)) {
        Text("Version ${Update.available} is ready", color = EFg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text("You have ${Update.mine}.", color = ESub, fontSize = 14.sp)
        if (more) Text(Update.notes, color = EFg, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        if (Update.message.isNotEmpty()) Text(Update.message, color = EWarn, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (Update.progress >= 0) {
                // Install greyed out while it downloads
                Text("Install", color = Color(0xFF8A8A8A), fontSize = 20.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF3A3A3A)).padding(horizontal = 16.dp, vertical = 6.dp)
                        .semantics { role = Role.Button; disabled() })
                Text("Downloading, ${Update.progress / 10 * 10} percent…", color = EFg, fontSize = 15.sp,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            } else {
                WhitePill("Install", null, Modifier) { Engine.scope.launch { Update.install(ctx) } }
                WhitePill(if (more) "Less" else "What's new", null, Modifier, dark = true) { more = !more }
            }
        }
        if (Update.progress >= 0) LinearProgressIndicator(progress = { Update.progress / 100f }, color = EGreen, trackColor = ECard,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
}

@Composable
private fun InviteCards() {
    if (Engine.invites.isEmpty() || Engine.tg != null) return
    Engine.invites.forEach { r ->
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp)).background(if (Look.low) EBtn2 else Color(0xFF1E3A1D))
                .then(if (Look.low) Modifier.border(Look.line, ELine, RoundedCornerShape(12.dp)) else Modifier).padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.Group, null, tint = EGreen)
                Text(Engine.inviteLine(r), color = EFg, fontWeight = if (r.b("invited")) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WhitePill("Join", Ic.Play, Modifier.weight(1f).heightIn(min = 44.dp)) { Engine.tgJoin(r.s("id")) }
                WhitePill("Not now", null, Modifier.weight(1f).heightIn(min = 44.dp), dark = true) { Engine.inviteNo(r) }
            }
            // (they may control it: from here, without joining to listen)
            if (r.b("control")) WhitePill("Control only", null, Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 44.dp), dark = true) { Engine.rcOpen(r.s("id")) }
        }
    }
}

@Composable
fun WhitePill(text: String, icon: ImageVector?, modifier: Modifier, dark: Boolean = false, size: Int = 20, onClick: () -> Unit) {
    val tv = tvPill()
    val shape = if (tv != null) TvPillShape else RoundedCornerShape(14.dp)
    Row(
        modifier.then(if (Look.low) Modifier.heightIn(min = 64.dp) else Modifier).clip(shape).background(tv?.bg ?: if (dark) EBtn2 else EMain)
            .then(if (dark || Look.low || tv != null) Modifier.border(if (Look.low) Look.line else 1.dp, tv?.line ?: if (dark) ELine else EMain, shape) else Modifier).pillClick(tv, onClick)
            .semantics { role = Role.Button }.padding(horizontal = if (Look.low) 20.dp else 16.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, null, tint = tv?.ink ?: if (dark) EFg else EInk, modifier = Modifier.size(26.dp))
        Text(text, color = tv?.ink ?: if (dark) EFg else EInk, fontSize = size.sp, fontWeight = if (dark) FontWeight.SemiBold else FontWeight.ExtraBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = if (icon != null) 8.dp else 0.dp))
    }
}

@Composable
private fun Action(label: String, icon: ImageVector, tint: Color = EFg, onTap: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onTap).padding(horizontal = 12.dp, vertical = 6.dp)
            .clearAndSetSemantics { contentDescription = label; role = Role.Button; onClick { onTap(); true } },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(32.dp))
        Text(label, color = ESub, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Pull down to bring a page up to date (asks the PC again). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Refreshable(modifier: Modifier, belowTopBar: Boolean, content: @Composable BoxScope.() -> Unit) {
    if (Engine.isTv) { Box(modifier, content = content); return }        // (a TV can't pull down; pages bring themselves up to date)
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { refreshing = true; W.refresh++; scope.launch { delay(1200); refreshing = false } },
        modifier = modifier, state = state,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state, isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter).then(if (belowTopBar) Modifier.statusBarsPadding().padding(top = 56.dp) else Modifier)
            )
        },
        content = content
    )
}

// ------------------------------------------------------------------------------------------- home (as on the web page)
/** The "AD" mark on a poster that has audio description. */
@Composable
fun AdMark(modifier: Modifier = Modifier) {
    Text(
        "AD", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xC70B0D11))
            .border(1.5.dp, Color.White, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp)
            .semantics { contentDescription = "Audio description" }
    )
}

/** A row's name, with "See all" at the right. */
@Composable
private fun WebRowTitle(text: String, onAll: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 26.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = EFg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 27.sp,
            modifier = Modifier.weight(1f).semantics { heading() })
        if (onAll != null) Text("See all", color = ESub, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.focusProperties { canFocus = !Engine.isTv }.heightIn(min = if (Look.low) 56.dp else 0.dp).clip(RoundedCornerShape(10.dp))
                .then(if (Look.low) Modifier.border(Look.line, ELine, RoundedCornerShape(10.dp)) else Modifier).clickable(onClick = onAll)
                .wrapContentHeight(Alignment.CenterVertically).padding(horizontal = if (Look.low) 12.dp else 8.dp, vertical = 8.dp)
                .semantics { contentDescription = "See all: $text"; role = Role.Button })
    }
}

private data class HomeRow(val kind: String, val title: String, val shape: String, val query: String = "")
private val HOME_ROWS = listOf(
    HomeRow("continue", "Continue watching", "land"), HomeRow("recent", "New with audio description", "land", "&group=1"),
    HomeRow("shows", "New TV shows", "post", "&ad=all&sort=added&desc=1"), HomeRow("movies", "New movies", "post", "&ad=all&sort=added&desc=1"),
    HomeRow("books_continue", "Audiobooks in progress", "sq")
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WebHome(p: Page) {
    val rows = HOME_ROWS.filter { !(Engine.audioOnly && it.kind == "recent") }.map { r ->
        val path = if (Engine.offline) null else if (r.kind.startsWith("books_")) "/api/play/books/list?kind=${r.kind}" else "/api/play/list?kind=${r.kind}${r.query}"
        r to rememberData(path)
    }
    // the big pictures at the top: up to 3 in progress, then what's new (as on the web page)
    val hero = remember(rows.map { it.second.first }) {
        val pick = mutableListOf<Pair<Item, String>>()
        listOf("continue" to 3, "recent" to 5, "movies" to 5, "shows" to 5).forEach { (k, n) ->
            var c = 0
            rows.firstOrNull { it.first.kind == k }?.second?.first?.itemList()?.forEach { it ->
                val art = it.j.s("series_backdrop").ifEmpty { it.backdrop.ifEmpty { it.thumb } }
                if (pick.size < 5 && c < n && art.isNotEmpty() && pick.none { q -> q.first.id == it.id }) { pick.add(it to k); c++ }
            }
        }
        pick.toList()
    }
    val loading = rows.all { it.second.first == null }
    val low = Look.low
    Column(Modifier.fillMaxSize()) {
    if (low) TopBar(null, {}, heading = false)
    Box(Modifier.fillMaxSize()) {
        Refreshable(Modifier.fillMaxSize(), belowTopBar = !low) {
            LazyColumn(Modifier.fillMaxSize().tvScrollEnds(W.list(p)), state = W.list(p), contentPadding = PaddingValues(bottom = 190.dp)) {
                if (hero.isNotEmpty()) item {
                    val sc = rememberCoroutineScope(); val lst = W.list(p)
                    // a TV: on the big picture, the page goes right to its top (so all of it shows)
                    Box(Modifier.onFocusChanged { if (it.hasFocus && Engine.isTv) sc.launch { lst.animateScrollToItem(0) } }) { HeroPager(hero) }
                } else if (!low) item { Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars).height(84.dp)) }
                item { OfflineNote() }
                item { InviteCards() }
                item { PartnerAskCards() }
                item { UpdateCard() }
                if (Engine.offline) return@LazyColumn
                if (loading) item { Loading(rows.firstOrNull { it.second.second.isNotEmpty() }?.second?.second ?: "") }
                rows.forEach { (r, d) ->
                    val list = d.first?.itemList()?.take(30) ?: emptyList()
                    if (list.isEmpty()) return@forEach
                    item(key = "h_" + r.kind) {
                        WebRowTitle(r.title) {
                            if (r.kind.startsWith("books_")) W.openTab("books", Page("books")) else W.go(Page("list", r.kind, r.title, r.query))
                        }
                    }
                    item(key = "r_" + r.kind) {
                        val all = { if (r.kind.startsWith("books_")) W.openTab("books", Page("books")) else W.go(Page("list", r.kind, r.title, r.query)) }
                        LazyRow(Modifier.fillMaxWidth().tvRow(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = tvRowTop), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(list) { it ->
                                val fk = r.kind + "|" + it.id
                                when (r.shape) {
                                    "land" -> PosterCard(it, if (low) 300.dp else 250.dp, wide = true, fkey = fk,
                                        onLong = if (it.type == "Episode" && it.seriesId.isNotEmpty()) ({ W.go(Page("item", it.seriesId, it.seriesName, "Series")) }) else null)
                                    "sq" -> PosterCard(it, if (low) 220.dp else 150.dp, square = true, fkey = fk)
                                    else -> PosterCard(it, if (low) 190.dp else 124.dp, fkey = fk)
                                }
                            }
                            // a TV: "See all" is a card at the end of the row (the remote gets there by going right)
                            if (Engine.isTv) item {
                                when (r.shape) {
                                    "land" -> SeeAllCard(r.title, if (low) 300.dp else 250.dp, wide = true, onClick = all)
                                    "sq" -> SeeAllCard(r.title, if (low) 220.dp else 150.dp, square = true, onClick = all)
                                    else -> SeeAllCard(r.title, if (low) 190.dp else 124.dp, onClick = all)
                                }
                            }
                        }
                    }
                }
            }
        }
        val ls = W.list(p)
        val scrolled by remember { derivedStateOf { ls.firstVisibleItemIndex > 0 || ls.firstVisibleItemScrollOffset > 120 } }
        if (!low) TopBar(null, {}, solid = scrolled, heading = false, floating = true)
    }
    }
}

/** The big picture at the top of Home: what's in progress and what's new, one at a time (swipe or the dashes). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroPager(list: List<Pair<Item, String>>) {
    val pager = androidx.compose.foundation.pager.rememberPagerState { list.size }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxWidth()) {
        androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxWidth()) { i -> HeroSlide(list[i].first, list[i].second) }
        if (list.size > 1) Row(
            Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val still = Look.low && Engine.sOn("still")
            list.forEachIndexed { j, (it, _) ->
                val on = pager.currentPage == j
                val t = if (it.type == "Episode") it.seriesName.ifEmpty { it.label } else it.name
                Box(
                    Modifier.size(width = if (Look.low) 48.dp else 34.dp, height = if (Look.low) 48.dp else 28.dp)
                        .focusProperties { canFocus = !Engine.isTv }.clickable { scope.launch { if (still) pager.scrollToPage(j) else pager.animateScrollToPage(j) } }
                        .semantics { contentDescription = "Featured ${j + 1} of ${list.size}: $t" + if (on) ", showing" else ""; role = Role.Button },
                    contentAlignment = Alignment.CenterStart
                ) { Box(Modifier.size(width = if (on) 28.dp else 16.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(if (on) (if (Look.low) EFg else Color.White) else if (Look.low) ESub.copy(alpha = 0.5f) else Color(0x66FFFFFF))) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroSlide(it: Item, k: String) {
    val ep = it.type == "Episode"
    val ne = it.type == "NewEpisodes"
    val series = it.type == "Series" || ne
    val art = it.j.s("series_backdrop").ifEmpty { it.backdrop.ifEmpty { it.thumb } }
    val title = if (ep) it.seriesName.ifEmpty { it.name } else it.name
    if (Look.low) {
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 40.dp).clip(RoundedCornerShape(24.dp)).background(EBtn2)
            .border(Look.line, ELine, RoundedCornerShape(24.dp))) {
            if (art.isNotEmpty() && Look.posters) AsyncImage(picUrl(art, 1280), null, Img.loader, Modifier.fillMaxWidth().aspectRatio(16f / 9f), contentScale = ContentScale.Crop)
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text((if (k == "continue") words("Continue watching") else if (Engine.audioOnly) (if (it.type == "Movie") "New movie" else "New show") else if (k == "recent") "New with audio description" else "With audio description").uppercase(),
                    color = EFg, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Text(title, color = EFg, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp, modifier = Modifier.semantics { heading() })
                val bits = (if (ne) listOf(it.newEps()) else if (ep) listOf(it.epTitle(), it.rt.ifEmpty { it.length }) else listOf(if (series) it.years else it.year, it.rt.ifEmpty { it.length }, it.rating))
                    .filter { b -> b.isNotEmpty() } + (if (it.resume.isNotEmpty()) listOf("Resumes at ${it.resume}") else emptyList())
                if (bits.isNotEmpty()) Text(bits.joinToString(" · "), color = EFg, fontSize = 16.sp)
                val play = if (series) "Episodes" else if (it.resume.isNotEmpty()) "Resume" else "Play"
                WebBtn(play, main = true, label = (if (series) "Open " else "$play ") + it.label.ifEmpty { title }, modifier = Modifier.fillMaxWidth()) {
                    if (series) W.open(it) else Engine.start(it, it.resume.isNotEmpty())
                }
                if (!series) WebBtn("More info", label = "More about $title", modifier = Modifier.fillMaxWidth()) {
                    if (!ep && it.seriesId.isNotEmpty()) W.go(Page("item", it.seriesId, it.seriesName, "Series")) else W.open(it)
                }
            }
        }
        return
    }
    Box(Modifier.fillMaxWidth().height(if (Engine.isTv) 420.dp else 560.dp).background(Color.Black)) {     // (a TV: the first row shows under it)
        if (art.isNotEmpty() && Look.posters) AsyncImage(picUrl(art, if ("/Backdrop" in art) 1920 else 1280), null, Img.loader, Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x1A0B0D11), 0.58f to Color(0xB80B0D11), 1f to EBg)))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                (if (k == "continue") words("Continue watching") else if (Engine.audioOnly) (if (it.type == "Movie") "New movie" else "New show") else if (k == "recent") "New with audio description" else "With audio description").uppercase(),
                color = EGreen, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp
            )
            Text(title, color = EFg, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 36.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val bits = (if (ne) listOf(it.newEps()) else if (ep) listOf(it.epTitle(), it.rt.ifEmpty { it.length }) else listOf(if (series) it.years else it.year, it.rt.ifEmpty { it.length }, it.rating))
                    .filter { b -> b.isNotEmpty() }
                Text(bits.joinToString("  ·  "), color = Color(0xFFD6DBE3), fontSize = 15.sp)
                if (it.hasAd != false && !it.audioOnly) Text("AD", color = Color(0xFFD6DBE3), fontSize = 11.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.border(1.5.dp, Color(0xFFD6DBE3), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp)
                        .semantics { contentDescription = "Audio description" })
                if (it.resume.isNotEmpty()) Text("Resumes at ${it.resume}", color = Color(0xFFD6DBE3), fontSize = 15.sp)
            }
            if (it.overview.isNotEmpty()) Text(it.overview, color = Color(0xFFD6DBE3), fontSize = 15.sp, lineHeight = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val play = if (series) "Episodes" else if (it.resume.isNotEmpty()) "Resume" else "Play"
                val tp = tvPill(); val ti = tvPill()                     // (a TV: dark ovals, white where the remote is)
                val shape = if (tp != null) TvPillShape else RoundedCornerShape(12.dp)
                Row(
                    Modifier.weight(1f).height(52.dp).clip(shape).background(tp?.bg ?: EMain).then(if (tp != null) Modifier.border(1.dp, tp.line, shape) else Modifier)
                        .pillClick(tp) { if (series) W.open(it) else Engine.start(it, it.resume.isNotEmpty()) }
                        .semantics(mergeDescendants = true) { contentDescription = (if (series) "Open " else "$play ") + it.label.ifEmpty { title }; role = Role.Button },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Ic.Play, null, tint = tp?.ink ?: EInk, modifier = Modifier.size(22.dp))
                    Text(play, color = tp?.ink ?: EInk, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp))
                }
                if (!series) Row(
                    Modifier.weight(1f).height(52.dp).clip(shape).background(ti?.bg ?: Color(0x33FFFFFF)).then(if (ti != null) Modifier.border(1.dp, ti.line, shape) else Modifier)
                        .pillClick(ti) { if (!ep && it.seriesId.isNotEmpty()) W.go(Page("item", it.seriesId, it.seriesName, "Series")) else W.open(it) }
                        .semantics(mergeDescendants = true) { contentDescription = "More about $title"; role = Role.Button },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Ic.Info, null, tint = ti?.ink ?: EFg, modifier = Modifier.size(22.dp))
                    Text("More info", color = ti?.ink ?: EFg, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------- favorites
@Composable
private fun HomePage(p: Page, favorites: Boolean, openDrawer: () -> Unit) {
    val (home, err) = rememberData(if (favorites || Engine.offline) null else "/api/play/home")
    val (fav, ferr) = rememberData(if (favorites) "/api/play/list?kind=favorites" else null)
    val (books, _) = rememberData(if (favorites || Engine.offline) null else "/api/play/books/list?kind=books_continue")
    Box(Modifier.fillMaxSize()) {
        Refreshable(Modifier.fillMaxSize(), belowTopBar = true) {
        LazyColumn(Modifier.fillMaxSize(), state = W.list(p), contentPadding = PaddingValues(bottom = 170.dp)) {
            item { Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars)) }
            item { Spacer(Modifier.height(76.dp)) }
            if (favorites) item { Text("Favorites", color = EFg, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() }) }
            item { OfflineNote() }
            item { InviteCards() }
            item { PartnerAskCards() }
            item { UpdateCard() }
            if (favorites) {
                val list = fav?.itemList()
                if (list == null) item { Loading(ferr) }
                else if (list.isEmpty()) item { Text("No favorites yet - tap the heart on a show or movie.", color = ESub, modifier = Modifier.padding(16.dp)) }
                else {
                    posterRow("Shows", list.filter { it.type == "Series" }, 130.dp)
                    posterRow("Movies", list.filter { it.type == "Movie" }, 130.dp)
                    posterRow("Episodes", list.filter { it.type == "Episode" }, 260.dp, wide = true)
                }
                return@LazyColumn
            }
            if (Engine.offline) return@LazyColumn
            if (home == null) { item { Loading(err) }; return@LazyColumn }
            val libs = home.optJSONArray("libraries").objs()
            if (libs.isNotEmpty()) {
                item { RowTitle("My Media") }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(libs) { l ->
                            Column(
                                Modifier.width(170.dp).clickable {
                                    if (l.s("type") == "books") W.openTab("books", Page("books")) else W.openTab("lib", Page("library", l.s("id"), l.s("name")))
                                }
                                    .clearAndSetSemantics { contentDescription = l.s("name"); role = Role.Button },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Poster(null, l.s("image"), 480, Modifier.fillMaxWidth().aspectRatio(16f / 9f), l.s("name"))
                                Text(l.s("name"), color = EFg, fontSize = 16.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
            posterRow(if (Engine.audioOnly) "Continue Listening" else "Continue Watching", home.itemList("resume"), 300.dp, wide = true)
            posterRow("Next Up", home.itemList("next_up"), 300.dp, wide = true)
            val bl = books?.itemList() ?: emptyList()
            posterRow("Continue Listening", bl, 170.dp, square = true, onMore = { W.openTab("books", Page("books")) })
            home.optJSONArray("latest").objs().forEach { r ->
                posterRow("Latest " + r.s("name"), r.itemList(), 130.dp, onMore = { W.openTab("lib", Page("library", r.s("id"), r.s("name"))) })
            }
            posterRow("Latest Audiobooks", home.itemList("books_latest"), 150.dp, square = true, onMore = { W.openTab("books", Page("books")) })
        }
        }
        TopBar(null, openDrawer)
    }
}

// ------------------------------------------------------------------------------------------- a grid of posters
@Composable
private fun GridPage(p: Page, openDrawer: () -> Unit) {
    var view by remember(p.id) { mutableStateOf(LibView.load(p.id)) }
    val path = when (p.kind) {
        "library" -> "/api/play/list?kind=library&parent=${enc(p.id)}" + view.query()
        "children" -> "/api/play/list?kind=children&parent=${enc(p.id)}"
        else -> if (p.id == "noad") "/api/play/list?kind=noad" else "/api/play/list?kind=${enc(p.id)}" + p.extra
    }
    val (d, err) = rememberData(path)
    val list = d?.itemList()
    val tv = Engine.isTv
    // the name and how many (as on the web page); a library: the round Sort and filter button, and the chips (kept for next
    // time). A TV: Sort and filter at the end of the chips (the remote goes along them to it), and it all scrolls with the posters.
    val head: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(start = if (tv) 0.dp else 16.dp, end = if (tv) 0.dp else 16.dp, top = 14.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.title + (if (list != null) " (${list.size})" else ""), color = EFg, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                    lineHeight = 33.sp, modifier = Modifier.weight(1f).semantics { heading() })
                if (p.kind == "library" && !tv) SortFilterButton(p.id, view) { v -> view = v; LibView.save(p.id, v) }
            }
            if (p.kind == "library") Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f, fill = false)) { FilterChips(view, edge = !tv) { v -> view = v; LibView.save(p.id, v) } }
                if (tv) Box(Modifier.padding(start = 8.dp, bottom = 10.dp)) { SortFilterButton(p.id, view) { v -> view = v; LibView.save(p.id, v) } }
            }
        }
    }
    val grid = list != null && list.isNotEmpty() && p.id != "requests"
    Column(Modifier.fillMaxSize()) {
        TopBar(null, openDrawer, heading = false)
        if (!tv || !grid) Box(Modifier.padding(horizontal = if (tv) 16.dp else 0.dp)) { head() }
        Refreshable(Modifier.fillMaxSize(), belowTopBar = false) { when {
            list == null -> Loading(err)
            list.isEmpty() && p.kind == "library" && view.filtersOn > 0 ->
                Text("Nothing matches these filters.", color = ESub, modifier = Modifier.padding(16.dp))
            list.isEmpty() -> Text("Nothing here.", color = ESub, modifier = Modifier.padding(16.dp))
            p.id == "requests" -> LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 170.dp)) {
                items(list) { r ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(r.label, color = EFg, fontWeight = FontWeight.SemiBold)
                        Text("${r.text}. Asked for on ${r.date}.", color = ESub, fontSize = 14.sp)
                    }
                    HorizontalDivider(color = Color(0xFF2A2A2A))
                }
            }
            else -> {
                val wide = list.all { it.type == "Episode" || it.type == "Video" && it.poster.isEmpty() }
                val az = remember(d, view.sort) { if (p.kind == "library" && view.sort == "title") Az.of(list) else null }
                val gs = W.grid(p)
                val off = if (tv) 1 else 0                        // (a TV: the heading is the grid's first thing)
                val sc = rememberCoroutineScope()
                val up = with(androidx.compose.ui.platform.LocalDensity.current) { 26.dp.roundToPx() }
                val am = androidx.compose.ui.platform.LocalContext.current.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager
                // where a letter was pressed for: its first title gets the remote, or the screen reader
                var to by remember(d) { mutableIntStateOf(-1) }
                var got by remember(d) { mutableIntStateOf(-1) }
                val toFr = remember { androidx.compose.ui.focus.FocusRequester() }
                // a TV: Left from the first column goes to the letters (only then can the remote stop on them)
                var at by remember(d) { mutableIntStateOf(-1) }
                var wasAt by remember(d) { mutableIntStateOf(-1) }              // (the last title it was on: its letter is the one the letters open on)
                var onRail by remember { mutableStateOf(false) }
                val railFr = remember { androidx.compose.ui.focus.FocusRequester() }
                fun jump(c: String, go: Boolean) = sc.launch {
                    val i = az?.first?.get(c) ?: return@launch
                    gs.scrollToItem(i + off, if (tv) -up else 0)
                    if (!go) return@launch
                    if (!tv) Engine.say(az.said(c))
                    if (!tv && am?.isTouchExplorationEnabled != true) return@launch
                    to = i; got = -1
                    repeat(20) { if (got != i) { delay(60); runCatching { toFr.requestFocus() } } }
                }
                val railKey = if (!tv || az == null) Modifier else Modifier.onPreviewKeyEvent { e ->
                    if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown || e.key != androidx.compose.ui.input.key.Key.DirectionLeft || at < 0 ||
                        gs.layoutInfo.visibleItemsInfo.firstOrNull { it.index == at + off }?.column != 0) false
                    else {
                        onRail = true
                        sc.launch { for (k in 0 until 10) { delay(30); if (runCatching { railFr.requestFocus() }.isSuccess && at < 0) break } }
                        true
                    }
                }
                Box(Modifier.fillMaxSize()) {
                    LazyVerticalGrid(
                        GridCells.Adaptive(if (wide) 170.dp else 108.dp), state = gs,
                        modifier = Modifier.padding(start = if (az != null) Az.wide else 0.dp).then(railKey),
                        contentPadding = PaddingValues(start = if (az != null) 8.dp else 16.dp, end = 16.dp, top = 4.dp, bottom = 190.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        if (tv) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { Box(Modifier.onFocusChanged { if (it.hasFocus) at = -1 }) { head() } }
                        itemsIndexed(list) { i, it ->
                            PosterCard(it, Dp.Unspecified, wide, outer = if (az == null) Modifier else
                                Modifier.then(if (i == to) Modifier.focusRequester(toFr) else Modifier)
                                    .onFocusChanged { f -> if (f.hasFocus) { at = i; wasAt = i; if (i == to) got = i } else if (at == i) at = -1 }
                                    .then(if (i == to && !tv) Modifier.focusable() else Modifier))
                        }
                    }
                    if (az != null) {
                        val cur by remember(az) { derivedStateOf {
                            if (tv && wasAt >= 0) return@derivedStateOf az.at(wasAt)
                            val vis = gs.layoutInfo.visibleItemsInfo.filter { it.index >= off }
                            val row = vis.firstOrNull { it.offset.y + it.size.height > it.size.height / 2 }?.row
                            vis.lastOrNull { it.row == row }?.let { az.at(it.index - off) } ?: az.letters.first()
                        } }
                        AzRail(az, cur, Modifier.align(Alignment.TopStart).fillMaxHeight().width(Az.wide), onRail, railFr, { onRail = false }) { c, go -> jump(c, go) }
                    }
                }
            }
        } }
    }
}

/** The letters of a list by title: which there are, where each starts, how many titles it has. */
class Az(val letters: List<String>, val first: Map<String, Int>, private val n: Map<String, Int>) {
    fun said(c: String) = (if (c == "#") "Numbers" else c) + ", " + (n[c] ?: 0).let { "$it title" + (if (it == 1) "" else "s") }
    fun at(i: Int): String = first.entries.lastOrNull { it.value <= i }?.key ?: letters.first()

    companion object {
        /** how wide their column is */
        val wide: Dp get() = if (Look.low) 64.dp else if (Engine.isTv) 50.dp else 34.dp

        fun of(list: List<Item>): Az? {
            if (list.size < 15) return null
            val first = LinkedHashMap<String, Int>(); val n = HashMap<String, Int>()
            list.forEachIndexed { i, it -> val c = it.az; if (c.isNotEmpty()) { first.putIfAbsent(c, i); n[c] = (n[c] ?: 0) + 1 } }
            return if (first.size < 2) null else Az(first.keys.toList(), first, n)
        }
    }
}

/** The letters down the left of Movies and Shows: press one to go to it. A phone: a finger can slide along them; a TV: Left
 *  from the first column goes to them ([open]: the remote may stop on them). Low vision: big ones, that scroll. */
@Composable
private fun AzRail(az: Az, cur: String, modifier: Modifier, open: Boolean, fr: androidx.compose.ui.focus.FocusRequester, left: () -> Unit, go: (String, Boolean) -> Unit) {
    val tv = Engine.isTv
    val dn = androidx.compose.ui.platform.LocalDensity.current
    val curNow by androidx.compose.runtime.rememberUpdatedState(cur)
    var had by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.then(if (tv) Modifier else Modifier.navigationBarsPadding()).padding(top = 4.dp, bottom = with(dn) { W.barH.toDp() } + 6.dp)
            .onFocusChanged { if (it.hasFocus) had = true else if (had) { had = false; left() } }.focusGroup()
    ) {
        // all of them in view when there's the room (a phone), else a list that scrolls
        val one = maxHeight / az.letters.size
        val fit = !tv && !Look.low && one >= 15.dp
        val h = if (fit) minOf(one, 30.dp) else if (Look.low) 56.dp else if (tv) 40.dp else 32.dp
        val ss = androidx.compose.foundation.rememberScrollState()
        if (!fit) LaunchedEffect(cur) {
            val y = with(dn) { h.toPx() } * az.letters.indexOf(cur).coerceAtLeast(0)
            if (!had && (y < ss.value || y + with(dn) { h.toPx() } > ss.value + ss.viewportSize)) ss.animateScrollTo((y - ss.viewportSize / 2).toInt().coerceAtLeast(0))
        }
        var slide by remember { mutableStateOf("") }
        // (small letters close together: each one's place for a finger and for a screen reader is its own, not widened over
        // the ones beside it - a touch on H said G)
        val vc = androidx.compose.ui.platform.LocalViewConfiguration.current
        val own = remember(vc) { object : androidx.compose.ui.platform.ViewConfiguration by vc { override val minimumTouchTargetSize get() = androidx.compose.ui.unit.DpSize.Zero } }
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalViewConfiguration provides own) {
        Column(
            (if (fit) Modifier.pointerInput(az) {
                detectVerticalDragGestures(
                    onDragEnd = { if (slide.isNotEmpty()) Engine.say(az.said(slide)); slide = "" }, onDragCancel = { slide = "" }
                ) { ch, _ ->
                    val c = az.letters[(ch.position.y / size.height * az.letters.size).toInt().coerceIn(0, az.letters.size - 1)]
                    ch.consume()
                    if (c != slide) { slide = c; go(c, false) }
                }
            } else Modifier.verticalScroll(ss)).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            az.letters.forEach { c ->
                val on = c == curNow
                val t = tvPill(on)
                val shape = RoundedCornerShape(if (Look.low) 12.dp else 9.dp)
                Box(
                    Modifier.height(h).fillMaxWidth().padding(horizontal = if (fit) 3.dp else 4.dp, vertical = if (fit) 0.dp else 2.dp)
                        .then(if (tv) Modifier.focusProperties { canFocus = open } else Modifier).then(if (on) Modifier.focusRequester(fr) else Modifier)
                        .focusRing(shape).clip(shape)
                        .background(if (t != null) (if (t.focused || on) t.bg else Color.Transparent) else if (on) (if (Look.low) EMain else Color(0x332DD4BF)) else Color.Transparent)
                        .then(if (Look.low) Modifier.border(Look.line, if (on) EMain else ELine, shape) else Modifier)
                        .pillClick(t) { go(c, true) }
                        .clearAndSetSemantics { contentDescription = az.said(c); role = Role.Button; selected = on; onClick { go(c, true); true } },
                    contentAlignment = Alignment.Center
                ) {
                    // (sized by its place, not by the phone's text size: every letter has to fit)
                    val fs = with(dn) { (if (fit) minOf(h * 0.62f, 14.dp) else if (Look.low) 26.dp else if (tv) 19.dp else 16.dp).toSp() }
                    Text(c, color = if (t != null && (t.focused || on)) t.ink else if (on) (if (Look.low) EInk else EGreen) else if (Look.low) EFg else ESub,
                        fontSize = fs, lineHeight = fs, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
        }
    }
}

@Composable
private fun LibTab(type: String, openDrawer: () -> Unit) {
    val (home, err) = rememberData("/api/play/home")
    val lib = home?.optJSONArray("libraries").objs().firstOrNull { it.s("type") == type }
    val name = if (type == "tvshows") "Shows" else "Movies"
    LaunchedEffect(lib?.s("id")) {
        if (lib != null) {
            if (TvNav.navIn) TvNav.fromMenu = true                 // (a TV: opened from the menu, the remote stays there)
            W.stack[W.stack.lastIndex] = Page("library", lib.s("id"), name)
        }
    }
    Column {
        TopBar(name, openDrawer)
        if (home != null && lib == null) Text("There's no ${name.lowercase()} library.", color = ESub, modifier = Modifier.padding(16.dp)) else Loading(err)
    }
}

// ------------------------------------------------------------------------------------------- a show or a movie
@Composable
private fun Hero(info: Item?, listState: LazyListState?, content: @Composable () -> Unit = {}) {
    val src = (if (info?.type == "Episode") info.thumb.ifEmpty { info.backdrop } else info?.backdrop?.ifEmpty { info.thumb }) ?: ""
    val conf = androidx.compose.ui.platform.LocalConfiguration.current
    Box(Modifier.fillMaxWidth().aspectRatio(if (conf.screenWidthDp > conf.screenHeightDp) 3f else 0.98f)) {
        if (src.isNotEmpty() && Look.posters) AsyncImage(picUrl(src, 1280), null, Img.loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to EBg)))
        Box(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 4.dp)) { content() }
    }
}

@Composable
private fun Logo(info: Item, name: String) {
    var failed by remember(info.logo) { mutableStateOf(info.logo.isEmpty()) }
    if (!failed) AsyncImage(
        picUrl(info.logo, 600), name, Img.loader,
        Modifier.heightIn(max = 110.dp).widthIn(max = 280.dp), contentScale = ContentScale.Fit, alignment = Alignment.CenterStart,
        onError = { failed = true }
    ) else Text(name, color = EFg, fontSize = 34.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaRow(info: Item) {
    val j = info.j
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val style = Modifier.align(Alignment.CenterVertically)
        if (info.score.isNotEmpty()) Row(style, verticalAlignment = Alignment.CenterVertically) {
            Icon(Ic.Star, null, tint = ERed, modifier = Modifier.size(22.dp))
            Text(info.score, color = EFg, fontSize = 17.sp, modifier = Modifier.padding(start = 3.dp))
        }
        @Composable fun t(s: String) { if (s.isNotEmpty()) Text(s, color = EFg, fontSize = 17.sp, modifier = style) }
        t(if (info.type == "Series") info.years else info.year)
        if (info.type == "Movie") t(info.rt)
        if (info.type == "Series") {
            t(j.s("studio"))
            val n = j.i("season_count"); if (n > 0) t("$n Season" + if (n == 1) "" else "s")
        }
        if (info.rating.isNotEmpty()) Text(info.rating, color = EFg, fontSize = 15.sp,
            modifier = style.border(1.dp, EFg, RoundedCornerShape(3.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
        t(info.genres.split(", ").take(2).joinToString(", "))
        if (info.hasAd == false) Text("No audio description", color = EWarn, fontSize = 15.sp, modifier = style)
        else if (info.adPct > 0) t("${info.adPct}% described")
    }
}

@Composable
private fun Overview(text: String) {
    if (text.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(text, color = EFg, fontSize = 17.sp, lineHeight = 24.sp, maxLines = if (open) 60 else 3, overflow = TextOverflow.Clip,
            onTextLayout = { if (!open) over = it.hasVisualOverflow })
        if (!open && over) Text("More", color = ESub, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.BottomEnd).background(Brush.horizontalGradient(0f to Color.Transparent, 0.45f to EBg)).padding(start = 56.dp))
    }
}

/** The menu behind "More": start over, download, ask for AD. */
@Composable
private fun MoreMenu(item: Item, open: Boolean, onClose: () -> Unit, extra: List<Pair<String, () -> Unit>> = emptyList()) {
    var dl by remember { mutableStateOf(false) }
    DropdownMenu(expanded = open, onDismissRequest = onClose) {
        extra.forEach { (l, f) -> DropdownMenuItem(text = { Text(l) }, onClick = { onClose(); f() }) }
        if (item.resume.isNotEmpty()) DropdownMenuItem(text = { Text("Start from the beginning") }, leadingIcon = { Icon(Ic.Restart, null) },
            onClick = { onClose(); Engine.start(item, false) })
        if (item.type == "Episode" || item.type == "Movie") DropdownMenuItem(text = { Text("Download") }, leadingIcon = { Icon(Ic.Download, null) },
            onClick = { onClose(); dl = true })
        if (item.hasAd == false) DropdownMenuItem(
            text = { Text(if (item.requested) "Asked for audio description" else "Ask for audio description") }, leadingIcon = { Icon(Ic.Ear, null) },
            onClick = { onClose(); Engine.askForAd(item) })
    }
    if (dl) DownloadChoices(item) { dl = false }
}

/** Pressed with a tap or the remote's OK; a TV's oval shows where the remote is by its colour, not an outline. */
@Composable
fun Modifier.pillClick(tv: TvPill?, onClick: () -> Unit): Modifier =
    if (tv != null) this.clickable(interactionSource = tv.src, indication = null, onClick = onClick) else this.clickable(onClick = onClick)

/** A button as on the web page: white for the main one, dark with a line round it for the rest. On a TV they're all dark
 *  ovals, white where the remote is (and light grey for a chosen one). */
@Composable
fun WebBtn(text: String, main: Boolean = false, label: String? = null, modifier: Modifier = Modifier, chosen: Boolean = false, tall: Boolean = main, onClick: () -> Unit) {
    val tv = tvPill(chosen)
    val shape = if (tv != null) TvPillShape else RoundedCornerShape(if (Look.low) 14.dp else 12.dp)
    Box(
        modifier.heightIn(min = if (Look.low) 64.dp else if (tall || Engine.isTv) 52.dp else 46.dp).focusRing(shape).clip(shape)
            .background(tv?.bg ?: if (main) EMain else EBtn2)
            .then(if (main && !Look.low && tv == null) Modifier else Modifier.border(Look.line, tv?.line ?: if (main) EMain else ELine, shape))
            .pillClick(tv, onClick).semantics { role = Role.Button; if (label != null) contentDescription = label }
            .padding(horizontal = if (main) 26.dp else if (tv != null) 22.dp else 16.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = tv?.ink ?: if (main) EInk else EFg, fontSize = if (main) 17.sp else 16.sp, maxLines = if (Look.low) 2 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis, fontWeight = if (main) FontWeight.ExtraBold else if (Look.low) FontWeight.Bold else FontWeight.SemiBold) }
}

/** The row of small things to do under a title's Play buttons: a picture and one word each ([ActBtn]), side by side across
 *  the phone. (Very big writing, a TV: one after another, as many to a line as fit; low vision: under each other.) */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActRow(modifier: Modifier = Modifier, content: @Composable (Modifier) -> Unit) {
    val across = !Look.low && !Engine.isTv && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.3f
    if (across) Row(modifier.widthIn(max = 560.dp).fillMaxWidth()) { content(Modifier.weight(1f)) }
    else FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = if (Look.low) 1 else Int.MAX_VALUE) { content(if (Look.low) Modifier.fillMaxWidth() else Modifier) }
}

/** A title's buttons: Play and the like, then the small things to do ([ActRow]) under them. A TV: all in one line (a second
 *  one is low enough to move the page, and the picture with it, as the remote goes down to it). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TitleBtns(plays: @Composable () -> Unit, acts: @Composable (Modifier) -> Unit) {
    val one = Engine.isTv && !Look.low
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = if (Look.low) 1 else Int.MAX_VALUE) {
        plays()
        if (one) acts(Modifier)
    }
    if (!one) ActRow(Modifier.padding(horizontal = if (Look.low) 16.dp else 8.dp), acts)
}

/** One of them. [word] is what's under the picture; [label] is all of it, for screen readers; [long] is low vision's button
 *  (words only, as its other buttons). [on]: it's a favorite, watched, downloaded... - the picture is filled and coloured.
 *  [mark]: something waits there (someone asks to be partners). */
@Composable
fun ActBtn(icon: ImageVector, word: String, label: String, modifier: Modifier = Modifier, on: Boolean = false, mark: Boolean = false, long: String = word, onClick: () -> Unit) {
    if (Look.low) { WebBtn(long, label = label, modifier = modifier, onClick = onClick); return }
    val tv = tvPill()
    @Composable fun pic(size: Dp) = Box {
        Icon(icon, null, tint = if (tv?.focused == true) tv.ink else if (on) EGreen else tv?.ink ?: EFg, modifier = Modifier.size(size))
        if (mark) Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-2).dp).size(11.dp).clip(CircleShape).background(EWarn))
    }
    val said = Modifier.clearAndSetSemantics { contentDescription = label; role = Role.Button; onClick { onClick(); true } }
    if (tv != null) Row(modifier.heightIn(min = 52.dp).clip(TvPillShape).background(tv.bg).border(1.dp, tv.line, TvPillShape).pillClick(tv, onClick).then(said).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically) {
        pic(24.dp)
        Text(word, color = tv.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
    }
    else Column(modifier.heightIn(min = 64.dp).focusRing().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).then(said).padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        pic(28.dp)
        Text(word, color = EFg, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
    }
}

/** A show's, movie's or episode's page, as on the web page: the name, the picture, the buttons, what it's about, the
 *  details and the cast; a show has its seasons as buttons with that season's episodes under them. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun DetailPage(p: Page, openDrawer: () -> Unit) {
    val (d, err) = rememberData("/api/play/info?id=${enc(p.id)}")
    val info = d?.let { Item(it) }
    val ls = W.list(p)
    var dl by remember { mutableStateOf(false) }
    var castOpen by remember { mutableStateOf(false) }
    val seasons = info?.j?.optJSONArray("seasons").objs().map { Item(it) }
    var seasonI by remember(p.id) { mutableIntStateOf(-1) }
    LaunchedEffect(seasons?.size) {
        if (seasons != null && seasons.isNotEmpty() && seasonI < 0) {
            val want = Prefs.str("season_${p.id}")
            seasonI = seasons.indexOfFirst { it.id == want }.takeIf { it >= 0 } ?: seasons.indexOfFirst { !W.isPlayed(it) }.coerceAtLeast(0)
        }
    }
    val season = seasons?.getOrNull(seasonI)
    val (eps, eerr) = rememberData(season?.let { "/api/play/list?kind=episodes&parent=${enc(it.id)}" })
    // full vision on a phone: the bar is at the top of the page and scrolls away with it (scroll back up for it); the
    // picture starts under it, never covered
    val float = !Look.low && !Engine.isTv
    val lift = 0.dp
    // a TV: the picture is the whole screen's background (drawn behind the page and the menu), not faded - kept for the
    // whole page (not only while its top is on the screen: it went away when scrolled far down)
    if (Engine.isTv && !Look.low && Look.posters && info != null) {
        val ep0 = p.extra == "Episode" || info.type == "Episode"
        val bd0 = if (ep0) info.j.s("series_backdrop").ifEmpty { info.thumb } else info.backdrop.ifEmpty { info.j.s("series_backdrop") }
        if (bd0.isNotEmpty()) DisposableEffect(bd0) { TvNav.backdrop = bd0; onDispose { if (TvNav.backdrop == bd0) TvNav.backdrop = "" } }
    }
    Column(Modifier.fillMaxSize()) {
        if (!float) TopBar(null, openDrawer, heading = false)
        Box(Modifier.fillMaxSize()) {
        // a TV: the picture is most of the screen (62% of its height, in this page's own size), from its top; its
        // bottom fades into the page. Moving along the buttons doesn't move the page (TvCalmScroll).
        val tvPicH = if (Engine.isTv) (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp *
            android.content.res.Resources.getSystem().displayMetrics.density / androidx.compose.ui.platform.LocalDensity.current.density * 0.62f).dp else 0.dp
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides
            (if (Engine.isTv) TvCalmScroll else androidx.compose.foundation.gestures.LocalBringIntoViewSpec.current)) {
        LazyColumn(Modifier.fillMaxSize().tvScrollEnds(ls), state = ls, contentPadding = PaddingValues(bottom = 190.dp)) {
            val ep = p.extra == "Episode" || info?.type == "Episode"
            // full vision on a phone with a picture: the picture runs to the top of the screen and the buttons sit on
            // it (no bar); without one, the bar - at the top of the page, scrolling away with it
            val pic0 = info?.let { if (ep) it.thumb.ifEmpty { it.j.s("series_backdrop") } else it.backdrop.ifEmpty { it.j.s("series_backdrop") } } ?: ""
            val onPic = float && pic0.isNotEmpty() && Look.posters
            if (float && !onPic) item { TopBar(null, openDrawer, heading = false, name = false) }
            val head = if (info == null) p.title else if (ep && info.seriesName.isNotEmpty()) "${info.seriesName}, ${info.epTitle()}" else info.name
            // Full vision puts the names on the picture below, so the title line at the top is only for low vision (and while loading).
            if (info == null || Look.low) item {
                Text(head, color = EFg, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 33.sp,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp).semantics { heading() })
            }
            if (info == null) { item { Loading(err) }; return@LazyColumn }
            val j = info.j
            val playable = ep || info.type == "Movie"
            if (Look.low) {
                // an episode: its own picture from the episode (not the show's) - on a TV, the show's (an episode's is
                // usually small, and blurry on a big screen)
                val bd = (if (ep && Engine.isTv) j.s("series_backdrop").ifEmpty { info.thumb }
                    else if (ep) info.thumb.ifEmpty { j.s("series_backdrop") } else info.backdrop.ifEmpty { j.s("series_backdrop") }).ifEmpty { info.thumb }
                if (bd.isNotEmpty() && Look.posters) item {
                    AsyncImage(picUrl(bd, 1280), null, Img.loader, Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(ECard), contentScale = ContentScale.Crop)
                }
                item {
                    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                        if (ep && info.seriesName.isNotEmpty() && info.se >= 0 && info.ep >= 0) Text("Season ${info.se}, episode ${info.ep}", color = EFg, fontSize = 15.sp)
                        val meta = listOf(if (info.type == "Series") info.years else info.year,
                            if (info.type == "Series") j.i("season_count").let { n -> if (n > 0) "$n season" + (if (n == 1) "" else "s") else "" } else info.length,
                            info.rating, if (info.score.isNotEmpty()) "★ ${info.score}" else "").filter { it.isNotEmpty() }.joinToString(" · ")
                        if (meta.isNotEmpty()) Text(meta, color = EFg, fontSize = 15.sp)
                        if (info.resume.isNotEmpty()) Text((if (info.pct > 0) words("${info.pct}% watched · ", info) else "") + "Resumes at ${info.resume}", color = EFg, fontSize = 15.sp)
                    }
                }
            } else item {
                // an episode: its own picture from the episode (not the show's) - on a TV, the show's (an episode's is
                // usually small, and blurry on a big screen)
                val bd = if (ep && Engine.isTv) j.s("series_backdrop").ifEmpty { info.thumb }
                    else if (ep) info.thumb.ifEmpty { j.s("series_backdrop") } else info.backdrop.ifEmpty { j.s("series_backdrop") }
                val big = bd.isNotEmpty() && Look.posters          // the big picture only, no cover on the left
                val tvBig = big && Engine.isTv
                Box(Modifier.fillMaxWidth()) {
                    // (the picture from its top: the top of it is never cut off)
                    Box(Modifier.fillMaxWidth().height(if (tvBig) tvPicH else if (onPic) 470.dp else (if (big) 250.dp else 220.dp) + lift).background(if (tvBig) Color.Transparent else ECard)) {
                        if (bd.isNotEmpty() && Look.posters && !tvBig) {
                            AsyncImage(picUrl(bd, 1920), null, Img.loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                            // Only the very bottom of the picture fades into the page's black (a short fade - the picture
                            // itself stays as it is)
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                                0f to Color(0x000B0D11), 0.74f to Color(0x000B0D11), 0.88f to Color(0x990B0D11), 1f to EBg)))
                        }
                        // (a phone: Back, Search and Play on right on the picture, under the phone's own status bar)
                        if (onPic) Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (W.stack.size > 1) PicButton(Ic.Back, "Back") { W.back() }
                            Spacer(Modifier.weight(1f))
                            PicButton(Ic.Search, "Search") { if (W.stack.last().kind != "search") W.go(Page("search")) }
                            Spacer(Modifier.width(10.dp))
                            PicButton(Ic.Cast, "Play on: " + (Engine.devices.firstOrNull { it.id == Engine.dev }?.name ?: "choose")) { castOpen = true }
                        }
                    }
                    Row((if (tvBig || onPic) Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 2.dp)
                        else Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = (if (big) 130.dp else 80.dp) + lift)), verticalAlignment = Alignment.Bottom) {
                        if (!big) {
                            val pic = if (ep) info.thumb.ifEmpty { info.poster } else info.poster.ifEmpty { info.thumb }
                            Poster(info, pic, if (ep) 600 else 360, Modifier.width(if (ep) 180.dp else 120.dp).aspectRatio(if (ep) 16f / 9f else 2f / 3f), info.name)
                        }
                        Column(Modifier.weight(1f).padding(start = if (big) 0.dp else 14.dp)) {
                            // The show, the season and episode, and the name are one heading for screen readers.
                            // (its logo - the film's or show's own lettering - in place of the name, when it has one)
                            var logoFailed by remember(info.logo) { mutableStateOf(info.logo.isEmpty() || !big || Look.low) }
                            val logoName = if (ep) info.seriesName else info.name
                            // (on the picture - a phone: a soft black shadow, as only its very bottom is darkened)
                            val onPicText = if (onPic) androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, androidx.compose.ui.geometry.Offset(0f, 1f), 10f)) else androidx.compose.ui.text.TextStyle.Default
                            Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
                                if (!logoFailed) AsyncImage(picUrl(info.logo, 600), logoName, Img.loader,
                                    Modifier.heightIn(max = if (Engine.isTv) 130.dp else 96.dp).widthIn(max = if (Engine.isTv) 460.dp else 300.dp).padding(bottom = 6.dp),
                                    contentScale = ContentScale.Fit, alignment = Alignment.CenterStart, onError = { logoFailed = true })
                                if (ep && info.seriesName.isNotEmpty()) {
                                    if (logoFailed) Text(info.seriesName, color = EFg, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 23.sp, style = onPicText)
                                    if (info.se >= 0 && info.ep >= 0) Text("Season ${info.se}, episode ${info.ep}",
                                        color = EFg, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 23.sp, style = onPicText, modifier = Modifier.padding(bottom = 2.dp))
                                }
                                if (ep || logoFailed) Text(info.name, color = EFg, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 28.sp, style = onPicText)
                            }
                            val meta = listOf(if (info.type == "Series") info.years else info.year,
                                if (info.type == "Series") j.i("season_count").let { n -> if (n > 0) "$n season" + (if (n == 1) "" else "s") else "" } else info.length,
                                info.rating, if (info.score.isNotEmpty()) "★ ${info.score}" else "").filter { it.isNotEmpty() }.joinToString(" · ")
                            if (meta.isNotEmpty()) Text(meta, color = ESub, fontSize = 15.sp, lineHeight = 20.sp, style = onPicText, modifier = Modifier.padding(top = 4.dp))
                            if (info.resume.isNotEmpty()) Text((if (info.pct > 0) words("${info.pct}% watched · ", info) else "") + "Resumes at ${info.resume}",
                                color = ESub, fontSize = 15.sp, lineHeight = 20.sp, style = onPicText)
                        }
                    }
                }
            }
            item {
                val sc = rememberCoroutineScope()
                // a TV: coming onto the buttons, the page goes right to its top (the picture and the name show); moving
                // along them, it stays still
                var onBtns by remember { mutableStateOf(false) }
                Column(Modifier.fillMaxWidth().onFocusChanged {
                        if (it.hasFocus && !onBtns && Engine.isTv && (ls.firstVisibleItemIndex > 0 || ls.firstVisibleItemScrollOffset > 0)) sc.launch { ls.animateScrollToItem(0) }
                        onBtns = it.hasFocus
                    }
                    .padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  TitleBtns(plays = {
                    val bm = if (Look.low) Modifier.fillMaxWidth() else Modifier
                    if (playable) {
                        WebBtn(if (info.resume.isNotEmpty()) "Resume from ${info.resume}" else "Play", main = true,
                            label = (if (info.resume.isNotEmpty()) "Resume " else "Play ") + info.label, modifier = bm) { Engine.start(info, info.resume.isNotEmpty()) }
                        WebBtn("Play together", label = "Play ${info.label} together", modifier = bm, tall = true) { Engine.start(info, info.resume.isNotEmpty(), together = true) }
                        if (info.resume.isNotEmpty()) WebBtn("Start over", label = "Start ${info.label} from the beginning", modifier = bm, tall = true) { Engine.start(info, false) }
                    } else {
                        val next = j.optJSONObject("next_up")?.let { Item(it) }
                        if (next != null) WebBtn(
                            (if (next.resume.isNotEmpty()) "Resume " else "Play ") + if (next.se >= 0 && next.ep >= 0) "S${next.se}:E${next.ep}" else next.name,
                            main = true, label = (if (next.resume.isNotEmpty()) "Resume " else "Play ") + next.label, modifier = bm) { Engine.start(next, next.resume.isNotEmpty()) }
                    }
                    if (ep && info.seriesId.isNotEmpty()) WebBtn("Go to ${info.seriesName.ifEmpty { "the show" }}", modifier = bm, tall = true) {
                        W.go(Page("item", info.seriesId, info.seriesName, "Series"))
                    }
                    if (info.hasAd == false) WebBtn(if (info.requested) "Asked for audio description" else "Ask for audio description", modifier = bm, tall = true) { Engine.askForAd(info) }
                  // the rest: a picture and one word each (Play on is the cast button at the top)
                  }, acts = { bm ->
                    if (!ep) ActBtn(if (info.favorite) Ic.HeartFull else Ic.Heart, "Favorite", (if (info.favorite) "Remove ${info.label} from favorites" else "Add ${info.label} to favorites"), bm,
                        on = info.favorite, long = if (info.favorite) "Remove from favorites" else "Add to favorites") { Engine.toggleFavorite(info) }
                    if (playable && !Engine.isTv) {
                        val saved = Offline.forItem(info.id)
                        val w = if (saved.any { it.done }) "Downloaded" else if (saved.isNotEmpty()) "Downloading" else "Download"
                        ActBtn(if (saved.any { it.done }) Ic.DownloadDone else Ic.Download, w, if (saved.isEmpty()) "Download ${info.label}" else "$w. Shows your downloads", bm, on = saved.isNotEmpty()) {
                            if (saved.isNotEmpty()) W.go(Page("downloads")) else dl = true
                        }
                    }
                    val pl = W.isPlayed(info)
                    val mark = words(if (pl) "Mark as not watched" else "Mark as watched", info)
                    ActBtn(if (pl) Ic.SeenFull else Ic.Seen, words("Watched", info), mark, bm, on = pl, long = mark) { W.markPlayed(info, !pl) }
                    // play together partners: the show's (an episode's is its show's) or the film's
                    when {
                        info.type == "Series" -> PartnerButton("series", info.id, info.name, bm)
                        ep && info.seriesId.isNotEmpty() -> PartnerButton("series", info.seriesId, info.seriesName, bm)
                        info.type == "Movie" -> PartnerButton("movie", info.id, info.name, bm)
                    }
                    if (Engine.canDelete(info)) ActBtn(Ic.Trash, "Delete", "Delete ${info.label}…", bm, long = "Delete…") { Engine.deleteStart(info) }
                  })
                  // which sound track and subtitles it will play with
                  if (playable && !info.audioOnly) TrackLine(info.id, j.optJSONObject("tracks"), Modifier.padding(horizontal = 16.dp))
                }
            }
            // (a TV: the tagline and what it's about are one stop for the remote, so it can scroll down to them)
            if (j.s("tagline").isNotEmpty() || info.overview.isNotEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp).tvReadable().padding(horizontal = 6.dp)) {
                    if (j.s("tagline").isNotEmpty()) Text(j.s("tagline"), color = ESub, fontSize = 16.sp, modifier = Modifier.padding(top = 16.dp))
                    if (info.overview.isNotEmpty()) Text(info.overview, color = EFg, fontSize = 17.sp, lineHeight = 25.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                }
            }
            // a show: its seasons as buttons, that season's episodes under them
            if (!seasons.isNullOrEmpty()) {
                item {
                    LazyRow(Modifier.padding(top = 18.dp).tvRow(), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(seasons) { i, se ->
                            Chip(se.name, i == seasonI) { seasonI = i; Prefs.put("season_${p.id}", se.id) }
                        }
                    }
                }
                val list = eps?.itemList()
                when {
                    list == null -> item { Loading(eerr) }
                    list.isEmpty() -> item { Text("No episodes.", color = ESub, modifier = Modifier.padding(16.dp)) }
                    else -> items(list, key = { "ep_" + it.id }) { EpRow(it) }
                }
            }
            // the details, as on the web page
            val facts = listOf("Genres" to info.genres, "Directed by" to j.s("directors"), "Written by" to j.s("writers"),
                "Length" to (if (info.type == "Series") "" else info.length), "Rated" to info.rating, "Studio" to j.s("studio"),
                "Picture" to j.s("video_info"), "Sound" to j.s("audio_info")).filter { it.second.isNotEmpty() }
            if (facts.isNotEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 22.dp).tvReadable().padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Text("Details", color = EFg, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                    facts.forEach { (k, v) ->
                        Column(Modifier.padding(top = 10.dp).semantics(mergeDescendants = true) {}) {
                            Text(k, color = ESub, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(v, color = EFg, fontSize = 17.sp)
                        }
                    }
                }
            }
            val people = j.optJSONArray("people").objs()
            if (people.isNotEmpty()) {
                item { Text("Cast", color = EFg, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 12.dp).semantics { heading() }) }
                item {
                    LazyRow(Modifier.fillMaxWidth().tvRow(), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(people) { pp ->
                            // choosing one: everything they're in (movies and shows, then the episodes they were a guest in)
                            val g = rememberTvGrow()
                            val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                            val open = if (pp.s("id").isEmpty()) (if (g != null) Modifier.focusable(interactionSource = src) else Modifier.tvReadable()).semantics(mergeDescendants = true) {}
                                else Modifier.tvFocusKey("cast|" + pp.s("id")).then(if (g != null) Modifier else Modifier.clip(RoundedCornerShape(14.dp)))
                                .clickable(interactionSource = src, indication = growInd(g), onClickLabel = "see what they're in") { W.go(Page("list", "person", "With " + pp.s("name"), "&parent=" + enc(pp.s("id")))) }
                                .semantics(mergeDescendants = true) { role = Role.Button }
                            Column(Modifier.growCard(g).width(if (Engine.isTv) 108.dp else 96.dp).then(open).padding(vertical = if (Engine.isTv) 8.dp else 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.growPic(g, CircleShape).size(84.dp).clip(CircleShape).background(EBtn2), contentAlignment = Alignment.Center) {
                                    if (pp.s("image").isNotEmpty() && Look.posters) AsyncImage(picUrl(pp.s("image"), 240), null, Img.loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    else Icon(Ic.Person, null, tint = ESub, modifier = Modifier.size(40.dp))
                                }
                                Text(pp.s("name"), color = EFg, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                                    lineHeight = 19.sp, modifier = Modifier.growBelow(g, left = false).padding(top = 8.dp))
                                Text(pp.s("role"), color = ESub, fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.growBelow(g, left = false))
                            }
                        }
                    }
                }
            }
        }
        }
        }
    }
    if (dl && info != null) DownloadChoices(info) { dl = false }
    if (castOpen) PlayOnDialog { castOpen = false }
}

/** A pressed / not pressed button in a row of choices (seasons, filters), as on the web page. */
@Composable
fun Chip(text: String, on: Boolean, radio: Boolean = false, onClick: () -> Unit) {
    val tv = tvPill(on)
    Box(
        Modifier.heightIn(min = if (Look.low) 60.dp else 42.dp).focusRing().clip(RoundedCornerShape(if (Look.low) 14.dp else 21.dp)).background(tv?.bg ?: if (on) EMain else EBtn2)
            .then(if (on && !Look.low && tv == null) Modifier else Modifier.border(Look.line, tv?.line ?: if (on) EMain else ELine, RoundedCornerShape(if (Look.low) 14.dp else 21.dp)))
            .then(if (radio) (if (tv != null) Modifier.selectable(selected = on, interactionSource = tv.src, indication = null, role = Role.RadioButton, onClick = onClick)
                else Modifier.selectable(selected = on, role = Role.RadioButton, onClick = onClick)) else Modifier.pillClick(tv, onClick).semantics { role = Role.Button; selected = on })
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = tv?.ink ?: if (on) EInk else EFg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
}

/** An episode in a show's list, as on the web page: its picture, name, length and what it's about; then Play, Play
 *  together and Start over. The picture and words open its page. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun EpRow(it: Item) {
    // a TV: the remote on an episode or any of its buttons - its picture grows, the words moving out of its way (low vision: a little, from its
    // top left corner, and the row is outlined)
    val g = rememberTvGrow()
    var on by remember { mutableStateOf(false) }
    val grow by androidx.compose.animation.core.animateFloatAsState(if (on && Engine.isTv) 1.08f else 1f, androidx.compose.animation.core.tween(170), label = "grow")
    // (all of the episode comes onto the screen with the remote, not only the button it's on)
    val whole = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    if (g != null) LaunchedEffect(g.on) { if (g.on) { delay(30); runCatching { whole.bringIntoView() } } }
    Column(Modifier.growCard(g).bringIntoViewRequester(whole).fillMaxWidth().padding(horizontal = 16.dp, vertical = if (g != null) 14.dp else 10.dp)) {
        Row(
            Modifier.fillMaxWidth().then(if (g != null) Modifier else Modifier.clip(RoundedCornerShape(12.dp))).onFocusChanged { f -> on = f.hasFocus }.tvFocusKey("ep|" + it.id)
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = growInd(g)) { W.go(Page("item", it.id, it.name, "Episode")) }
                .semantics(mergeDescendants = true) { role = Role.Button },
            verticalAlignment = Alignment.Top
        ) {
            Poster(it, it.thumb, 480, (if (g != null) Modifier.zIndex(1f).growPic(g) else Modifier.zIndex(1f).graphicsLayer { scaleX = grow; scaleY = grow; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) })
                .width(150.dp).aspectRatio(16f / 9f), it.name)
            Column(Modifier.weight(1f).growBeside(g).padding(start = 12.dp, end = if (g != null) 40.dp else 0.dp)) {
                Text(it.epTitle(), color = EFg, fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
                val m = listOf(it.length.ifEmpty { it.rt }, if (it.resume.isNotEmpty()) "resumes at ${it.resume}" else if (W.isPlayed(it)) words("watched", it) else "",
                    if (it.hasAd == false) "without description" else "").filter { x -> x.isNotEmpty() }.joinToString(" · ")
                if (m.isNotEmpty()) Text(m, color = ESub, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
                if (it.overview.isNotEmpty()) Text(it.overview, color = ESub, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 3,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
        }
        FlowRow(Modifier.padding(top = if (g != null) 18.dp else 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WebBtn(if (it.resume.isNotEmpty()) "Resume" else "Play", label = (if (it.resume.isNotEmpty()) "Resume " else "Play ") + it.label) {
                Engine.start(it, it.resume.isNotEmpty())
            }
            WebBtn("Play together", label = "Play ${it.label} together") { Engine.start(it, it.resume.isNotEmpty(), together = true) }
            if (it.resume.isNotEmpty()) WebBtn("Start over", label = "Start ${it.label} from the beginning") { Engine.start(it, false) }
            if (it.hasAd == false) WebBtn(if (it.requested) "Asked for audio description" else "Ask for audio description") { Engine.askForAd(it) }
        }
    }
}

private fun buildLabel(a: String, b: String, grey: Boolean = false) = androidx.compose.ui.text.buildAnnotatedString {
    pushStyle(androidx.compose.ui.text.SpanStyle(color = if (grey) ESub else EFg))
    append(if (grey) a else "$a  "); pop()
    pushStyle(androidx.compose.ui.text.SpanStyle(color = if (grey) EFg else ESub, fontWeight = if (grey) FontWeight.SemiBold else FontWeight.Normal))
    append(b); pop()
}

// ------------------------------------------------------------------------------------------- a season
@Composable
private fun SeasonPage(p: Page, openDrawer: () -> Unit) {
    val (d, err) = rememberData("/api/play/info?id=${enc(p.id)}")
    val (eps, eerr) = rememberData("/api/play/list?kind=episodes&parent=${enc(p.id)}")
    val info = d?.let { Item(it) }
    val list = eps?.itemList()
    val ls = W.list(p)
    val scrolled by remember { derivedStateOf { ls.firstVisibleItemIndex > 0 || ls.firstVisibleItemScrollOffset > 400 } }
    var more by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = ls, contentPadding = PaddingValues(bottom = 170.dp)) {
            item {
                Hero(info, ls) {
                    if (info != null) Column {
                        Logo(info, info.seriesName.ifEmpty { info.name })
                        Text(info.name, color = EFg, fontSize = 24.sp, modifier = Modifier.padding(top = 14.dp))
                    }
                }
            }
            if (info == null) { item { Loading(err) }; return@LazyColumn }
            item {
                val next = list?.firstOrNull { it.resume.isNotEmpty() } ?: list?.firstOrNull { !W.isPlayed(it) } ?: list?.firstOrNull()
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WhitePill(if (next?.resume?.isNotEmpty() == true) "Resume" else "Play", Ic.Play, Modifier.weight(1f).height(56.dp)) {
                        if (next != null) Engine.start(next, next.resume.isNotEmpty())
                    }
                    if (next != null) WhitePill("Play together", null, Modifier.weight(1f).height(56.dp), dark = true, size = 18) {
                        Engine.start(next, next.resume.isNotEmpty(), together = true)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    val pl = W.isPlayed(info)
                    Action("Played", Ic.Check, if (pl) EGreen else EFg) { W.markPlayed(info, !pl) }
                    if (info.seriesId.isNotEmpty()) Action("Show", Ic.Tv) { W.go(Page("item", info.seriesId, info.seriesName, "Series")) }
                    Box {
                        Action("More", Ic.More) { more = true }
                        MoreMenu(info, more, { more = false })
                    }
                }
            }
            when {
                list == null -> item { Loading(eerr) }
                list.isEmpty() -> item { Text("No episodes.", color = ESub, modifier = Modifier.padding(16.dp)) }
                else -> items(list) { EpisodeCard(it) }
            }
        }
        TopBar(if (scrolled) info?.seriesName?.ifEmpty { p.title } ?: p.title else "", openDrawer, solid = scrolled, heading = false, floating = true)
    }
}

@Composable
private fun EpisodeCard(item: Item) {
    var menu by remember { mutableStateOf(false) }
    var dl by remember { mutableStateOf(false) }
    val play = { Engine.start(item, item.resume.isNotEmpty()) }
    val page = { W.go(Page("item", item.id, item.name, "Episode")) }
    val g = rememberTvGrow()
    // the picture plays it; the words open its page (like Emby)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box((if (g != null) Modifier.growCard(g).growPic(g, RoundedCornerShape(6.dp)) else Modifier.tvGrow()).width(150.dp).aspectRatio(16f / 9f)
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = growInd(g), onClick = play)
                .clearAndSetSemantics { contentDescription = "Play " + item.spoken(); role = Role.Button; onClick { play(); true } }) {
                Poster(item, item.thumb, 480, Modifier.fillMaxSize(), round = 6.dp)
                Box(
                    Modifier.align(Alignment.Center).size(46.dp).clip(CircleShape).background(Color(0x55000000))
                        .border(BorderStroke(3.dp, Color.White), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(Ic.Play, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
            }
            Column(Modifier.weight(1f).growBeside(g).clickable(onClick = page).padding(start = 14.dp, top = 4.dp, bottom = 4.dp)
                .semantics(mergeDescendants = true) { contentDescription = "About " + item.spoken(); role = Role.Button }) {
                Text((if (item.ep >= 0) "${item.ep}. " else "") + item.name, color = EFg, fontSize = 18.sp,
                    fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 2.dp)) {
                    if (item.aired.isNotEmpty()) Text(item.aired, color = ESub, fontSize = 15.sp)
                    if (item.rt.isNotEmpty()) Text(item.rt, color = ESub, fontSize = 15.sp)
                    if (Offline.done(item.id, "video") != null || Offline.done(item.id, "audio") != null)
                        Icon(Ic.Download, "Downloaded", tint = EGreen, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = { Engine.start(item, item.resume.isNotEmpty(), together = true) }) {
                Icon(Ic.Group, "Play ${item.label} together", tint = EFg)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Ic.More, "More for ${item.name}", tint = EFg) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    val pl = W.isPlayed(item)
                    if (item.resume.isNotEmpty()) DropdownMenuItem(text = { Text("Start from the beginning") }, leadingIcon = { Icon(Ic.Restart, null) },
                        onClick = { menu = false; Engine.start(item, false) })
                    DropdownMenuItem(text = { Text("Download") }, leadingIcon = { Icon(Ic.Download, null) }, onClick = { menu = false; dl = true })
                    DropdownMenuItem(text = { Text(if (pl) "Mark not played" else "Mark played") }, leadingIcon = { Icon(Ic.Check, null) },
                        onClick = { menu = false; W.markPlayed(item, !pl) })
                    if (item.hasAd == false) DropdownMenuItem(text = { Text(if (item.requested) "Asked for audio description" else "Ask for audio description") },
                        leadingIcon = { Icon(Ic.Ear, null) }, onClick = { menu = false; Engine.askForAd(item) })
                }
            }
        }
        if (item.overview.isNotEmpty()) Text(item.overview, color = ESub, fontSize = 16.sp, lineHeight = 22.sp, maxLines = 3,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp).clickable(onClick = page))
        if (item.hasAd == false) Text("No audio description", color = EWarn, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
    }
    if (dl) DownloadChoices(item) { dl = false }
}

// ------------------------------------------------------------------------------------------- search
@Composable
private fun SearchPage(p: Page, openDrawer: () -> Unit) {
    var q by remember { mutableStateOf(p.id) }
    var asked by remember { mutableStateOf(p.id) }
    LaunchedEffect(q) { delay(450); if (q.trim().length >= 2) asked = q.trim() }
    val (d, err) = rememberData(if (asked.isEmpty()) null else "/api/play/list?kind=search${SearchF.kindEnd()}&q=${enc(asked)}" + SearchF.query())
    val (b, _) = rememberData(if (asked.isEmpty()) null else "/api/play/books/list?kind=books_search&q=${enc(asked)}")
    Column(Modifier.fillMaxSize()) {
        TopBar("Search", openDrawer)
        TextField(
            value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("Shows, movies, episodes, audiobooks") },
            leadingIcon = { Icon(Ic.Search, null) },
            trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = ""; asked = "" }) { Icon(Ic.Close, "Clear") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { asked = q.trim() }),
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(focusedContainerColor = ECard, unfocusedContainerColor = ECard,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Box(Modifier.padding(horizontal = 16.dp)) { SearchFilters(showType = true) }
        if (asked.isEmpty()) return@Column
        val list = d?.itemList()
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 170.dp)) {
            if (list == null) { item { Loading(err) }; return@LazyColumn }
            val books = b?.itemList() ?: emptyList()
            if (list.isEmpty() && books.isEmpty()) item { Text("Nothing found for \"$asked\".", color = ESub, modifier = Modifier.padding(16.dp)) }
            posterRow("Shows", list.filter { it.type == "Series" }, 130.dp)
            posterRow("Movies", list.filter { it.type == "Movie" }, 130.dp)
            posterRow("Episodes", list.filter { it.type == "Episode" }, 260.dp, wide = true)
            posterRow("Audiobooks", books, 150.dp, square = true)
        }
    }
}

// ------------------------------------------------------------------------------------------- downloads
@Composable
private fun DownloadsPage(p: Page, openDrawer: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Downloads", openDrawer)
        val list = Offline.items.toList()
        if (list.isEmpty()) {
            Text("Nothing downloaded yet. Use Download on a movie, an episode's ⋯ menu, or an audiobook - it then plays with no connection at all.",
                color = ESub, modifier = Modifier.padding(16.dp))
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 170.dp)) {
            items(list, key = { it.kind + ":" + it.id }) { s ->
                Column {
                Row(Modifier.fillMaxWidth().clickable(enabled = s.done) { Engine.playDownload(s) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    val book = s.kind == "book"
                    val bookCover = File(s.file, "cover.jpg")
                    Box(Modifier.width(if (book) 70.dp else 124.dp).aspectRatio(if (book) 1f else 16f / 9f).clip(RoundedCornerShape(6.dp)).background(ECard)) {
                        if (book && bookCover.exists()) AsyncImage(bookCover, null, Img.loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else if (!book) AsyncImage(picUrl("/api/play/img/${s.id}/" + (if (s.itemType == "Episode") "Primary" else "Backdrop"), 480), null, Img.loader,
                            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(s.title, color = EFg, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(s.kindText(), color = ESub, fontSize = 13.sp)
                        Offline.detail(s).forEachIndexed { i, line ->
                            Text(line, color = if (s.state == "failed") Color(0xFFFF8A80) else if (i == 0) EFg else ESub, fontSize = 13.sp)
                        }
                        if (s.state == "preparing" || s.state == "downloading")
                            LinearProgressIndicator(progress = { s.progress / 100f }, color = EGreen, trackColor = ECard,
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                    }
                    if (s.done) IconButton(onClick = { Engine.playDownload(s) }) { Icon(Ic.Play, "Play ${s.title}", tint = EFg) }
                    IconButton(onClick = { Offline.remove(s) }) {
                        Icon(if (s.done) Ic.Close else Ic.Stop, (if (s.done) "Remove the download of " else "Stop downloading ") + s.title, tint = ESub)
                    }
                }
                DownloadLive(s, ESub, Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------- audiobooks
/** Books, as on the web page: All books, Continue listening, Series and Authors as chips; covers in a grid. A series'
 *  or an author's page (p.id = its id, p.extra = books_inseries / books_byauthor) lists their books. */
@Composable
private fun BooksPage(p: Page, openDrawer: () -> Unit) {
    var kind by remember { mutableStateOf(Prefs.str("books_chip", "books_all")) }
    val sub = p.id.isNotEmpty()
    val path = if (sub) "/api/play/books/list?kind=${enc(p.extra)}&parent=${enc(p.id)}" else "/api/play/books/list?kind=${enc(kind)}"
    val (d, err) = rememberData(path)
    val list = d?.itemList()
    Column(Modifier.fillMaxSize()) {
        TopBar(null, openDrawer, heading = false)
        Text((if (sub) p.title else "Audiobooks") + (if (list != null) " (${list.size})" else ""), color = EFg, fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold, lineHeight = 33.sp,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp).semantics { heading() })
        // an opened series or author: Delete (the whole of it) is here, not on the lists
        if (sub && (p.extra == "books_inseries" || p.extra == "books_byauthor")) {
            val g = remember(p) { Item(JSONObject().put("type", if (p.extra == "books_inseries") "BookSeries" else "BookAuthor").put("id", p.id).put("name", p.title)) }
            if (Engine.canDelete(g)) Row(Modifier.padding(start = 16.dp, bottom = 10.dp)) { WebBtn("Delete…", label = "Delete ${p.title}…") { Engine.deleteStart(g) } }
        }
        if (!sub) LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
            listOf("books_all" to "All books", "books_continue" to "Continue listening", "books_series" to "Series", "books_authors" to "Authors").forEach { (k, l) ->
                item { Chip(l, kind == k) { kind = k; Prefs.put("books_chip", k) } }
            }
        }
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp), state = W.grid(Page("books", kind)),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 190.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            when {
                list == null -> item(span = { GridItemSpan(maxLineSpan) }) { Loading(err) }
                list.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) { Text("Nothing here.", color = ESub) }
                else -> items(list) { b ->
                    if (b.type == "BookSeries" || b.type == "BookAuthor") Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ECard).border(1.dp, ELine, RoundedCornerShape(16.dp))
                            .clickable { W.go(Page("books", b.id, b.label, if (b.type == "BookSeries") "books_inseries" else "books_byauthor")) }
                            .semantics(mergeDescendants = true) { role = Role.Button }.padding(16.dp)
                    ) {
                        Text(b.label, color = EFg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        if (b.count > 0) Text("${b.count} " + if (b.count == 1) "book" else "books", color = ESub, fontSize = 14.sp)
                    } else PosterCard(b, Dp.Unspecified, square = true, sub = if (b.pct > 0) "${b.pct}% done" else b.author)
                }
            }
        }
    }
}

@Composable
private fun BookPage(p: Page, openDrawer: () -> Unit) {
    // (a link with bad data: back where it was, instead of closing the app)
    val item = remember(p) { try { Item(JSONObject(p.extra)).takeIf { it.id.isNotEmpty() } } catch (e: Exception) { null } }
    if (item == null) { LaunchedEffect(p) { W.back() }; return }
    val (bd, _) = rememberData(if (Engine.offline) null else "/api/play/books/book?id=${enc(item.id)}")
    val chapters = bd?.optJSONArray("chapters").objs()
    val ls = W.list(p)
    var more by remember { mutableStateOf(false) }
    var bmOpen by remember { mutableStateOf(false) }
    val series = bd?.s("series")?.ifEmpty { null } ?: item.series
    val pos = bd?.d("position") ?: 0.0
    val finished = bd?.b("finished") ?: item.finished
    val resume = !finished && (pos > 5 || item.resume.isNotEmpty())
    val title = bd?.s("title")?.ifEmpty { null } ?: item.label
    Column(Modifier.fillMaxSize()) {
        TopBar(null, openDrawer, heading = false)
        LazyColumn(Modifier.fillMaxSize().tvScrollEnds(ls), state = ls, contentPadding = PaddingValues(bottom = 190.dp)) {
            item {
                Text(title, color = EFg, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 33.sp,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp).semantics { heading() })
            }
            item {
                // as on the web page: the cover beside who wrote it, who reads it, how long, and how far she got
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.Bottom) {
                    val off = Offline.done(item.id, "book")
                    val local = off?.let { File(it.file, "cover.jpg") }?.takeIf { it.exists() }
                    Box(Modifier.size(150.dp).clip(RoundedCornerShape(12.dp)).background(ECard)) {
                        AsyncImage(local ?: picUrl(item.poster.ifEmpty { "/api/play/books/cover/${item.id}" }, 480), null, Img.loader,
                            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        val author = bd?.s("author")?.ifEmpty { null } ?: item.author
                        val narrator = bd?.s("narrator")?.ifEmpty { null } ?: item.narrator
                        val dur = bd?.d("duration") ?: 0.0
                        val meta = listOf(if (author.isNotEmpty()) "By $author" else "", if (narrator.isNotEmpty()) "Read by $narrator" else "",
                            if (dur > 0) clock(dur) else item.length, series).filter { it.isNotEmpty() }.joinToString(" · ")
                        Text(meta, color = ESub, fontSize = 15.sp, lineHeight = 21.sp)
                        val pctDone = if (pos > 5 && dur > 0) (pos * 100 / dur).toInt() else item.pct
                        if (finished) Text("Finished", color = ESub, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                        else if (resume) Text((if (pctDone > 0) "$pctDone% done · " else "") + "Resumes at " + (if (pos > 5) clock(pos) else item.resume),
                            color = ESub, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            item {
                val sc = rememberCoroutineScope()
                @OptIn(ExperimentalLayoutApi::class)
                Column(Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus && Engine.isTv) sc.launch { ls.animateScrollToItem(0) } }
                    .padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  TitleBtns(plays = {
                    WebBtn(if (resume) "Resume" else "Play", main = true, label = (if (resume) "Resume " else "Play ") + title) { Engine.bookPlay(item, true, null) }
                    WebBtn("Play together", label = "Play $title together", tall = true) { Engine.bookPlay(item, true, null, together = true) }
                    if (resume || finished) WebBtn("Start over", label = "Start $title from the beginning", tall = true) { Engine.bookPlay(item, false, 0.0) }
                  }, acts = { bm ->
                    val saved = Offline.find(item.id, "book")
                    val w = if (saved?.done == true) "Downloaded" else if (saved != null) "Downloading" else "Download"
                    ActBtn(if (saved?.done == true) Ic.DownloadDone else Ic.Download, w, if (saved == null) "Download $title" else "$w. Shows your downloads", bm, on = saved != null) {
                        if (saved != null) W.go(Page("downloads")) else Offline.downloadBook(item)
                    }
                    ActBtn(Ic.BookmarkLine, "Bookmarks", "Bookmarks", bm) { bmOpen = true }
                    PartnerButton("book", item.id, title, bm)
                    if (Engine.canDelete(item)) ActBtn(Ic.Trash, "Delete", "Delete $title…", bm, long = "Delete…") { Engine.deleteStart(item) }
                  })
                }
            }
            item { Box(Modifier.padding(top = 8.dp)) { Overview(bd?.s("description") ?: "") } }
            item {
                val about = listOf("Author" to (bd?.s("author") ?: item.author), "Read by" to (bd?.s("narrator") ?: item.narrator),
                    "Series" to series, "Genres" to (bd?.s("genres") ?: ""), "Published" to (bd?.s("year") ?: "")).filter { it.second.isNotEmpty() }
                if (about.isNotEmpty()) Column(Modifier.padding(horizontal = 10.dp).tvReadable().padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Text("About", color = EFg, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                    about.forEach { (k, v) ->
                        Text(k, color = EFg, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                        Text(v, color = ESub, fontSize = 16.sp)
                    }
                }
            }
            if (chapters.isNotEmpty()) {
                item { RowTitle("Chapters") }
                itemsIndexed(chapters) { i, c ->
                    Row(Modifier.fillMaxWidth().clickable { Engine.bookPlay(item, false, c.d("start")) }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(if (c.has("num")) (if (c.isNull("num")) "" else c.optInt("num").toString()) else "${i + 1}", color = ESub, fontSize = 15.sp, modifier = Modifier.width(34.dp))
                        Text(c.s("title"), color = EFg, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(clock(c.d("start")), color = ESub, fontSize = 14.sp)
                    }
                    HorizontalDivider(color = ELine, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
    if (bmOpen) BookmarkSheet(item.id, bd?.s("title")?.ifEmpty { null } ?: item.label) { bmOpen = false }
}

// ------------------------------------------------------------------------------------------- settings
// ------------------------------------------------------------------------------------------- how she sees the screen
private val SIGHTS = listOf(
    listOf("none", "No vision", "I use a screen reader and don't look at the screen.", "Audio-only layout", "Short lists in reading order", "Everything spoken, nothing to look at"),
    listOf("low", "Low vision", "I can see the screen, but it needs to be big and clear.", "Large text and buttons", "High contrast, light or dark", "Fewer things on each line"),
    listOf("full", "Full vision", "I see the screen fine.", "Posters and rows", "Like other media apps", "Still works with a screen reader")
)
fun sightName(v: String) = SIGHTS.firstOrNull { it[0] == v }?.get(1) ?: "No vision"
fun sightSaid(v: String) = sightName(v) + when (v) {
    "none" -> ": the audio-only layout."
    "low" -> ": big text and high contrast. A minus, A plus and Screen are at the top."
    else -> ": the poster layout."
}

/** No vision, low vision, full vision: one press chooses (as on the web page). */
@Composable
fun SightChoices(cur: String, first: Modifier = Modifier, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.selectableGroup()) {
        SIGHTS.forEachIndexed { i, x ->
            val on = x[0] == cur
            Row(
                Modifier.fillMaxWidth().then(if (i == 0) first else Modifier).focusRing(RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(EBtn2)
                    .border(if (on) Look.line + 2.dp else maxOf(Look.line, 1.dp), if (on) EGreen else ELine, RoundedCornerShape(18.dp))
                    .selectable(selected = on, role = Role.RadioButton) { onPick(x[0]) }
                    .padding(18.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(Modifier.padding(top = 3.dp).size(24.dp).clip(CircleShape).border(2.dp, if (on) EGreen else ESub, CircleShape), contentAlignment = Alignment.Center) {
                    if (on) Box(Modifier.size(12.dp).clip(CircleShape).background(EGreen))
                }
                Column(Modifier.padding(start = 14.dp)) {
                    Text(x[1], color = EFg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(x[2], color = EFg, fontSize = 16.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 2.dp))
                    x.drop(3).forEach { b -> Text("· $b", color = ESub, fontSize = 15.sp, lineHeight = 21.sp) }
                }
            }
        }
    }
}

@Composable
private fun SightGroup(t: String) = Text(t, color = EFg, fontSize = 20.sp, fontWeight = FontWeight.Bold,
    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 8.dp).semantics { heading() })

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SightPicks(opts: List<Pair<String, String>>, cur: String, onPick: (String, String) -> Unit) {
    FlowRow(Modifier.padding(horizontal = 16.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        opts.forEach { (k, l) -> Chip(l, cur == k, radio = true) { if (cur != k) onPick(k, l) } }
    }
}

/** Asked once, at the first sign-in (as on the web page); kept on the PC, so it's the same everywhere she signs in. */
@Composable
fun SightScreen() {
    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { if (Engine.isTv) { kotlinx.coroutines.delay(300); try { fr.requestFocus() } catch (e: Exception) { } } }   // the remote starts on the first choice
    Surface(Modifier.fillMaxSize(), color = EBg) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("How do you see the screen?", color = EFg, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 33.sp,
                modifier = Modifier.padding(top = 12.dp).semantics { heading() })
            Text("Press the one that fits you. Everything works with TalkBack either way. You can change this any time under You.",
                color = ESub, fontSize = 16.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 8.dp, bottom = 18.dp))
            SightChoices(if (Engine.sightChosen) Engine.sight else "", Modifier.focusRequester(fr)) { v -> Engine.sightSave(mapOf("sight" to v), sightSaid(v)) }
        }
    }
}

/** You (settings), as on the web page: who's signed in, then a card for each part; each opens its own page. */
@Composable
private fun SettingsPage(p: Page, openDrawer: () -> Unit) {
    var castOpen by remember { mutableStateOf(false) }
    var qOpen by remember { mutableStateOf(false) }
    var aqOpen by remember { mutableStateOf(false) }
    var dOpen by remember { mutableStateOf(false) }
    var tvdOpen by remember { mutableStateOf(false) }
    var adOpen by remember { mutableStateOf(false) }
    var tgaOpen by remember { mutableStateOf(false) }
    var langOpen by remember { mutableStateOf(false) }
    val name = Engine.me?.s("name") ?: ""
    val dev = Engine.devices.firstOrNull { it.id == Engine.dev }?.name ?: "Choose"
    @Composable fun card(title: String, sub: String, icon: ImageVector, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).tvFocusKey("set|$title").clip(RoundedCornerShape(16.dp)).background(ECard)
                .border(1.dp, ELine, RoundedCornerShape(16.dp)).clickable(onClick = onClick)
                .semantics(mergeDescendants = true) { role = Role.Button }.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(EGreen), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = EInk, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(title, color = EFg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (sub.isNotEmpty()) Text(sub, color = ESub, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Ic.Chevron, null, tint = ESub)
        }
    }
    @Composable fun row(title: String, sub: String, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).clip(RoundedCornerShape(16.dp)).background(ECard)
                .border(1.dp, ELine, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, color = EFg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (sub.isNotEmpty()) Text(sub, color = ESub, fontSize = 14.sp)
            }
            trailing?.invoke()
        }
    }
    // one TalkBack stop: its name, what it does, on or off (was the words, then a separate unnamed "Off, switch")
    @Composable fun switchRow(title: String, sub: String, key: String, def: String, onVal: String) {
        var on by remember { mutableStateOf(Prefs.str(key, def) == onVal) }
        val off = if (onVal == "1" && def == "1") "0" else ""
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).clip(RoundedCornerShape(16.dp)).background(ECard)
                .border(1.dp, ELine, RoundedCornerShape(16.dp))
                .toggleable(value = on, role = Role.Switch) { on = it; Prefs.put(key, if (it) onVal else off) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, color = EFg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (sub.isNotEmpty()) Text(sub, color = ESub, fontSize = 14.sp)
            }
            Switch(checked = on, onCheckedChange = null)
        }
    }
    val section = p.id
    val head = when (section) {
        "account" -> "Account"; "playback" -> "Playback"; "downloads" -> "Downloads"; "ad" -> "Audio description"; "app" -> "This app"
        "sight" -> "How you see the screen"; else -> "Settings"
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(head, openDrawer, heading = !Look.low)
        LazyColumn(state = W.list(p), contentPadding = PaddingValues(top = 6.dp, bottom = 190.dp)) {
            if (Look.low) item {         // low vision: the page's name scrolls with it (as on the web page)
                Text(head, color = EFg, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 33.sp,
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp).semantics { heading() })
            }
            when (section) {
                "sight" -> {
                    item { Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { SightChoices(Engine.sight) { v -> if (v != Engine.sight) Engine.sightSave(mapOf("sight" to v), sightSaid(v)) } } }
                    if (Engine.isTv) {
                        item { SightGroup("Size on this TV") }
                        item { SightPicks(TvSize.opts, TvSize.v) { k, l -> TvSize.set(k); Engine.say("Size on this TV: ${l.lowercase()}.") } }
                    }
                    if (Look.low) {
                        item { SightGroup("Text size") }
                        item {
                            SightPicks(listOf("normal" to "Normal", "large" to "Large", "larger" to "Larger", "largest" to "Largest"), Engine.sOpt("size")) { k, l ->
                                Engine.sightSave(mapOf("size" to k), "Text size: ${l.lowercase()}.")
                            }
                        }
                        item { SightGroup("Screen") }
                        item {
                            SightPicks(listOf("dark" to "Dark", "light" to "Light", "yellow" to "Yellow on black"), Engine.sOpt("screen")) { k, l ->
                                Engine.sightSave(mapOf("screen" to k), "Screen: ${l.lowercase()}.")
                            }
                        }
                        item { SightGroup("More") }
                        listOfNotNull(("video" to "Show the video when playing").takeIf { Engine.role == "watch" }, "focus" to "Extra-thick outline on what is selected",
                            "still" to "Turn off moving animations", "posters" to "Show posters and covers").forEach { (k, l) ->
                            item {
                                val on = Engine.sOn(k)
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).focusRing(RoundedCornerShape(16.dp))
                                        .clip(RoundedCornerShape(16.dp)).background(ECard).border(Look.line, ELine, RoundedCornerShape(16.dp))
                                        .toggleable(value = on, role = Role.Switch) { Engine.sightSave(mapOf(k to if (it) "1" else "0"), "$l: ${if (it) "on" else "off"}.") }
                                        .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(l, color = EFg, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(end = 12.dp))
                                    Switch(checked = on, onCheckedChange = null)
                                }
                            }
                        }
                    }
                }
                "account" -> {
                    item { row("Signed in as $name", if (Api.atHome) "At home, straight to the PC" else "Through ${Api.base().removePrefix("http://").removePrefix("https://")}") {} }
                    item { row("Change the PC address", "") { Engine.screen = "server" } }
                    item { Box(Modifier.padding(16.dp)) { WebBtn("Sign out") { Engine.signOut() } } }
                }
                "playback" -> {
                    if (Engine.isTv) item { row("Sound delay (playing together)", Engine.tvDelayLabel() + " - for a surround system that's heard late") { tvdOpen = true } }
                    else item { row("Headphone delay (playing together)", Engine.delays.firstOrNull { it.first == Engine.headphoneDelay }?.second ?: Engine.headphoneDelay) { dOpen = true } }
                    if (!Engine.audioOnly) item { row("Video quality", Engine.qualityLabel()) { qOpen = true } }
                    item { row("Audio quality away from home", Engine.audioQualityLabel() + " - books and audio description; at home always the original") { aqOpen = true } }
                    item { switchRow("Skip openings by themselves", "A show's opening theme is skipped without pressing Skip intro (for shows whose openings are known). Not while playing together: there, Skip intro skips it for everyone.", "intro_auto", "", "1") }
                    item { row("Who can control playing together", if (Engine.tgAllowList.isEmpty()) "Only you, when you start it" else "You, and always: " + Engine.tgAllowList.joinToString(", ")) { tgaOpen = true } }
                }
                "downloads" -> {
                    item { row("What's on this phone", "Downloaded episodes, movies and books") { W.go(Page("downloads")) } }
                    item { switchRow("Remove downloads once finished", "A downloaded episode, movie or book is deleted from the phone when it has played to the end.", "dl_remove_done", "", "1") }
                    item { switchRow("Download on Wi-Fi only", "Downloads wait while the phone is on mobile data, and carry on on Wi-Fi.", "dl_wifi_only", "1", "1") }
                    item { switchRow("Download the next episode on Wi-Fi", "When a downloaded episode ends, the next one is downloaded (on Wi-Fi only).", "dl_next_wifi", "", "1") }
                }
                "ad" -> {
                    item { row("Shows and movies start with", Engine.startAdLabel()) { adOpen = true } }
                    item { row("Sound language", Engine.soundLangLabel() + " - kept for you, the same in every app") { langOpen = true } }
                    item { row("Without audio description", "Shows and movies that have none yet") { W.go(Page("list", "noad", "Without audio description")) } }
                    item { row("Requests for audio description", "What's been asked for") { W.go(Page("list", "requests", "Requests for audio description")) } }
                }
                "app" -> {
                    item {
                        row("Version ${Update.mine}", Update.message.ifEmpty { if (Update.available.isNotEmpty()) "Version ${Update.available} is ready" else "Check for a new version" }) {
                            Engine.scope.launch { Update.check(now = true) }
                        }
                    }
                    item { UpdateCard() }
                }
                else -> {
                    item {
                        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(56.dp).clip(CircleShape).background(EGreen), contentAlignment = Alignment.Center) {
                                Text(name.take(1).uppercase(), color = EInk, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(Modifier.padding(start = 14.dp)) {
                                Text(name, color = EFg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text("Signed in", color = ESub, fontSize = 15.sp)
                            }
                        }
                    }
                    item { card("Account", "Signed in as $name", Ic.Person) { W.go(Page("settings", "account")) } }
                    item { card(if (Engine.isTv) "Screen and size" else "How you see the screen", sightName(Engine.sight) + (if (Look.low) " · " + Engine.sOpt("size").replaceFirstChar { it.uppercase() } + " text · " +
                        (SCREENS.firstOrNull { it.first == Engine.sOpt("screen") }?.second ?: "Dark") else "") +
                        (if (Engine.isTv) " · ${(TvSize.opts.firstOrNull { it.first == TvSize.v }?.second ?: "Medium")} on this TV" else ""), Ic.Eye) { W.go(Page("settings", "sight")) } }
                    item { card("Playback", if (Engine.audioOnly) "Audio quality away from home, playing together" else "Video quality ${Engine.qualityLabel()}", Ic.Play) { W.go(Page("settings", "playback")) } }
                    if (!Engine.isTv) item { card("Play on", dev, Ic.Cast) { castOpen = true } }
                    if (Engine.isTv) item { PlayFromPhoneCard() }
                    if (Engine.devHelp.isNotEmpty()) item { Text(Engine.devHelp, color = ESub, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)) }
                    item { card("Downloads", "What's on this phone, and how it downloads", Ic.Download) { W.go(Page("settings", "downloads")) } }
                    item { card("Favorites", "Shows and movies you marked", Ic.HeartFull) { W.go(Page("favorites")) } }
                    item { card("History", "What you played, day by day", Ic.Restart) { W.go(Page("history")) } }
                    item { card("Stats", "Your week, month or year: books, films and TV", Ic.Chart) { W.go(Page("stats")) } }
                    if (!Engine.audioOnly) item { card("Audio description", (if (Engine.startAd()) "Start with audio description" else "Start with the usual sound track") +
                        (if (Engine.soundLang().isNotEmpty()) ", in " + Engine.soundLangLabel() else "") + " · requests", Ic.Ear) { W.go(Page("settings", "ad")) } }
                    // whoever runs the server: its own settings page, inside the app
                    if (ServerSettings.allowed) item { card("Server settings", "AD files, the queue, people and the server's settings", Ic.Settings) { ServerSettings.open = true } }
                    // an admin of the PC app: its status and queue, as the app's own screens
                    if (Admin.allowed) item { card("Admin", "The PC app: status, queue, library, waiting lists, issues, history, worker PCs", Ic.Settings) { Admin.show() } }
                    item { card("This app", "Version ${Update.mine}" + if (Update.available.isNotEmpty()) " · ${Update.available} is ready" else "", Ic.Info) { W.go(Page("settings", "app")) } }
                    item { Box(Modifier.padding(16.dp)) { WebBtn("Sign out") { Engine.signOut() } } }
                }
            }
        }
    }
    if (castOpen) PlayOnDialog { castOpen = false }
    if (qOpen) ChoiceDialog("Video quality", Engine.qualities, Engine.quality, { Engine.chooseQuality(it) }, { qOpen = false })
    if (aqOpen) ChoiceDialog("Audio quality away from home", Engine.audioQualities, Engine.audioQuality, { Engine.chooseAudioQuality(it) }, { aqOpen = false })
    if (dOpen) ChoiceDialog("Headphone delay (playing together)", Engine.delays, Engine.headphoneDelay, { Engine.chooseDelay(it) }, { dOpen = false })
    if (tvdOpen) ChoiceDialog("This TV's sound delay (playing together)", Engine.tvDelays, Engine.tvDelayNow, { Engine.chooseTvDelay(it) }, { tvdOpen = false })
    if (tgaOpen) TgAllowDialog { tgaOpen = false }
    if (adOpen) ChoiceDialog("Shows and movies start with", listOf("1" to "Audio description, when it has it", "0" to "The usual sound track"),
        if (Engine.startAd()) "1" else "0", { Engine.chooseStartAd(it == "1") }, { adOpen = false })
    if (langOpen) ChoiceDialog("Sound language", Engine.soundLangs(), Engine.soundLang().ifEmpty { "-" }, { Engine.chooseSoundLang(it) }, { langOpen = false })
}

/** On a TV: whether a phone can send things to it and it opens by itself ("Display over other apps"). */
@Composable
private fun PlayFromPhoneCard() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var ok by remember { mutableStateOf(TvLink.canOpen(ctx)) }
    var help by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { delay(2000); ok = TvLink.canOpen(ctx) } }     // (back from Android's settings)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).tvFocusKey("set|phone").clip(RoundedCornerShape(16.dp)).background(ECard)
            .border(1.dp, ELine, RoundedCornerShape(16.dp)).clickable {
                if (ok) return@clickable
                val i = android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:${ctx.packageName}"))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                try { ctx.startActivity(i) } catch (e: Exception) { help = true }
            }.semantics(mergeDescendants = true) { role = Role.Button }.padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text("Play from a phone", color = EFg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(
            if (ok) "Ready: choose ${TvLink.name(ctx)} – AD Player under Play on, on a phone - the app opens here by itself."
            else "To open by itself when a phone sends something, the AD Player needs \"Display over other apps\". Press to turn it on.",
            color = ESub, fontSize = 14.sp
        )
        if (help && !ok) Text(
            "This TV has no screen for it. From a computer on the same network, with the TV's developer options on, run: " +
                "adb shell appops set ${ctx.packageName} SYSTEM_ALERT_WINDOW allow",
            color = ESub, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun NowPlayingPage(p: Page, openDrawer: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Now playing", openDrawer)
        val playing by remember { derivedStateOf { Engine.status().playing } }
        LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 170.dp)) {
            item {
                val b = Engine.bk
                if (b != null) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Poster(null, "/api/play/books/cover/${b.id}", 480, Modifier.size(260.dp).padding(bottom = 12.dp))
                }
            }
            item { if (playing) NowPlaying() else Text("Nothing is playing.", color = ESub) }
        }
    }
}


// ------------------------------------------------------------------------------------------- history and stats
/** What you played, a day at a time (newest first): each title once with its time that day; tap it for its sittings
 *  (when, how long, on which device, who with). */
@Composable
private fun HistoryPage(openDrawer: () -> Unit) {
    var days by remember { mutableStateOf(listOf<JSONObject>()) }
    var before by remember { mutableStateOf("") }
    var more by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var open by remember { mutableStateOf(setOf<String>()) }
    val sc = rememberCoroutineScope()
    fun load(fresh: Boolean) {
        sc.launch {
            loading = true
            try {
                val d = Api.get("/api/play/history?days=14" + if (!fresh && before.isNotEmpty()) "&before=$before" else "")
                val l = d.optJSONArray("days").objs()
                days = if (fresh) l else days + l
                before = d.s("before"); more = d.b("more"); err = d.err()
            } catch (e: Exception) { err = "Couldn't get the history." }
            loading = false
        }
    }
    LaunchedEffect(Unit) { load(true) }
    Column(Modifier.fillMaxSize()) {
        TopBar("History", openDrawer)
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 170.dp)) {
            if (err.isNotEmpty()) item { Text(err, color = ESub) }
            if (loading && days.isEmpty()) item { Text("Loading…", color = ESub) }
            if (!loading && days.isEmpty() && err.isEmpty()) item { Text("Nothing played yet.", color = ESub) }
            days.forEach { day ->
                item(key = "d" + day.s("day")) {
                    Text(day.s("label") + (if (day.s("total").isNotEmpty()) " - " + day.s("total") else ""), color = EFg, fontSize = 20.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp).semantics { heading() })
                }
                day.optJSONArray("items").objs().forEachIndexed { i, it ->
                    val k = day.s("day") + ":" + i
                    item(key = k) {
                        val isOpen = k in open
                        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(ECard)
                            .then(if (Look.low) Modifier.border(Look.line, ELine, RoundedCornerShape(12.dp)) else Modifier)
                            .clickable(onClickLabel = if (isOpen) "hide when" else "show when") { open = if (isOpen) open - k else open + k }
                            .semantics { stateDescription = if (isOpen) "Open" else "" }
                            .padding(14.dp)) {
                            Text(it.s("title"), color = EFg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(it.s("what") + ": " + it.s("line"), color = ESub, fontSize = 15.sp)
                            if (isOpen) it.optJSONArray("sessions").objs().forEach { x ->
                                Text(x.s("text"), color = EFg, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
            if (more) item { Box(Modifier.padding(vertical = 12.dp)) { WebBtn(if (loading) "Loading…" else "Earlier days") { if (!loading) load(false) } } }
        }
    }
}

/** A week, a month or a year (and the ones before): the time played with a chart, books, films and TV with the most
 *  played, played together, and highlights. */
@Composable
private fun StatsPage(openDrawer: () -> Unit) {
    var range by remember { mutableStateOf("month") }
    var at by remember { mutableStateOf("") }
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf("") }
    LaunchedEffect(range, at) {
        err = ""
        try { val r = Api.get("/api/play/stats?range=$range" + if (at.isNotEmpty()) "&at=$at" else ""); d = r; err = r.err() }
        catch (e: Exception) { err = "Couldn't get the stats." }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Stats", openDrawer)
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 170.dp)) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("week" to "Week", "month" to "Month", "year" to "Year").forEach { (k, l) ->
                        WebBtn(l, main = range == k, chosen = range == k, label = l + if (range == k) ", chosen" else "") { range = k; at = "" }
                    }
                }
            }
            val x = d
            if (err.isNotEmpty()) item { Text(err, color = ESub, modifier = Modifier.padding(top = 12.dp)) }
            if (x == null) { if (err.isEmpty()) item { Text("Loading…", color = ESub, modifier = Modifier.padding(top = 12.dp)) }; return@LazyColumn }
            item {
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WebBtn("‹ Before", label = "Before") { at = x.s("prev") }
                    if (x.s("next").isNotEmpty()) WebBtn("After ›", label = "After") { at = x.s("next") }
                }
                Text(x.s("label") + " - " + x.s("total") + " played", color = EFg, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 14.dp).semantics { heading() })
            }
            item { StatsChart(x.optJSONArray("chart").objs(), range) }
            listOf("books" to "Books", "films" to "Films", "tv" to "TV shows").forEach { (k, name) ->
                val y = x.optJSONObject(k) ?: JSONObject()
                item {
                    Text("$name: " + y.s("line").ifEmpty { "None" }, color = EFg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() })
                    y.optJSONArray("top").objs().forEachIndexed { i, t -> Text("${i + 1}. " + t.s("title") + " - " + t.s("line"), color = EFg, fontSize = 15.sp, modifier = Modifier.padding(vertical = 2.dp)) }
                }
            }
            val tog = x.optJSONArray("together").objs()
            if (tog.isNotEmpty()) item {
                Text("Played together", color = EFg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() })
                tog.forEach { t -> Text("With " + t.s("with") + ": " + t.s("line"), color = EFg, fontSize = 15.sp, modifier = Modifier.padding(vertical = 2.dp)) }
            }
            val hl = x.optJSONArray("highlights")
            if (hl != null && hl.length() > 0) item {
                Text("Highlights", color = EFg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() })
                for (i in 0 until hl.length()) Text(hl.optString(i), color = EFg, fontSize = 15.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

/** Bars for each day (each month in a year): books, films and TV in their colours; each read out as its times. */
@Composable
private fun StatsChart(bars: List<JSONObject>, range: String) {
    if (bars.isEmpty()) return
    val max = bars.maxOf { it.optDouble("books") + it.optDouble("films") + it.optDouble("tv") }.coerceAtLeast(1.0)
    val cBooks = Color(0xFF5AC8FA); val cFilms = Color(0xFFFF9F0A); val cTv = Color(0xFF30D158)
    fun fm(m: Double): String { val t = m.roundToInt(); return if (t >= 60) "${t / 60} h" + (if (t % 60 > 0) " ${t % 60} m" else "") else "$t m" }
    Column(Modifier.padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            bars.forEach { b ->
                val bk = b.optDouble("books"); val fl = b.optDouble("films"); val tv = b.optDouble("tv")
                val parts = listOfNotNull(if (bk > 0) "books ${fm(bk)}" else null, if (fl > 0) "films ${fm(fl)}" else null, if (tv > 0) "TV ${fm(tv)}" else null)
                Column(Modifier.weight(1f).fillMaxHeight().clearAndSetSemantics { contentDescription = b.s("label") + ": " + parts.joinToString(", ").ifEmpty { "nothing" } },
                    verticalArrangement = Arrangement.Bottom) {
                    listOf(tv to cTv, fl to cFilms, bk to cBooks).forEach { (v, c) ->
                        if (v > 0) Box(Modifier.fillMaxWidth().height((150.0 * v / max).coerceAtLeast(1.0).dp).background(c))
                    }
                }
            }
        }
        // the labels (a month: every fifth day)
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            bars.forEachIndexed { i, b ->
                Text(if (range != "month" || i % 5 == 0) b.s("label") else "", color = ESub, fontSize = 10.sp, maxLines = 1, modifier = Modifier.weight(1f))
            }
        }
        Row(Modifier.padding(top = 6.dp).clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
            listOf("Books" to cBooks, "Films" to cFilms, "TV" to cTv).forEach { (l, c) ->
                Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(c)); Text(" $l   ", color = ESub, fontSize = 13.sp)
            }
        }
    }
}
