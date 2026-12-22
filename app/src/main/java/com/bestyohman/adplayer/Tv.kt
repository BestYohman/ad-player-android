package com.bestyohman.adplayer

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import kotlinx.coroutines.delay
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.Modifier.Node
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** On a TV, whatever the remote's arrows are on gets a thick outline and a light wash (every button and poster). */
object TvFocusIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = FocusNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 7

    private class FocusNode(val src: InteractionSource) : Node(), DrawModifierNode {
        private var focused = false
        override fun onAttach() {
            coroutineScope.launch {
                src.interactions.collect { i ->
                    when (i) {
                        is FocusInteraction.Focus -> { focused = true; invalidateDraw() }
                        is FocusInteraction.Unfocus -> { focused = false; invalidateDraw() }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (focused) {
                val w = 4.dp.toPx(); val r = CornerRadius(14.dp.toPx())
                drawRoundRect(EGreen, cornerRadius = r, style = Stroke(width = w),
                    topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w))
                // a thin dark line just inside, so the outline stands out on a white button or a bright picture too
                val t = 2.dp.toPx(); val o = w + t / 2
                if (size.width > 2 * o && size.height > 2 * o) drawRoundRect(Color(0xB3000000), cornerRadius = CornerRadius(10.dp.toPx()), style = Stroke(width = t),
                    topLeft = androidx.compose.ui.geometry.Offset(o, o), size = androidx.compose.ui.geometry.Size(size.width - 2 * o, size.height - 2 * o))
            }
        }
    }
}

/** How big everything is on this TV (Settings, How you see the screen): kept on this TV only. A TV shows the phone's
 *  layout at its own size, which is far too big from the sofa, so it starts at "Medium". */
object TvSize {
    val opts = listOf("small" to "Small", "medium" to "Medium", "large" to "Large", "larger" to "Larger")
    var v by mutableStateOf(Prefs.str("tvSize", "medium"))
        private set
    fun set(k: String) { v = k; Prefs.put("tvSize", k) }
    val scale: Float get() = when (v) { "small" -> 0.58f; "large" -> 0.86f; "larger" -> 1f; else -> 0.7f }
}

/** The TV's remote: whether it's on the menu or the page, and where it was on each page (to go back there). */
object TvNav {
    var navIn by mutableStateOf(false)               // the remote is on the menu at the top (then it shows)
    val navFr = FocusRequester()                     // the menu's item for the page that's open
    val pageFr = FocusRequester()                    // the page (it passes the remote on to its first button or card)
    var pageHas = false                              // the remote is somewhere on the page
    var started = false
    var fromMenu = false                             // the page was opened from the menu (the remote stays there)
    var restoreUntil = 0L                            // a page just opened: its remembered card may take the remote until then
    var want: String? = null                         // the card or button to go back to on the page that just opened
    var openAt = 0L                                  // when it opened
    var keyAt = 0L                                   // the remote's last press (she's moving: nothing is moved for her)
    val last = HashMap<Page, String>()               // page -> the card or button the remote was last on
    var hideControls: (() -> Boolean)? = null        // the video player: hides its buttons (true if they were showing)
    var backdrop by mutableStateOf("")               // a title's page: its picture, behind the whole screen (menu too)
}

/** The time, as on a TV's own home screen (it changes on the minute). */
@Composable
fun TvClock() {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000 - System.currentTimeMillis() % 60_000 + 50); now = System.currentTimeMillis() } }
    val f = if (android.text.format.DateFormat.is24HourFormat(PlayerHolder.app)) "H:mm" else "h:mm a"
    Text(java.text.SimpleDateFormat(f, java.util.Locale.getDefault()).format(java.util.Date(now)), color = EFg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, style = tvOutlined())
}

/** The TV's menu: words with a soft black edge around them, so they stand out on any picture behind. */
fun tvOutlined(): androidx.compose.ui.text.TextStyle =
    if (Look.low) androidx.compose.ui.text.TextStyle.Default
    else androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, androidx.compose.ui.geometry.Offset(0f, 1f), 9f))

/** The TV's menu: an icon with a black edge around it (a dark copy just around it, then the icon). */
@Composable
fun TvOutlinedIcon(ic: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, size: androidx.compose.ui.unit.Dp) {
    Box {
        if (!Look.low) for ((dx, dy) in listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, 1 to 1, -1 to 1, 1 to -1))
            Icon(ic, null, tint = Color(0xB3000000), modifier = Modifier.size(size).offset(x = (dx * 1.5f).dp, y = (dy * 1.5f).dp))
        Icon(ic, null, tint = tint, modifier = Modifier.size(size))
    }
}

/** The page being shown (for remembering where the remote was on it). */
val LocalPage = compositionLocalOf<Page?> { null }

/** A TV: this card or button is remembered as where the remote was on this page, and gets it back when the page
 *  comes back (Back, or the player closing). */
@Composable
fun Modifier.tvFocusKey(key: String): Modifier {
    if (!Engine.isTv) return this
    val page = LocalPage.current ?: return this
    val fr = remember { FocusRequester() }
    var has by remember { mutableStateOf(false) }
    // (tried for a moment: the page's first button can get the remote by itself just before, or this isn't ready yet)
    LaunchedEffect(key) {
        delay(60)
        while (TvNav.want == key && W.stack.lastOrNull() == page && !has && TvNav.keyAt < TvNav.openAt && System.currentTimeMillis() < TvNav.restoreUntil) {
            runCatching { fr.requestFocus() }
            delay(100)
        }
        if (has && TvNav.want == key) TvNav.want = null
    }
    return this.focusRequester(fr).onFocusChanged { has = it.hasFocus; if (it.hasFocus) TvNav.last[page] = key }
}

/** A TV: words the remote can stop on (so it can scroll to them - the remote only goes to things it can stop on). */
@Composable
fun Modifier.tvReadable(): Modifier {
    if (!Engine.isTv) return this
    val s = remember { MutableInteractionSource() }
    return this.indication(s, LocalIndication.current).focusable(interactionSource = s)
}

/** A TV: Down with nothing further down to stop on still scrolls to the very end of the page. */
@Composable
fun Modifier.tvScrollEnds(ls: androidx.compose.foundation.lazy.LazyListState): Modifier {
    if (!Engine.isTv) return this
    val fm = androidx.compose.ui.platform.LocalFocusManager.current
    val sc = androidx.compose.runtime.rememberCoroutineScope()
    return this.onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown || e.key != Key.DirectionDown) return@onPreviewKeyEvent false
        if (!fm.moveFocus(FocusDirection.Down)) sc.launch { val n = ls.layoutInfo.totalItemsCount; if (n > 0) ls.animateScrollToItem(n - 1) }
        true
    }
}

/** A TV: how a page scrolls as the remote moves. Something already in full view stays where it is (moving along a row of
 *  buttons doesn't move the page up and down); something out of view (or partly) comes in a third of the way down, as
 *  the TV normally does it. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
object TvCalmScroll : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val end = offset + size
        if (offset >= 0f && end <= containerSize * 0.85f) return 0f
        if (offset < 0f && end > containerSize) return 0f                     // (bigger than the screen and on it)
        return offset - if (size <= containerSize * 0.7f) containerSize * 0.3f else 0f
    }
}

/** A TV: the show, episode or film the remote is on grows a little - only that one, drawn over the ones beside it,
 *  which stay where they are (as on the Shield's own home screen). */
@Composable
fun Modifier.tvGrow(): Modifier {
    if (!Engine.isTv) return this
    var f by remember { mutableStateOf(false) }
    val sc by androidx.compose.animation.core.animateFloatAsState(if (f) 1.08f else 1f, androidx.compose.animation.core.tween(170), label = "grow")
    // (drawn bigger only: its size in the layout stays the same - a size that changed moved the page up and down a
    //  little as the remote went along a row, the page keeping the growing card in its place)
    return this.zIndex(if (f) 1f else 0f).drawWithContent { scale(sc) { this@drawWithContent.drawContent() } }.onFocusChanged { f = it.hasFocus }
}

/** A TV in full vision: the cover (episode, face) the remote is on grows by a quarter over the ones beside it, which stay
 *  where they are, with no outline - as on the Shield's own home screen. Its words move down with its edge. Null
 *  otherwise (low vision keeps its outline and grows a little: [tvGrow]). */
class TvGrow(private val sc: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>) {
    var on by mutableStateOf(false)
    var at: androidx.compose.ui.layout.LayoutCoordinates? = null
    private var x by androidx.compose.runtime.mutableFloatStateOf(0f)      // where the picture is on the screen
    private var y by androidx.compose.runtime.mutableFloatStateOf(0f)
    private var screen by androidx.compose.runtime.mutableFloatStateOf(0f)
    private var w by androidx.compose.runtime.mutableFloatStateOf(0f)      // the picture's own size
    private var h by androidx.compose.runtime.mutableFloatStateOf(0f)
    val scale: Float get() = sc.value
    val over by androidx.compose.runtime.derivedStateOf { if (on) 2f else if (sc.value > 1.001f) 1f else 0f }   // (one shrinking back stays over the rest)

    fun place() {
        val c = at?.takeIf { it.isAttached } ?: return
        val p = c.localToRoot(androidx.compose.ui.geometry.Offset.Zero)
        x = p.x; y = p.y
        var r = c; while (true) r = r.parentLayoutCoordinates ?: break
        screen = r.size.width.toFloat()
    }
    fun size(s: androidx.compose.ui.unit.IntSize) { w = s.width.toFloat(); h = s.height.toFloat() }
    val sideways: Float get() = w * (scale - 1f) / 2f                      // how far it grows on each side
    val updown: Float get() = h * (scale - 1f) / 2f
    /** Kept on the screen: the first and last of a row grow inwards. */
    fun shiftX(edge: Float): Float = if (scale <= 1f || screen <= 0f) 0f else {
        val l = x - sideways; val r = x + w + sideways
        val most = (scale - 1f) / (BIG - 1f)
        if (l < edge) minOf(edge - l, sideways) * minOf(most, 1f) else if (r > screen - edge) -minOf(r - (screen - edge), sideways) * minOf(most, 1f) else 0f
    }
    fun shiftY(edge: Float): Float = if (scale <= 1f || y < 0f) 0f else      // (partly above the screen: left as it is)
         (edge - (y - updown)).coerceIn(0f, updown)

    companion object { const val BIG = 1.25f }
}

@Composable
fun rememberTvGrow(): TvGrow? {
    if (!tvPills) return null
    val sc = remember { androidx.compose.animation.core.Animatable(1f) }
    val g = remember { TvGrow(sc) }
    LaunchedEffect(g.on) { sc.animateTo(if (g.on) TvGrow.BIG else 1f, androidx.compose.animation.core.tween(180)) }
    return g
}

/** The whole card (picture and words): knows when the remote is on it, and is drawn over the ones beside it. */
fun Modifier.growCard(g: TvGrow?): Modifier = if (g == null) this
    else this.zIndex(g.over).onFocusChanged { g.on = it.hasFocus; if (it.hasFocus) g.place() }

/** The part that grows (drawn bigger only: the layout stays as it is, so the page doesn't move). */
fun Modifier.growPic(g: TvGrow?, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp)): Modifier = if (g == null) this
    else this.onGloballyPositioned { g.at = it; g.size(it.size); if (g.on) g.place() }.graphicsLayer {
        val s = g.scale
        scaleX = s; scaleY = s
        translationX = g.shiftX(6.dp.toPx()); translationY = g.shiftY(6.dp.toPx())
        this.shape = shape
        shadowElevation = 14.dp.toPx() * (s - 1f) / (TvGrow.BIG - 1f)
    }

/** The words under it: down with its lower edge, and along with its left one. */
fun Modifier.growBelow(g: TvGrow?, left: Boolean = true): Modifier = if (g == null) this
    else this.graphicsLayer { translationY = g.updown + g.shiftY(6.dp.toPx()); translationX = g.shiftX(6.dp.toPx()) - if (left) g.sideways else 0f }

/** The words beside it: out of the way of its right edge. */
fun Modifier.growBeside(g: TvGrow?): Modifier = if (g == null) this
    else this.graphicsLayer { translationX = g.sideways + g.shiftX(6.dp.toPx()) }

/** Pressing it, without the outline when it's one that grows. */
@Composable
fun growInd(g: TvGrow?): androidx.compose.foundation.Indication? = if (g != null) null else LocalIndication.current

/** A TV: a row that remembers which card the remote was on (down into it goes back there). */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.tvRow(): Modifier = if (Engine.isTv) this.focusRestorer() else this

/** A TV in full vision: buttons are ovals as on the menu - dark, white where the remote is, light grey for the one that's
 *  chosen. (Low vision keeps its own strong colours and outlines.) */
val tvPills: Boolean get() = Engine.isTv && !Look.low
val TvPillShape = RoundedCornerShape(50)
private val TvHere = Color(0xFF70757E)               // light grey: where you are, or what's chosen (white words on it)
private val TvWhite = Color.White
private val TvDarkInk = Color(0xFF1F2023)

class TvPill(val src: MutableInteractionSource, val bg: Color, val ink: Color, val line: Color, val focused: Boolean)

/** The colours of a TV button just now (null when this isn't a TV in full vision: the button looks as it always did). */
@Composable
fun tvPill(chosen: Boolean = false): TvPill? {
    if (!tvPills) return null
    val src = remember { MutableInteractionSource() }
    val f by src.collectIsFocusedAsState()
    val t = androidx.compose.animation.core.tween<Color>(150)
    val bg by androidx.compose.animation.animateColorAsState(if (f) TvWhite else if (chosen) TvHere else EBtn2, t, label = "pill")
    val ink by androidx.compose.animation.animateColorAsState(if (f) TvDarkInk else if (chosen) TvWhite else EFg, t, label = "pillText")
    return TvPill(src, bg, ink, if (f) TvWhite else if (chosen) TvHere else ELine, f)
}

/** Which part of the menu a page belongs to: a show, season or episode is Shows' and a movie Movies', wherever it was
 *  opened from. A page that belongs to none (an actor's, a list) goes with the one it was opened from. */
fun tvSection(stack: List<Page>, tab: String): String {
    for (p in stack.asReversed()) when (p.kind) {
        "search" -> return "search"
        "item" -> when (p.extra) { "Series", "Season", "Episode" -> return "shows"; "Movie" -> return "movies" }
        "book", "books" -> return "books"
    }
    return tab
}

/** The TV's menu along the top, as on the web page on a computer: the logo, the pages, then Play on. It's only shown
 *  while the remote is on it (Up from the top of a page, or Back, brings it). */
@Composable
fun TvTopNav() {
    val first = TvNav.navFr
    var castOpen by remember { mutableStateOf(false) }
    // the remote starts on the menu when the app opens
    LaunchedEffect(Unit) { if (!TvNav.started) { TvNav.started = true; delay(150); try { first.requestFocus() } catch (e: Exception) { } } }
    val onSearch = W.stack.lastOrNull()?.kind == "search"
    val tabs = listOf(
        Triple("home", "Home", Ic.Home), Triple("shows", "Shows", Ic.Tv), Triple("movies", "Movies", Ic.Movie),
        Triple("books", "Books", Ic.Headphones), Triple("search", "Search", Ic.Search), Triple("you", "Settings", Ic.Settings)
    )
    val cur = tvSection(W.stack, W.tab).let { s -> tabs.firstOrNull { it.first == s }?.first ?: "home" }
    Row(
        // Down from the menu: into the page - to the card or button the remote was on there, or its first one (not
        // left to the arrows' own search, which can pick something off to one side).
        Modifier.fillMaxWidth().onPreviewKeyEvent { e ->
            if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionDown) { runCatching { TvNav.pageFr.requestFocus() }; true } else false
        // no dark band behind it (as on a title's page): it sits on the page, the pages in one dark oval
        }.then(if (Look.low) Modifier.background(EBg) else Modifier)
            .padding(horizontal = 28.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // the name on the left, the menu in the middle, the time on the right
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Box(if (Look.low) Modifier else Modifier.shadow(8.dp, RoundedCornerShape(12.dp), ambientColor = Color.Black, spotColor = Color.Black)) { LogoMark(34.dp) }
            Text("AD Player", color = EFg, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, style = tvOutlined(),
                modifier = Modifier.padding(start = 8.dp).semantics { heading() })
        }
        // one white pill for the remote, sliding from tab to tab (not jumping) as on the Shield's own menu; it fades in
        // where the remote lands when it comes up to the menu
        val shield = !Look.low
        val spots = remember { androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }
        var onKey by remember { mutableStateOf<String?>(null) }
        val px = remember { androidx.compose.animation.core.Animatable(0f) }
        val pw = remember { androidx.compose.animation.core.Animatable(0f) }
        val pa = remember { androidx.compose.animation.core.Animatable(0f) }
        val r0 = onKey?.let { spots[it] }
        LaunchedEffect(onKey, r0) {
            val r = r0
            if (r == null) { pa.animateTo(0f, androidx.compose.animation.core.tween(150)); return@LaunchedEffect }
            if (pa.value < 0.05f) { px.snapTo(r.left); pw.snapTo(r.width) }        // (coming up to the menu: appears there)
            launch { pa.animateTo(1f, androidx.compose.animation.core.tween(150)) }
            val spec = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.85f, stiffness = 500f)
            launch { px.animateTo(r.left, spec) }
            pw.animateTo(r.width, spec)
        }
        val density = androidx.compose.ui.platform.LocalDensity.current
        // one dark oval around them all, Home to Settings (as dark as the buttons on a title's page)
        Box(if (shield) Modifier.clip(TvPillShape).background(EBtn2).border(1.dp, ELine, TvPillShape).padding(4.dp) else Modifier,
            contentAlignment = Alignment.CenterStart) {
        if (shield && r0 != null) Box(Modifier
            .offset { androidx.compose.ui.unit.IntOffset(px.value.roundToInt(), 0) }
            .size(with(density) { pw.value.toDp() }, with(density) { r0.height.toDp() })
            .graphicsLayer { alpha = pa.value }
            .clip(RoundedCornerShape(22.dp)).background(Color.White))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        tabs.forEach { (k, l, ic) ->
            val on = k == cur
            // as on the Shield's own menu: soft grey words; the one the remote is on in the white pill (dark words); the
            // page that's open in a light grey pill. (Low vision: its own strong colors and the usual outline.)
            val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val focused by src.collectIsFocusedAsState()
            LaunchedEffect(focused) { if (focused) onKey = k else if (onKey == k) onKey = null }
            val bg by androidx.compose.animation.animateColorAsState(
                if (!shield) (if (on) EMain else Color.Transparent)
                else if (on && !focused) TvHere else Color.Transparent, label = "tab")
            val c by androidx.compose.animation.animateColorAsState(
                if (!shield) (if (on) EInk else EFg)
                else if (focused) Color(0xFF1F2023) else if (on) Color.White else Color(0xFFC9CDD4), label = "tabText")
            Row(
                Modifier.heightIn(min = 44.dp).then(if (on) Modifier.focusRequester(first) else Modifier)
                    .onGloballyPositioned { spots[k] = androidx.compose.ui.geometry.Rect(it.positionInParent(), it.size.toSize()) }
                    .clip(RoundedCornerShape(22.dp)).background(bg)
                    .clickable(interactionSource = src, indication = if (shield) null else LocalIndication.current) {
                        TvNav.fromMenu = true
                        when (k) {
                            "shows" -> W.openTab(k, Page("libtab", "tvshows"))
                            "movies" -> W.openTab(k, Page("libtab", "movies"))
                            "books" -> W.openTab(k, Page("books"))
                            "you" -> W.openTab(k, Page("settings"))
                            "search" -> if (!onSearch) W.go(Page("search"))
                            else -> W.openTab(k)
                        }
                    }
                    .semantics { contentDescription = l + if (on) ", selected" else ""; role = Role.Tab }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (shield) Icon(ic, null, tint = c, modifier = Modifier.size(20.dp)) else TvOutlinedIcon(ic, c, 20.dp)
                Text(l, color = c, fontSize = 16.sp, fontWeight = if (on || focused) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(start = 8.dp))
            }
        }
        }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { TvClock() }
    }
    if (castOpen) PlayOnDialog { castOpen = false }
}
