package com.bestyohman.adplayer

import org.json.JSONObject
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.heightIn
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Switch
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Pictures come from the PC with the sign-in attached. */
object Img {
    lateinit var loader: ImageLoader
    fun init(c: Context) {
        if (!::loader.isInitialized) loader = ImageLoader.Builder(c.applicationContext).okHttpClient(Api.http).crossfade(true).build()
    }
}

private fun LazyGridScope.full(content: @Composable () -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
fun AppRoot(act: MainActivity) {
    val view = androidx.compose.ui.platform.LocalView.current
    val sysDark = androidx.compose.foundation.isSystemInDarkTheme()
    val watch = Engine.screen == "main" && Engine.sightChosen && Engine.watchUI
    SideEffect {      // the watch app sets its own; the first-run question is dark; the rest follow the phone
        if (!watch) androidx.core.view.WindowCompat.getInsetsController(act.window, view).apply {
            val light = !(Engine.screen == "main" && !Engine.sightChosen) && !sysDark
            isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light
        }
    }
    // a new screen (signed in, chosen how she sees): the keyboard from the last one goes away
    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(Engine.screen, Engine.sightChosen, Engine.watchUI) { kb?.hide() }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides
        (if (Engine.isTv) TvFocusIndication else androidx.compose.foundation.LocalIndication.current)) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (ServerSettings.open && Engine.screen == "main") { ServerSettingsScreen(); return@Surface }
        if (Admin.open && Engine.screen == "main") { AdminScreen(); return@Surface }
        when (Engine.screen) {
            "server" -> ServerScreen()
            "signin" -> SignInScreen()
            "main" -> if (!Engine.sightChosen) SightScreen() else if (Engine.watchUI) WatchApp(act) else MainScreen(act)
            else -> Column(
                Modifier.fillMaxSize().safeDrawingPadding(), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                Text("Connecting to the PC…", Modifier.padding(16.dp))
            }
        }
        StopAllDialog()
        // Android 16 on: what the app says, on a line TalkBack reads when it changes (see Engine.say)
        if (android.os.Build.VERSION.SDK_INT >= 36) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Text(Engine.spoken, color = Color.Transparent, fontSize = 1.sp,
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = Engine.spoken + if (Engine.spokenSeq % 2 == 0) "" else " "
                    })
            }
        }
    }
    }
}

/** Playing together, Stop stops the others too: she's asked first. */
@Composable
private fun StopAllDialog() {
    val after = Engine.askStopAll ?: return
    AlertDialog(
        onDismissRequest = { Engine.askStopAll = null },
        title = { Text("Stop for just you, or for everyone?") },
        text = { Column {
            TextButton(onClick = { Engine.askStopAll = null; Engine.tgLeave(false); after() }, modifier = Modifier.fillMaxWidth()) { Text("Just me - the others carry on") }
            TextButton(onClick = { Engine.askStopAll = null; Engine.cmd("stop"); after() }, modifier = Modifier.fillMaxWidth()) { Text("Everyone") }
        } },
        confirmButton = { TextButton(onClick = { Engine.askStopAll = null }) { Text("Cancel") } }
    )
}

@Composable
private fun Heading(text: String, big: Boolean = false) {
    Text(
        text, style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 4.dp).semantics { heading() }
    )
}

@Composable
private fun Said() {
    if (Engine.message.isNotEmpty()) Text(Engine.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
}

// ------------------------------------------------------------------------------------ first start
@Composable
fun ServerScreen() {
    var addr by remember { mutableStateOf(Prefs.server) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val connect: () -> Unit = {
        scope.launch {
            busy = true
            try {
                Api.probe(addr)
                Prefs.server = Api.normalize(addr)
                Engine.bootError = ""
                Engine.boot()
            } catch (e: ApiError) {
                if (e.login) { Prefs.server = Api.normalize(addr); Engine.screen = "signin" }
                else Engine.bootError = e.message ?: ""
            }
            busy = false
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState())) {
        Heading("AD Player", true)
        Text(
            "Type the address of the PC that runs the app - the same one the AD Player web page uses, like 192.168.1.20:5021 " +
                "at home, or your web address away from home."
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = addr, onValueChange = { addr = it }, label = { Text("PC address") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { connect() }), modifier = Modifier.fillMaxWidth()
        )
        if (Engine.bootError.isNotEmpty()) Text(Engine.bootError, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        Button(onClick = connect, enabled = !busy, modifier = Modifier.padding(top = 12.dp)) { Text(if (busy) "Connecting…" else "Connect") }
    }
}

@Composable
fun SignInScreen() {
    var user by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    val go: () -> Unit = {
        if (user.isBlank()) Engine.say("Type your user name.") else Engine.signIn(user.trim(), pw)
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState())) {
        Heading("Sign in", true)
        Text("Use your Emby user name and password.")
        Said()
        OutlinedTextField(
            value = user, onValueChange = { user = it }, label = { Text("User name") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).semantics { contentType = ContentType.Username }
        )
        OutlinedTextField(
            value = pw, onValueChange = { pw = it }, label = { Text("Password") }, singleLine = true,
            visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { go() }),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).semantics { contentType = ContentType.Password }
        )
        Row(
            Modifier.toggleable(value = showPw, role = Role.Checkbox, onValueChange = { showPw = it }).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = showPw, onCheckedChange = null)
            Text("Show password", Modifier.padding(start = 8.dp))
        }
        Button(onClick = go, modifier = Modifier.padding(top = 12.dp)) { Text("Sign in") }
        TextButton(onClick = { Engine.screen = "server" }) { Text("Change the PC address") }
    }
}

// ------------------------------------------------------------------------------------ the main page
@Composable
fun MainScreen(act: MainActivity) {
    // only whether something plays (the time, every second, is read inside Now playing)
    val playing by remember { derivedStateOf { Engine.status().playing } }
    // (the TV playing what there's a Join for - someone else's, or a partner's: just the Join, not its controls too)
    val covered by remember { derivedStateOf { Engine.status().let { it.playing && it.tv && Engine.joinCovers(it) } } }
    val shown = playing && !covered
    val fs = Engine.fullscreen && Engine.vd != null
    LaunchedEffect(fs) { act.setFullscreen(fs) }
    InviteDialog(); PairDialog(); DeleteDialog()
    // the episode playing: its show and season (Back, "Back to ..."), and where it leaves you once it ends
    val nowId = if (playing) Engine.playingItemId() else null
    LaunchedEffect(nowId) { if (nowId != null) Engine.npEpSync(nowId) else if (!playing) Engine.npEpSync(null) }
    var wasPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(playing) {
        if (wasPlaying && !playing) {
            val e = Engine.npLast
            if (e != null && !Engine.watchUI) {
                kotlinx.coroutines.delay(1500)
                if (!Engine.status().playing && Engine.tg == null && System.currentTimeMillis() > Engine.npGoing) { Engine.npLast = null; Engine.seasonGo(e) }
            }
        }
        wasPlaying = playing
    }
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val own = Engine.ownScreen && !(shown && !Engine.browse)
    BackHandler(enabled = fs || Engine.stack.size > 1 || own || (Engine.browse && shown) || (shown && !Engine.browse && Engine.npEp != null)) {
        when {
            fs -> Engine.fullscreen = false
            shown && !Engine.browse && Engine.npEp != null -> Engine.seasonGo(Engine.npEp!!)
            Engine.stack.size > 1 -> Engine.back()
            own -> Engine.home()
            else -> Engine.browse = false
        }
    }
    if (fs) {
        Box(Modifier.fillMaxSize().background(Color.Black)) { VideoView(Modifier.fillMaxSize()) }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cols = if (maxWidth < 600.dp) 6 else 12
        val landSpan = if (cols == 6) 3 else 4
        // the row asked for (the episode that was playing): brought into view; the row itself takes the focus
        val showInv = Engine.invites.isNotEmpty() && Engine.tg == null
        LaunchedEffect(Engine.focusId, Engine.items) {
            val l = Engine.items ?: return@LaunchedEffect
            val i = l.indexOfFirst { it.id == Engine.focusId }
            if (Engine.focusId.isEmpty() || i < 0 || (shown && !Engine.browse)) return@LaunchedEffect
            val before = 1 + (if (showInv) 1 else 0) + (if (shown) 1 else 0) + (if (own) 1 else 3) +   // title, invites, mini bar, where, find, the list's heading
                (if (!Engine.watchUI && Engine.stack.lastOrNull()?.kind in AZ_KINDS && Az.of(l) != null) 1 else 0)            // (and Jump to a letter)
            runCatching { grid.scrollToItem(before + i) }
        }
        // a letter was chosen: to its first title, which takes the focus (so a screen reader goes on from there)
        LaunchedEffect(Engine.azGo) {
            val i = Engine.azGo; val l = Engine.items
            if (i < 0 || l == null || i >= l.size) return@LaunchedEffect
            val before = 1 + (if (showInv) 1 else 0) + (if (Engine.partnerAsks.isNotEmpty()) 1 else 0) + (if (shown) 1 else 0) + (if (own) 1 else 3) + 1   // (and the button itself)
            runCatching { grid.scrollToItem(before + i) }
            Engine.say(Engine.azSaid)
            Engine.focusId = l[i].id
            Engine.azGo = -1              // (last: it ends this)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            state = grid,
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            full {
                Column {
                    Heading("AD Player", true)
                    Said()
                    if (Engine.offline) {
                        Text("Can't reach the PC - what's downloaded still plays.", color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { Engine.boot() }) { Text("Try the PC again") }
                    }
                }
            }
            if (Engine.invites.isNotEmpty() && Engine.tg == null) full { Invites() }
            if (Engine.partnerAsks.isNotEmpty()) full { Column { PartnerAskCards() } }
            if (shown && !Engine.browse) {
                full { NowPlaying() }
            } else {
                if (shown) full { MiniBar() }
                if (!own) { full { WhereSection() }; full { FindSection() } }
                listSection(landSpan)
                if (!own) full { AccountSection() }
            }
        }
    }
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) { content() } }
}

@Composable
fun Invites() {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(14.dp)) {
            Heading("Play together")
            Engine.invites.forEach { r ->
                Text(Engine.inviteLine(r), Modifier.padding(vertical = 4.dp))
                Button(onClick = { Engine.tgJoin(r.s("id")) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Join ${r.s("by")}: ${r.s("title")}")
                }
                // (they may control it: from here, without joining to listen)
                if (r.b("control")) OutlinedButton(onClick = { Engine.rcOpen(r.s("id")) }, modifier = Modifier.fillMaxWidth()) { Text("Control only: ${r.s("title")}") }
                OutlinedButton(onClick = { Engine.inviteNo(r) }, modifier = Modifier.fillMaxWidth()) { Text("Not now") }
            }
        }
    }
}

@Composable
fun ChoiceDialog(title: String, options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            val cur = remember { androidx.compose.ui.focus.FocusRequester() }
            // a TV: the remote starts on the current choice
            LaunchedEffect(Unit) { if (Engine.isTv) { kotlinx.coroutines.delay(150); runCatching { cur.requestFocus() } } }
            // (nothing chosen: a list of things to do - no round markers; rows kept in from their edges, clear of a TV's
            // highlight outline)
            val menu = selected.isEmpty()
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { i, (id, label) ->
                    Row(
                        Modifier.fillMaxWidth().then(if (id == selected || (menu && i == 0)) Modifier.focusRequester(cur) else Modifier)
                            .clip(RoundedCornerShape(12.dp))
                            .then(if (menu) Modifier.clickable(role = Role.Button) { onPick(id); onClose() }
                                  else Modifier.selectable(selected = id == selected, onClick = { onPick(id); onClose() }, role = Role.RadioButton))
                            .padding(horizontal = if (Engine.isTv) 14.dp else 4.dp, vertical = if (menu) 14.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!menu) RadioButton(selected = id == selected, onClick = null)
                        Text(label, Modifier.padding(start = if (menu) 0.dp else 10.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhereSection() {
    var open by remember { mutableStateOf(false) }
    Section {
        if (!Engine.isTv) {                     // (a TV is the screen - nothing to send it to)
            Heading("Play on")
            val cur = Engine.devices.firstOrNull { it.id == Engine.dev }?.name ?: "Choose…"
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Play on: $cur. Change" }) {
                Text(cur, Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
            }
            if (open) ChoiceDialog("Play on", Engine.devices.map { it.id to it.name }, Engine.dev, { Engine.pickDevice(it) }, { open = false })
            TextButton(onClick = { Engine.refreshDevices() }) { Text("Refresh TV list") }
            if (Engine.devHelp.isNotEmpty()) Text(Engine.devHelp, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("books" to "Audiobooks", "shows" to "Shows", "movies" to "Movies").forEach { (k, l) ->
                val on = Engine.what == k
                val m = Modifier.semantics { selected = on }
                if (on) Button(onClick = { Engine.pickWhat(k) }, modifier = m) { Text(l, textAlign = TextAlign.Center) }
                else OutlinedButton(onClick = { Engine.pickWhat(k) }, modifier = m) { Text(l, textAlign = TextAlign.Center) }
            }
        }
        if (Engine.dev == "__video") QualityButton()
        if (Engine.isPhone) AudioQualityButton()
        if (Engine.isPhone) IntroSwitch()
        if (Engine.tg != null) DelayButton()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FindSection() {
    var q by remember { mutableStateOf("") }
    val w = Engine.what
    val books = w == "books"
    Section {
        Heading(if (books) "Audiobooks" else if (w == "movies") "Movies" else "Shows")
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            label = { Text(if (books) "Search audiobooks" else if (w == "movies") "Search movies" else "Search shows") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { Engine.search(q) }),
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { Engine.search(q) }, modifier = Modifier.padding(top = 6.dp)) { Text("Search") }
        // (the filters have the poster layouts' light words: on their dark background here too - they were white on light grey)
        if (!books) Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(ECard).padding(12.dp)) { SearchFilters(showType = false) }
        val btns = if (books) listOf(
            "Continue listening" to "books_continue", "All books" to "books_all", "Series" to "books_series", "Authors" to "books_authors"
        ) else if (Engine.audioOnly) listOf("Continue listening" to "continue_$w", (if (w == "movies") "All movies" else "All shows") to w, "Favorites" to "favorites_$w")
        else listOf(
            "Continue watching" to "continue_$w", (if (w == "movies") "All movies" else "All shows") to w,
            "Favorites" to "favorites_$w", (if (w == "movies") "Movies without audio description" else "Shows without audio description") to "noad_$w",
            "Requests for audio description" to "requests"
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            btns.forEach { (label, kind) -> OutlinedButton(onClick = { Engine.openList(kind) }) { Text(label) } }
            OutlinedButton(onClick = { Engine.openList("downloads", title = "Downloads") }) { Text("Downloads") }
        }
    }
}

/** A download setting without sight: one TalkBack stop - its name, what it does, on or off. (The same settings as
 *  Full vision's Downloads: on is "1"; Wi-Fi only is on unless turned off.) */
@Composable
private fun DlSwitch(title: String, sub: String, key: String, def: String) {
    var on by remember { mutableStateOf(Prefs.str(key, def) == "1") }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .toggleable(value = on, role = Role.Switch) {
                on = it; Prefs.put(key, if (it) "1" else if (def == "1") "0" else "")
                Engine.say("$title: ${if (it) "on" else "off"}.")
            }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = on, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountSection() {
    val m = Engine.me ?: return
    Section {
        Heading("You")
        Text(
            "Signed in as ${m.s("name")}. " + if (Engine.watchUI) "On this phone you can watch the video, or just hear the audio."
            else "On this phone you hear just the audio - with audio description when there is one."
        )
        Text(
            if (Api.atHome) "Connected at home, straight to the PC (${Api.base().removePrefix("http://")})."
            else "Connected through ${Api.base().removePrefix("http://").removePrefix("https://")}.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { Engine.signOut() }) { Text("Sign out") }
            OutlinedButton(onClick = { Engine.push(Engine.View("history", title = "History")) }) { Text("History - what you played, day by day") }
            OutlinedButton(onClick = { Engine.push(Engine.View("stats", title = "Stats")) }) { Text("Stats - a week, a month or a year") }
            OutlinedButton(onClick = { Engine.push(Engine.View("lists_prefs", title = "Titles in lists")) }) { Text("Titles in lists") }
            if (!Engine.audioOnly) OutlinedButton(onClick = { Engine.push(Engine.View("sound_prefs", title = "Sound")) }) { Text("Sound") }
            var tga by remember { mutableStateOf(false) }
            OutlinedButton(onClick = { tga = true }) { Text("Who can control playing together") }
            if (tga) TgAllowDialog { tga = false }
            OutlinedButton(onClick = { Engine.screen = "server" }) { Text("Change the PC address") }
            if (ServerSettings.allowed) OutlinedButton(onClick = { ServerSettings.open = true }) { Text("Server settings") }
            if (Admin.allowed) OutlinedButton(onClick = { Admin.show() }) { Text("Admin") }
        }
        // downloads: what's on this phone (Play and Remove each), and how it downloads - as in Full vision
        Text("Downloads", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() })
        OutlinedButton(onClick = { Engine.openList("downloads", title = "Downloads") }, modifier = Modifier.fillMaxWidth()) {
            Text("What's on this phone - play or remove downloads")
        }
        DlSwitch("Remove downloads once finished", "A downloaded episode, movie or book is deleted from the phone when it has played to the end.", "dl_remove_done", "")
        DlSwitch("Download on Wi-Fi only", "Downloads wait while the phone is on mobile data, and carry on on Wi-Fi.", "dl_wifi_only", "1")
        DlSwitch("Download the next episode on Wi-Fi", "When a downloaded episode ends, the next one is downloaded (on Wi-Fi only).", "dl_next_wifi", "")
        Text("How you see the screen", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() })
        Column(Modifier.selectableGroup()) {
            listOf(
                "none" to "No vision: the audio-only layout, made for TalkBack.",
                "low" to "Low vision: big text and buttons, high contrast.",
                "full" to "Full vision: posters and rows, like other media apps."
            ).forEach { (k, l) ->
                val on = Engine.sight == k
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .selectable(selected = on, role = Role.RadioButton) { if (!on) Engine.sightSave(mapOf("sight" to k), sightSaid(k)) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = on, onClick = null)
                    Text(l, Modifier.padding(start = 12.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------ Now playing
@Composable
fun VideoView(modifier: Modifier) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = PlayerHolder.session
                useController = true
                keepScreenOn = true
                setShowNextButton(false)
                setShowPreviousButton(false)
                setFullscreenButtonClickListener { Engine.fullscreen = !Engine.fullscreen }
            }
        },
        update = { pv -> if (pv.player !== PlayerHolder.session) pv.player = PlayerHolder.session },
        onRelease = { pv -> pv.player = null },
        modifier = modifier.background(Color.Black)
    )
}

@Composable
fun DelayButton() {
    var open by remember { mutableStateOf(false) }
    val cur = Engine.delays.firstOrNull { it.first == Engine.headphoneDelay }?.second ?: Engine.headphoneDelay
    OutlinedButton(onClick = { open = true }, modifier = Modifier.padding(top = 4.dp)) { Text("Headphone delay: $cur") }
    if (open) ChoiceDialog("Headphone delay (playing together)", Engine.delays, Engine.headphoneDelay, { Engine.chooseDelay(it) }, { open = false })
}

@Composable
fun QualityButton() {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("Video quality: " + Engine.qualityLabel()) }
    if (open) ChoiceDialog("Video quality", Engine.qualities, Engine.quality, { Engine.chooseQuality(it) }, { open = false })
}

/** Skip openings by themselves: on or off (this phone only). */
@Composable
fun IntroSwitch() {
    var on by remember { mutableStateOf(Intro.auto) }
    OutlinedButton(onClick = { on = !on; Prefs.put("intro_auto", if (on) "1" else ""); Engine.say(if (on) "Openings are skipped by themselves." else "Openings play, with a Skip intro button.") },
        modifier = Modifier.fillMaxWidth()) { Text("Skip openings by themselves: " + if (on) "on" else "off") }
}

@Composable
fun AudioQualityButton() {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("Audio quality away from home: " + Engine.audioQualityLabel()) }
    if (open) ChoiceDialog("Audio quality away from home", Engine.audioQualities, Engine.audioQuality, { Engine.chooseAudioQuality(it) }, { open = false })
}

/** "Playing" / "Paused": TalkBack says it when it changes (a polite live region). */
@Composable
fun PlayStateLine(paused: Boolean, modifier: Modifier = Modifier, color: Color = Color.Unspecified, size: TextUnit = TextUnit.Unspecified) {
    // playing together, how it's going in its place ("Paused by you." / "Paused by Jen." / "Playing with Jen.") - once,
    // not a "Paused" here and the same again under the buttons; alone, just Playing or Paused
    @Suppress("UNUSED_VARIABLE") val tick = Engine.tick
    val tgSt = (if (Engine.rcOn) Engine.rc?.s("status") else Engine.tg?.last?.s("status")).orEmpty()
    val shown = tgSt.ifEmpty { if (paused) "Paused" else "Playing" }
    // playing together, said only once it has stayed so a moment - it talks over what's playing, so the short
    // in-betweens (someone catching up, getting to a new place, loading) aren't said unless they last
    var said by remember { mutableStateOf(shown) }
    LaunchedEffect(shown) {
        if (tgSt.isNotEmpty()) {
            val brief = shown.startsWith("Waiting for") || shown.startsWith("Loading")
            delay(if (brief) 6000 else 1500)
        }
        said = shown
    }
    Text(shown, modifier.semantics { liveRegion = LiveRegionMode.Polite; contentDescription = said }, color = color, fontSize = size,
        fontWeight = if (tgSt.isNotEmpty()) FontWeight.Bold else null)
}

/** Browsing while something plays: a small bar with its picture, Play / Pause, and back to Now playing. */
@Composable
private fun MiniBar() {
    val st = Engine.status()
    val b = Engine.bk; val v = Engine.vd; val l = Engine.loc
    val rc = if (Engine.rcOn) Engine.rc else null
    val pic = when {
        rc != null -> if (Engine.rcBook) "/api/play/books/cover/${rc.s("item")}" else "/api/play/img/${rc.s("item")}/Primary"
        b != null -> "/api/play/books/cover/${b.id}"
        v != null -> "/api/play/img/${v.item}/Primary"
        l != null -> "/api/play/img/${l.item}/Primary"
        else -> ""
    }
    val title = b?.title ?: v?.title ?: l?.title ?: st.title
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (pic.isNotEmpty()) AsyncImage(
                model = Api.url(pic) + (if ("/books/" in pic) "" else "?w=160"), contentDescription = null, imageLoader = Img.loader,
                contentScale = ContentScale.Crop, modifier = Modifier.size(52.dp).clip(RoundedCornerShape(6.dp))
            )
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                if (title.isNotEmpty()) Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                PlayStateLine(st.paused, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = { Engine.cmd("playpause") }) { Text(if (st.paused) "Play" else "Pause") }
        }
        Button(onClick = { Engine.browse = false }, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = 8.dp)) {
            Text("Back to Now playing")
        }
    }
}

@Composable
fun NowPlaying() {
    val st = Engine.status()
    var speedOpen by remember { mutableStateOf(false) }
    var sleepOpen by remember { mutableStateOf(false) }
    Section {
        // read top to bottom: what it is, the chapter, how it's going and where it is, the time left - then the buttons
        val rc = if (Engine.rcOn) Engine.rc else null
        val local = Engine.mode != Engine.Mode.NONE || rc != null      // (control only: read the same way)
        if (local) {
            val (title, chapter, where, left) = Engine.playHeader()
            Heading(title, big = true)
            if (chapter.isNotEmpty()) Text(chapter)
            // (to the second, not read out each time - Play, Pause and skips say where it is); with TalkBack, swiping
            // up or down on it goes forward or back 30 seconds. TalkBack reads its words, the time in them, when it's
            // landed on; what it's told as a slider never changes - TalkBack reads each change of that by itself, so a
            // place that moves with the time would be talked about every second.
            val (_, ht) = Engine.headerPos()
            Text(where, Modifier.semantics {
                if (ht > 0) {
                    progressBarRangeInfo = ProgressBarRangeInfo(50f, 0f..100f)
                    stateDescription = "swipe up or down to skip"
                    setProgress { v -> Engine.cmd(if (v >= 50f) "fwd30" else "back30"); true }
                }
            })
            if (left.isNotEmpty()) Text(left, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Heading("Now playing")
            PlayStateLine(st.paused, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (st.video && Engine.vd != null) VideoView(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)))
        if (!local) Text(st.text, Modifier.padding(vertical = 8.dp))
        // (the opening is playing: Skip intro is the first button)
        if (Intro.on) Button(onClick = { Intro.skip() }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Text("Skip intro") }
        val b = mutableListOf<Triple<String, Boolean, () -> Unit>>()
        b.add(Triple(if (st.paused) "Play" else "Pause", true, { Engine.cmd("playpause") }))
        // one Stop: playing together, whoever controls it is asked - just them, or everyone (a book: after the 30
        // seconds, just before Previous chapter; then the chapter buttons, and the bookmarks right after them)
        val stop = Triple("Stop", false, { Engine.stopPressed() })
        if (!st.book) b.add(stop)
        b.add(Triple("Back 30 seconds", false, { Engine.cmd("back30") }))
        b.add(Triple("Forward 30 seconds", false, { Engine.cmd("fwd30") }))
        if (st.book) b.add(stop)
        if (st.book && st.hasPrev) b.add(Triple("Previous chapter", false, { Engine.cmd("prev") }))
        if (st.hasNext) b.add(Triple(if (st.book) "Next chapter" else "Next episode", false, { Engine.cmd("next") }))
        if (st.book) {
            b.add(Triple("Add a bookmark here", false, { Engine.addBookmark() }))
            b.add(Triple("Bookmarks", false, {
                Engine.browse = true
                Engine.openList("books_bookmarks", st.bookId, st.title.ifEmpty { "Book" } + " bookmarks")
            }))
        }
        if (st.adOff) b.add(Triple("Turn on audio description", true, { Engine.cmd("ad") }))
        if (st.tv && Engine.tg == null) {
            b.add(Triple("Volume down", false, { Engine.cmd("voldown") }))
            b.add(Triple("Volume up", false, { Engine.cmd("volup") }))
        }
        b.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, primary, act) ->
                    if (primary) Button(onClick = act, modifier = Modifier.weight(1f)) { Text(label, textAlign = TextAlign.Center) }
                    else OutlinedButton(onClick = act, modifier = Modifier.weight(1f)) { Text(label, textAlign = TextAlign.Center) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (st.book) {
            OutlinedButton(onClick = {
                Engine.browse = true
                Engine.openList("books_chapters", st.bookId, st.title.ifEmpty { "Book" } + " chapters")
            }, modifier = Modifier.fillMaxWidth()) { Text("Chapters") }
            val phone = Engine.isPhone || Engine.tg != null || rc != null
            val sp = if (rc != null) rc.d("rate").let { if (it > 0) it.toFloat() else 1f } else if (Engine.tg != null) Engine.tg!!.last.d("rate").let { if (it > 0) it.toFloat() else 1f } else Prefs.bookSpeed
            if (phone) {
                OutlinedButton(onClick = { speedOpen = true }, modifier = Modifier.fillMaxWidth()) { Text(if (sp == 1f) "Speed: normal" else "Speed: $sp times") }
            }
            val sl = Engine.bk?.sleep ?: "off"
            if (rc == null) OutlinedButton(onClick = { sleepOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Sleep timer: " + when (sl) { "off" -> "off"; "chapter" -> "end of this chapter"; else -> "$sl minutes" })
            }
            if (speedOpen) ChoiceDialog("Speed",
                listOf("0.75" to "0.75 times", "1.0" to "Normal speed", "1.1" to "1.1 times", "1.25" to "1.25 times",
                    "1.5" to "1.5 times", "1.75" to "1.75 times", "2.0" to "2 times"),
                sp.toString(), { Engine.setSpeed(it.toFloat()) }, { speedOpen = false })
            if (sleepOpen) ChoiceDialog("Sleep timer",
                listOf("off" to "Off", "15" to "15 minutes", "30" to "30 minutes", "45" to "45 minutes", "60" to "1 hour", "chapter" to "End of this chapter"),
                sl, { Engine.setSleep(it) }, { sleepOpen = false })
        }
        // the sound track and subtitles it plays with, and changing them
        val tid = if (rc != null) null else Engine.vd?.item ?: Engine.loc?.takeIf { !it.tg && !it.local }?.item
        var tj by remember(tid) { mutableStateOf<JSONObject?>(null) }
        LaunchedEffect(tid) { if (tid != null) tj = runCatching { Engine.tracksOf(tid) }.getOrNull() }
        if (tid != null) TrackLine(tid, tj, plain = true, sound = Engine.vd == null)
        if (st.video && Engine.vd != null) {
            OutlinedButton(onClick = { Engine.fullscreen = true }, modifier = Modifier.fillMaxWidth()) { Text("Full screen") }
            QualityButton()
        }
        // control only: listening as well, or done with it
        if (rc != null) {
            OutlinedButton(onClick = { Engine.rcJoin() }, modifier = Modifier.fillMaxWidth()) { Text(if (st.book) "Join to listen" else "Join") }
            OutlinedButton(onClick = { Engine.rcClose() }, modifier = Modifier.fillMaxWidth()) { Text("Done controlling") }
        }
        // who's playing together, after the buttons
        if (Engine.tg != null) TogetherBox(MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.outline, Modifier.padding(vertical = 8.dp))
        if (Engine.tg == null && Engine.isPhone && (Engine.vd != null || Engine.loc != null || Engine.bk != null))
            OutlinedButton(onClick = { Engine.npTogether() }, modifier = Modifier.fillMaxWidth()) { Text("Play together") }
        Engine.npEp?.let { e -> OutlinedButton(onClick = { Engine.seasonGo(e) }, modifier = Modifier.fillMaxWidth()) { Text(e.backLabel) } }
        OutlinedButton(onClick = { Engine.browse = true }, modifier = Modifier.fillMaxWidth()) { Text("Find something else") }
    }
}

// ------------------------------------------------------------------------------------ a title's About page
/** What it is and what it's about (read top to bottom), then every button for it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutView(item: Item) {
    val book = item.type == "Book"
    var info by remember(item.id) { mutableStateOf<JSONObject?>(null) }
    var dlAsk by remember { mutableStateOf(false) }
    LaunchedEffect(item.id) {
        info = try { Api.get(if (book) "/api/play/books/book?id=${enc(item.id)}" else "/api/play/info?id=${enc(item.id)}") } catch (e: Exception) { JSONObject() }
    }
    val d = info
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val lines = mutableListOf<String>()
        if (book) {
            if (item.author.isNotEmpty()) lines.add("By ${item.author}.")
            if (item.narrator.isNotEmpty()) lines.add("Read by ${item.narrator}.")
            if (item.j.s("series").isNotEmpty()) lines.add("Series: ${item.j.s("series")}.")
            if (item.length.isNotEmpty()) lines.add("Length: ${item.length}.")
            if (item.finished) lines.add("Finished.") else if (item.resume.isNotEmpty()) lines.add((if (item.pct > 0) "${item.pct} percent done. " else "") + "Resumes at ${item.resume}.")
            d?.s("description")?.takeIf { it.isNotEmpty() }?.let { lines.add(it) }
            d?.s("genres")?.takeIf { it.isNotEmpty() }?.let { lines.add("Kind: $it.") }
            d?.s("publisher")?.takeIf { it.isNotEmpty() }?.let { lines.add("Publisher: $it.") }
            d?.s("year")?.takeIf { it.isNotEmpty() }?.let { lines.add("Published $it.") }
        } else {
            val x = d ?: item.j
            if (item.type == "Episode") {
                val show = x.s("series_name").ifEmpty { item.seriesName }
                val se = x.optInt("se", -1); val ep = x.optInt("ep", -1)
                lines.add(listOf(show, if (se >= 0 && ep >= 0) "season $se, episode $ep" else "").filter { it.isNotEmpty() }.joinToString(", ") + ".")
            }
            val seasons = x.optJSONArray("seasons")
            val eps = (0 until (seasons?.length() ?: 0)).sumOf { seasons!!.optJSONObject(it)?.optInt("count", 0) ?: 0 }
            val meta = listOf(
                x.s("year"),
                if (item.type == "Series") listOf(if ((seasons?.length() ?: 0) > 0) "${seasons!!.length()} season" + (if (seasons.length() == 1) "" else "s") else "", if (eps > 0) "$eps episodes" else "").filter { it.isNotEmpty() }.joinToString(", ") else x.s("length").ifEmpty { item.length },
                x.s("rating").let { if (it.isNotEmpty()) "rated $it" else "" },
                x.s("genres")
            ).filter { it.isNotEmpty() }
            if (meta.isNotEmpty()) lines.add(meta.joinToString(". ") + ".")
            if (!item.audioOnly) lines.add(if (item.hasAd == false) "No audio description." else "With audio description.")
            if (item.played) lines.add(words("Watched.", item)) else if (item.resume.isNotEmpty()) lines.add("Resumes at ${item.resume}.")
            x.s("tagline").takeIf { it.isNotEmpty() }?.let { lines.add(it) }
            x.s("overview").ifEmpty { item.overview }.takeIf { it.isNotEmpty() }?.let { lines.add(it) }
            val people = x.optJSONArray("people")
            val cast = (0 until minOf(8, people?.length() ?: 0)).mapNotNull { people!!.optJSONObject(it)?.s("name")?.takeIf { n -> n.isNotEmpty() } }
            if (cast.isNotEmpty()) lines.add("Starring " + cast.joinToString(", ") + ".")
            x.s("directors").takeIf { it.isNotEmpty() }?.let { lines.add("Directed by $it.") }
        }
        if (d == null) lines.add("Loading the rest…")
        lines.forEach { Text(it) }
        // every button for it
        val pl = W.isPlayed(item)
        val vid = item.type == "Movie" || item.type == "Episode"
        val bs = mutableListOf<Pair<String, () -> Unit>>()
        if (book) {
            bs.add((if (item.resume.isNotEmpty()) "Resume" else "Play") to { Engine.bookPlay(item, true, null) })
            bs.add("Play together" to { Engine.bookPlay(item, true, null, together = true) })
            if (item.resume.isNotEmpty() || item.finished) bs.add("Start over" to { Engine.bookPlay(item, false, 0.0) })
            if (item.chapters > 1) bs.add("Chapters" to { Engine.push(Engine.View("books_chapters", item.id, "${item.label} chapters")) })
            bs.add("Bookmarks" to { Engine.push(Engine.View("books_bookmarks", item.id, "${item.label} bookmarks")) })
            bs.add(dlLabel(item) to { dlDo(item) { dlAsk = true } })
            bs.add((if (item.finished) "Mark as not finished" else "Mark as finished") to { Engine.bookFinished(item, !item.finished) })
        } else {
            if (vid) {
                bs.add((if (item.resume.isNotEmpty()) "Resume from ${item.resume}" else "Play") to { Engine.start(item, item.resume.isNotEmpty()) })
                bs.add("Play together" to { Engine.start(item, item.resume.isNotEmpty(), together = true) })
                if (item.resume.isNotEmpty()) bs.add("Start over" to { Engine.start(item, false) })
                bs.add(words(if (pl) "Mark as not watched" else "Mark as watched", item) to { W.markPlayed(item, !pl) })
                bs.add(dlLabel(item) to { dlDo(item) { dlAsk = true } })
            }
            if (item.type == "Series") bs.add("Seasons" to { Engine.push(Engine.View("seasons", item.id, "${item.label} seasons")) })
            val sid = d?.s("series_id") ?: ""
            if (item.type == "Episode" && sid.isNotEmpty()) bs.add("Go to ${d?.s("series_name")?.ifEmpty { "the show" } ?: "the show"}" to { Engine.push(Engine.View("seasons", sid, "${d?.s("series_name") ?: ""} seasons")) })
            if (item.type == "Movie" || item.type == "Series") bs.add((if (item.favorite) "Remove from favorites" else "Add to favorites") to { Engine.toggleFavorite(item) })
            if (item.hasAd == false) bs.add((if (item.requested) "Asked for audio description" else "Ask for audio description") to { Engine.askForAd(item) })
        }
        if (Engine.canDelete(item)) bs.add("Delete…" to { Engine.deleteStart(item) })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            bs.forEachIndexed { i, (l, f) -> if (i == 0) Button(onClick = f) { Text(l) } else OutlinedButton(onClick = f) { Text(l) } }
        }
        // which sound track and subtitles it will play with, and changing them
        if (vid && !item.audioOnly) TrackLine(item.id, d?.optJSONObject("tracks"), plain = true)
        // the cast: choosing someone lists everything they're in
        val cast = if (book) emptyList() else d?.optJSONArray("people").objs().filter { it.s("id").isNotEmpty() && it.s("name").isNotEmpty() }.take(12)
        if (cast.isNotEmpty()) {
            Heading("Cast")
            cast.forEach { c ->
                val role = c.s("role").takeIf { r -> r.isNotEmpty() && r != "Actor" && r != "GuestStar" }
                OutlinedButton(onClick = { Engine.push(Engine.View("person", c.s("id"), "With ${c.s("name")}")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(c.s("name") + if (role != null) " as $role" else "")
                }
            }
        }
    }
    if (dlAsk) DownloadChoices(item) { dlAsk = false }
}

/** Settings, History: what you played, a day at a time. */
@Composable
private fun HistoryNv() {
    // a day at a time (a heading each): each title once with its time; choose one for its sittings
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
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (err.isNotEmpty()) Text(err)
        if (loading && days.isEmpty()) Text("Loading…")
        if (!loading && days.isEmpty() && err.isEmpty()) Text("Nothing played yet.")
        days.forEach { day ->
            Heading(day.s("label") + if (day.s("total").isNotEmpty()) " - " + day.s("total") else "")
            day.optJSONArray("items").objs().forEachIndexed { i, it ->
                val k = day.s("day") + ":" + i
                val isOpen = k in open
                Column(Modifier.fillMaxWidth()
                    .clickable(onClickLabel = if (isOpen) "hide the times" else "hear the times") { open = if (isOpen) open - k else open + k }
                    .semantics(mergeDescendants = true) { stateDescription = if (isOpen) "Expanded" else "Collapsed" }
                    .padding(vertical = 8.dp)) {
                    Text(it.s("title"), fontWeight = FontWeight.Bold)
                    Text(it.s("what") + ": " + it.s("line"))
                }
                if (isOpen) it.optJSONArray("sessions").objs().forEach { x -> Text(x.s("text"), Modifier.padding(start = 16.dp, bottom = 4.dp)) }
            }
        }
        if (more) OutlinedButton(onClick = { if (!loading) load(false) }, modifier = Modifier.fillMaxWidth()) { Text(if (loading) "Loading…" else "Earlier days") }
    }
}

@Composable
private fun StatsNv() {
    // a week, a month or a year (and the ones before): the time, then books, films and TV with the most played
    var range by remember { mutableStateOf("month") }
    var at by remember { mutableStateOf("") }
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf("") }
    LaunchedEffect(range, at) {
        err = ""
        try { val r = Api.get("/api/play/stats?range=$range" + if (at.isNotEmpty()) "&at=$at" else ""); d = r; err = r.err() }
        catch (e: Exception) { err = "Couldn't get the stats." }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(Modifier.selectableGroup()) {
            listOf("week" to "A week", "month" to "A month", "year" to "A year").forEach { (k, l) ->
                Row(Modifier.fillMaxWidth().selectable(selected = range == k, role = Role.RadioButton) { range = k; at = "" }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = range == k, onClick = null)
                    Text(l, Modifier.padding(start = 8.dp))
                }
            }
        }
        val x = d
        if (err.isNotEmpty()) Text(err)
        if (x == null) { if (err.isEmpty()) Text("Loading…"); return@Column }
        Heading(x.s("label") + " - " + x.s("total") + " played")
        listOf("books" to "Books", "films" to "Films", "tv" to "TV shows").forEach { (k, name) ->
            val y = x.optJSONObject(k) ?: JSONObject()
            Heading("$name: " + y.s("line").ifEmpty { "None" })
            y.optJSONArray("top").objs().forEachIndexed { i, t -> Text("${i + 1}. " + t.s("title") + " - " + t.s("line")) }
        }
        val tog = x.optJSONArray("together").objs()
        if (tog.isNotEmpty()) { Heading("Played together"); tog.forEach { t -> Text("With " + t.s("with") + ": " + t.s("line")) } }
        val hl = x.optJSONArray("highlights")
        if (hl != null && hl.length() > 0) { Heading("Highlights"); for (i in 0 until hl.length()) Text(hl.optString(i)) }
        val by = x.optJSONArray("chart").objs().filter { it.optDouble("books") + it.optDouble("films") + it.optDouble("tv") > 0 }
        if (by.isNotEmpty()) {
            Heading(if (range == "year") "Each month" else "Each day")
            fun fm(m: Double): String { val t = m.roundToInt(); return if (t >= 60) "${t / 60} h" + (if (t % 60 > 0) " ${t % 60} m" else "") else "$t m" }
            by.forEach { c ->
                val parts = listOfNotNull(c.optDouble("books").takeIf { it > 0 }?.let { "books " + fm(it) },
                    c.optDouble("films").takeIf { it > 0 }?.let { "films " + fm(it) }, c.optDouble("tv").takeIf { it > 0 }?.let { "TV " + fm(it) })
                Text(c.s("label") + ": " + parts.joinToString(", "))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { at = x.s("prev") }) { Text("Before") }
            if (x.s("next").isNotEmpty()) OutlinedButton(onClick = { at = x.s("next") }) { Text("After") }
        }
    }
}

/** Settings: what a title in a list has, and what choosing one does - books, and shows and movies. */
@Composable
private fun ListsPrefs() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("What a book, show or movie in a list has - its TalkBack actions, and the buttons under it - and what choosing it does.")
        listOf(
            Triple("books", "Books", listOf("about" to "About it", "together" to "Play together", "over" to "Start over", "chapters" to "Chapters",
                "bookmarks" to "Bookmarks", "download" to "Download", "finished" to "Mark as finished", "delete" to "Delete (for those allowed to)")),
            Triple("video", "Shows and movies", listOf("about" to "About it", "together" to "Play together", "over" to "Start over", "watched" to words("Mark as watched"),
                "download" to "Download", "fav" to "Favorite", "ask_ad" to "Ask for audio description", "delete" to "Delete (for those allowed to)").filter { !(Engine.audioOnly && it.first == "ask_ad") })
        ).forEach { (k, name, all) ->
            Heading("$name: on each title in a list")
            val on = Engine.listActs(k)
            all.forEach { (a, l) ->
                val checked = a in on
                Row(
                    Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox) { now ->
                        val next = all.map { it.first }.filter { x -> if (x == a) now else x in on }
                        Engine.setListPrefs(mapOf(k to next.joinToString(",").ifEmpty { "-" }), "$l: " + if (now) "on." else "off.")
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    Text(l, Modifier.padding(start = 8.dp))
                }
            }
            Heading("$name: choosing a title")
            val about = Engine.opensAbout(k)
            listOf(false to (if (k == "books") "Starts the book" else "Starts it (a show opens its seasons)"), true to "Opens its About page first").forEach { (ab, l) ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = about == ab, role = Role.RadioButton) {
                        Engine.setListPrefs(mapOf(k + "_open" to if (ab) "about" else "start"), "$name: " + l.replaceFirstChar { it.lowercase() } + ".")
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = about == ab, onClick = null)
                    Text(l, Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** Settings: what shows and movies start with, and the sound language - kept on the PC, the same in every app. */
@Composable
private fun SoundPrefs() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("A sound track you choose for a title in Audio and subtitles still comes first. The same in every app.")
        Heading("Shows and movies start with")
        Column(Modifier.selectableGroup()) {
            listOf(true to "Audio description, when it has it", false to "The usual sound track").forEach { (on, l) ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = Engine.startAd() == on, role = Role.RadioButton) { Engine.chooseStartAd(on) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = Engine.startAd() == on, onClick = null)
                    Text(l, Modifier.padding(start = 8.dp))
                }
            }
        }
        Heading("Sound language")
        Text("The language to play in when a show or movie has it, even when it isn't the one it starts with.")
        val cur = Engine.soundLang().ifEmpty { "-" }
        Column(Modifier.selectableGroup()) {
            Engine.soundLangs().forEach { (k, l) ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = cur == k, role = Role.RadioButton) { Engine.chooseSoundLang(k) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = cur == k, onClick = null)
                    Text(l, Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------ the lists
private fun noneText(kind: String): String = when {
    kind.startsWith("continue") || kind == "books_continue" -> "Nothing in progress."
    kind == "books_bookmarks" -> "No bookmarks in this book yet. While it plays, Add a bookmark here keeps the place."
    kind.startsWith("favorites") -> "No favorites yet. Use Add to favorites on a show or movie."
    kind == "requests" -> "Nothing asked for yet. Shows and movies without audio description have an Ask for audio description button."
    else -> "Nothing found."
}

/** Each item with a key of its own (its id; the same one twice gets "#2"), so the list keeps its place when it changes. */
private fun keyed(list: List<Item>): List<Pair<String, Item>> {
    val seen = HashMap<String, Int>()
    return list.map { val k = "${it.type}:${it.id}"; val n = (seen[k] ?: 0) + 1; seen[k] = n; (if (n == 1) k else "$k#$n") to it }
}

private val AZ_KINDS = setOf("shows", "movies", "noad_shows", "noad_movies", "favorites_shows", "favorites_movies")

/** "Jump to a letter": a button that opens the letters this list has; choosing one goes to its first title. */
@Composable
private fun AzNv(az: Az) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }) { Text("Jump to a letter") }
    if (open) ChoiceDialog("Jump to a letter", az.letters.map { it to az.said(it) }, "", { c -> Engine.azGo = az.first[c] ?: -1; Engine.azSaid = az.said(c) }, { open = false })
}

private fun LazyGridScope.listSection(landSpan: Int) {
    val v = Engine.stack.lastOrNull() ?: return
    val list = Engine.items
    full {
        Column {
            val own = Engine.ownScreen
            if (own) OutlinedButton(onClick = { if (!Engine.back()) Engine.home() }) {
                Text(if (Engine.stack.size > 1) "Back to ${Engine.stack[Engine.stack.size - 2].title}" else "Back to Home")
            }
            Heading(v.title + if (v.kind != "detail" && list != null && list.isNotEmpty()) " (${list.size})" else "")
            // Delete is only on something once it's opened: a show's or movie's page, a season, a series, an author
            val delItem = when (v.kind) {
                "detail" -> v.item
                "episodes" -> Item(org.json.JSONObject().put("type", "Season").put("id", v.parent).put("name", v.title))
                "books_inseries" -> Item(org.json.JSONObject().put("type", "BookSeries").put("id", v.parent).put("name", v.title))
                "books_byauthor" -> Item(org.json.JSONObject().put("type", "BookAuthor").put("id", v.parent).put("name", v.title))
                else -> null
            }
            if (delItem != null && Engine.canDelete(delItem)) OutlinedButton(onClick = { Engine.deleteStart(delItem) }) { Text("Delete…") }
            if (!own && Engine.stack.size > 1) OutlinedButton(onClick = { Engine.back() }) { Text("Back to ${Engine.stack[Engine.stack.size - 2].title}") }
        }
    }
    if (v.kind == "detail") { detail(v); return }
    if (v.kind == "downloads") { downloads(); return }
    if (v.kind == "about") { v.item?.let { full { AboutView(it) } }; return }
    if (v.kind == "lists_prefs") { full { ListsPrefs() }; return }
    if (v.kind == "sound_prefs") { full { SoundPrefs() }; return }
    if (v.kind == "history") { full { HistoryNv() }; return }
    if (v.kind == "stats") { full { StatsNv() }; return }
    if (list == null) { full { Text("Loading…") }; return }
    if (Engine.listError.isNotEmpty()) { full { Text(Engine.listError) }; return }
    if (list.isEmpty()) { full { Text(noneText(v.kind)) }; return }
    val rich = Engine.watchUI && !v.kind.startsWith("books_") && v.kind != "requests"
    if (!rich) {
        val az = if (v.kind in AZ_KINDS) Az.of(list) else null
        if (az != null) full { AzNv(az) }
        items(keyed(list), key = { it.first }, span = { GridItemSpan(maxLineSpan) }) { SimpleRow(it.second, v) }
        return
    }
    when {
        v.kind.startsWith("continue") -> items(keyed(list), key = { it.first }, span = { GridItemSpan(landSpan) }) { PosterCard(it.second, true) }
        v.kind == "episodes" -> items(keyed(list), key = { it.first }, span = { GridItemSpan(maxLineSpan) }) { EpisodeRow(it.second) }
        else -> {
            val big = list.filter { it.type == "Series" || it.type == "Movie" || it.type == "Season" }
            val eps = list.filter { it.type == "Episode" }
            items(keyed(big), key = { it.first }, span = { GridItemSpan(2) }) { PosterCard(it.second, false) }
            items(keyed(eps), key = { it.first }, span = { GridItemSpan(maxLineSpan) }) { EpisodeRow(it.second) }
        }
    }
}

private fun LazyGridScope.downloads() {
    val list = Offline.items.toList()
    if (list.isEmpty()) {
        full { Text("Nothing downloaded yet. Use Download on a show, movie or audiobook - it then plays with no connection at all.") }
        return
    }
    items(list, key = { "dl:" + it.kind + ":" + it.id }, span = { GridItemSpan(maxLineSpan) }) { DownloadRow(it) }
}

/** How a download is going, in steps (getting ready, 25, 50, 75 percent, downloaded): TalkBack says each step
 *  (a polite live region). While one is on the screen, "... is downloaded" isn't said a second time. */
@Composable
fun DownloadLive(s: Offline.Saved, color: Color, modifier: Modifier = Modifier) {
    DisposableEffect(Unit) { Offline.liveShown++; onDispose { Offline.liveShown-- } }
    Text(s.liveText(), modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = color, fontSize = 13.sp)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadRow(s: Offline.Saved) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Text("${s.title} - ${s.kindText()}", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        Text(Offline.detail(s).joinToString(". ") + ".", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        DownloadLive(s, MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s.done) Button(onClick = { Engine.playDownload(s) }, modifier = Modifier.semantics { contentDescription = "Play ${s.title}" }) { Text("Play") }
            OutlinedButton(
                onClick = { Offline.remove(s) },
                modifier = Modifier.semantics { contentDescription = (if (s.done) "Remove the download of " else "Stop downloading ") + s.title }
            ) { Text(if (s.done) "Remove" else "Stop") }
        }
    }
}

/** "Download" on a show, movie or book: what it says follows the download (getting ready, downloading, downloaded). */
@Composable
private fun DownloadButton(item: Item) {
    var ask by remember { mutableStateOf(false) }
    val label = dlLabel(item)
    OutlinedButton(onClick = { dlDo(item) { ask = true } }, modifier = Modifier.semantics { contentDescription = "$label: ${item.label}" }) { Text(label) }
    if (ask) DownloadChoices(item) { ask = false }
}

private fun dlLabel(item: Item): String {
    val mine = Offline.items.filter { it.id == item.id }
    val busy = mine.firstOrNull { it.state == "preparing" || it.state == "downloading" }
    val done = mine.filter { it.done }
    return when {
        busy != null -> busy.stateText()
        done.isNotEmpty() -> "Downloaded" + if (done.size == 1 && item.type != "Book") " (${done[0].kindText().lowercase()})" else ""
        else -> "Download"
    }
}

private fun dlDo(item: Item, ask: () -> Unit) {
    val mine = Offline.items.filter { it.id == item.id }
    when {
        mine.any { it.done || it.state == "preparing" || it.state == "downloading" } -> Engine.openList("downloads", title = "Downloads")
        item.type == "Book" -> Offline.downloadBook(item)
        Engine.watchUI -> ask()
        else -> Offline.download(item, "audio")
    }
}

/** A TalkBack action on a row (the visible button beside it is the same thing). */
private fun act(label: String, f: () -> Unit) = CustomAccessibilityAction(label) { f(); true }

/** The row's other buttons: on the screen, but not each a TalkBack stop - they're the row's actions. */
private val actionsOnly = Modifier.clearAndSetSemantics { }

/** ...and not stops for a keyboard or a TV remote either (they were landed on, and said nothing). */
private val noKeys = Modifier.focusProperties { canFocus = false }

/** Which download: the video (three sizes) or just the audio description. */
@Composable
fun DownloadChoices(item: Item, onClose: () -> Unit) {
    ChoiceDialog(
        "Download ${item.label}",
        (if (Engine.role == "watch") listOf(
            "video:original" to "The video - original quality (biggest)",
            "video:medium" to "The video - medium quality (about 1.4 GB an hour)",
            "video:small" to "The video - small (about 0.7 GB an hour)"
        ) else emptyList()) + listOf("audio:original" to "Just the audio description (about 70 MB an hour - also for the car)"),
        "", { Offline.download(item, it.substringBefore(':'), it.substringAfter(':')) }, onClose
    )
}

private fun LazyGridScope.detail(v: Engine.View) {
    val item = v.item ?: return
    full { DetailHeader(item) }
    if (item.type != "Series") return
    full { SeasonChips() }
    val eps = Engine.episodes
    when {
        Engine.seasons.isEmpty() && eps == null -> full { Text("Loading…") }
        eps == null -> full { Text("Loading…") }
        eps.isEmpty() -> full { Text("No episodes.") }
        else -> items(keyed(eps), key = { it.first }, span = { GridItemSpan(maxLineSpan) }) { EpisodeRow(it.second) }
    }
}

@Composable
private fun Pic(item: Item, land: Boolean, modifier: Modifier) {
    val src = if (land) item.thumb.ifEmpty { item.backdrop.ifEmpty { item.poster } } else item.poster
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Text(
            item.name, Modifier.align(Alignment.Center).padding(6.dp), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (src.isNotEmpty()) AsyncImage(
            model = Api.url(src) + "?w=" + (if (land) 480 else 320), contentDescription = null, imageLoader = Img.loader,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
        )
        if (item.played) Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color(0xFF52B54B), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp)
        ) { Text("✓", color = Color.White, style = MaterialTheme.typography.labelMedium) }
        else if (item.hasAd == false) Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color(0xB4000000), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp)
        ) { Text("No AD", color = Color.White, style = MaterialTheme.typography.labelSmall) }
        if (item.pct > 0 && !item.played) Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(5.dp).background(Color(0x8C000000))
        ) { Box(Modifier.fillMaxHeight().fillMaxWidth(item.pct.coerceIn(0, 100) / 100f).background(Color(0xFF52B54B))) }
    }
}

@Composable
private fun PosterCard(item: Item, land: Boolean) {
    Column(
        Modifier.fillMaxWidth()
            .clickable { Engine.openItem(item) }
            .clearAndSetSemantics {
                contentDescription = item.spoken(); role = Role.Button
                onClick { Engine.openItem(item); true }
            }
    ) {
        Pic(item, land, Modifier.fillMaxWidth().aspectRatio(if (land) 16f / 9f else 2f / 3f))
        val ep = item.type == "Episode"
        Text(
            if (ep) item.seriesName.ifEmpty { item.name } else item.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)
        )
        val sub = when {
            ep -> item.epTitle()
            item.type == "Season" -> if (item.count > 0) "${item.count} episodes" else ""
            else -> item.year
        }
        Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EpisodeRow(item: Item) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth()
                .clickable { Engine.start(item, item.resume.isNotEmpty()) }
                .clearAndSetSemantics {
                    contentDescription = item.spoken(); role = Role.Button
                    onClick { Engine.start(item, item.resume.isNotEmpty()); true }
                }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Pic(item, true, Modifier.weight(0.42f).aspectRatio(16f / 9f))
            Column(Modifier.weight(0.58f)) {
                val t = if (Engine.stack.lastOrNull()?.kind in listOf("episodes", "detail")) item.epTitle()
                else (if (item.seriesName.isNotEmpty()) item.seriesName + " - " else "") + item.epTitle()
                Text(t, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                val m = mutableListOf<String>()
                if (item.length.isNotEmpty()) m.add(item.length)
                if (item.resume.isNotEmpty()) m.add("resumes at ${item.resume}") else if (item.played) m.add(words("watched", item))
                if (item.hasAd == false) m.add("no audio description")
                Text(m.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.overview.isNotEmpty()) Text(
                    item.overview, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { Engine.start(item, item.resume.isNotEmpty(), together = true) },
                modifier = Modifier.semantics { contentDescription = "Play ${item.label} together" }
            ) { Text("Play together") }
            if (item.resume.isNotEmpty()) OutlinedButton(
                onClick = { Engine.start(item, false) },
                modifier = Modifier.semantics { contentDescription = "Start ${item.label} from the beginning" }
            ) { Text("Start over") }
            if (item.hasAd == false) RequestButton(item)
            DownloadButton(item)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeader(item: Item) {
    Column(Modifier.fillMaxWidth()) {
        if (item.backdrop.isNotEmpty()) AsyncImage(
            model = Api.url(item.backdrop) + "?w=1280", contentDescription = null, imageLoader = Img.loader,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(10.dp))
        )
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Pic(item, false, Modifier.size(width = 118.dp, height = 177.dp))
            Column {
                Text(item.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                val meta = listOf(
                    item.year,
                    if (item.type == "Series") (if (item.count > 0) "${item.count} season" + (if (item.count == 1) "" else "s") else "") else item.length,
                    item.rating, if (item.score.isNotEmpty()) "★ ${item.score}" else "", item.genres
                ).filter { it.isNotEmpty() }.joinToString(" · ")
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.hasAd == false) Text("No audio description", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (item.type == "Movie") {
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { Engine.start(item, item.resume.isNotEmpty()) }) {
                    Text(if (item.resume.isNotEmpty()) "Resume from ${item.resume}" else "Play")
                }
                OutlinedButton(onClick = { Engine.start(item, item.resume.isNotEmpty(), together = true) },
                    modifier = Modifier.semantics { contentDescription = "Play ${item.label} together" }) { Text("Play together") }
                if (item.resume.isNotEmpty()) OutlinedButton(onClick = { Engine.start(item, false) }) { Text("Start over") }
            }
        }
        FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FavButton(item)
            if (item.hasAd == false) RequestButton(item)
            if (item.type == "Movie") DownloadButton(item)
        }
        if (item.overview.isNotEmpty()) Text(item.overview, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeasonChips() {
    val ss = Engine.seasons
    if (ss.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(ss) { i, s ->
            FilterChip(selected = i == Engine.seasonIdx, onClick = { Engine.pickSeason(i) }, label = { Text(s.label) })
        }
    }
}

@Composable
private fun FavButton(item: Item) {
    OutlinedButton(
        onClick = { Engine.toggleFavorite(item) },
        modifier = Modifier.semantics {
            contentDescription = (if (item.favorite) "Remove " else "Add ") + item.label + (if (item.favorite) " from favorites" else " to favorites")
        }
    ) { Text(if (item.favorite) "Remove from favorites" else "Add to favorites") }
}

@Composable
private fun RequestButton(item: Item) {
    OutlinedButton(
        onClick = { Engine.askForAd(item) },
        modifier = Modifier.semantics {
            contentDescription = (if (item.requested) "Asked for audio description for " else "Ask for audio description for ") + item.label
        }
    ) { Text(if (item.requested) "Asked for audio description" else "Ask for audio description") }
}

@Composable
private fun RowButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
        Text(text, Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
    }
}

/** Watched / not watched, kept in Emby (a season: every episode in it). */
@Composable
private fun WatchButton(item: Item, season: Boolean = false) {
    val pl = W.isPlayed(item)
    OutlinedButton(
        onClick = { W.markPlayed(item, !pl) },
        modifier = Modifier.semantics { contentDescription = "Mark ${item.label}" + (if (season) ", every episode," else "") + words(if (pl) " as not watched" else " as watched", item) }
    ) { Text(words(if (pl) "Mark as not watched" else "Mark as watched", item)) }
}

/** The plain list - for people who only listen, for audiobooks and for requests. As on the iPhone, each row is one
 *  TalkBack stop that plays it (or opens it); its other choices are TalkBack actions (swipe up or down, or the
 *  actions menu). The buttons for them stay on the screen for anyone looking, but aren't stops of their own. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimpleRow(item: Item, v: Engine.View) {
    var dlAsk by remember { mutableStateOf(false) }
    if (dlAsk) DownloadChoices(item) { dlAsk = false }
    fun acts(vararg a: CustomAccessibilityAction?) = Modifier.semantics { customActions = a.filterNotNull() }
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        when (item.type) {
            "Request" -> Text("${item.label}: ${item.text}. Asked for on ${item.date}.", Modifier.padding(vertical = 6.dp))
            "BookSeries", "BookAuthor" -> RowButton(item.label + if (item.count > 0) ", ${item.count} book" + (if (item.count == 1) "" else "s") else "") { Engine.openItem(item) }
            "Bookmark" -> {
                val lab = "Bookmark: ${item.label}, at ${item.at}" + if (item.j.s("chapter").isNotEmpty() && !item.label.contains(item.j.s("chapter"))) ", in ${item.j.s("chapter")}" else ""
                val remove: () -> Unit = { Engine.removeBookmark(item.book, item.start); Engine.load(false) }
                RowButton(lab, acts(act("Remove the bookmark", remove))) { Engine.playBookmark(item.book, item.bookTitle, item.start) }
                OutlinedButton(onClick = remove, modifier = actionsOnly.then(noKeys)) { Text("Remove") }
            }
            "Chapter" -> {
                val n = (item.id.substringAfter("|").toIntOrNull() ?: 0) + 1
                val num = if (item.j.has("num") && !item.j.isNull("num")) item.j.optInt("num") else null
                val lab = when {
                    item.j.has("num") && num == null -> item.label                     // the credits: by name, no number
                    Regex("^(chapter|part)\\b", RegexOption.IGNORE_CASE).containsMatchIn(item.label) -> item.label
                    else -> "Chapter ${num ?: n}: ${item.label}"
                }
                RowButton("$lab, starts at ${item.at}") { Engine.openItem(item) }
            }
            "Book" -> {
                val p = mutableListOf(item.label)
                if (item.author.isNotEmpty()) p.add("by ${item.author}")
                if (item.narrator.isNotEmpty()) p.add("read by ${item.narrator}")
                if (item.series.isNotEmpty() && v.kind != "books_inseries") p.add(item.series)
                if (item.length.isNotEmpty()) p.add(item.length)
                if (item.resume.isNotEmpty()) p.add((if (item.pct > 0) "${item.pct} percent done, " else "") + "resumes at ${item.resume}")
                else if (item.finished) p.add("finished")
                val together: () -> Unit = { Engine.bookPlay(item, true, null, together = true) }
                val over: () -> Unit = { Engine.bookPlay(item, false, 0.0) }
                val chapters: () -> Unit = { Engine.push(Engine.View("books_chapters", item.id, "${item.label} chapters")) }
                val marks: () -> Unit = { Engine.push(Engine.View("books_bookmarks", item.id, "${item.label} bookmarks")) }
                val canOver = item.resume.isNotEmpty() || item.finished
                // (only the actions chosen in Settings, Titles in lists - in that order)
                val ch = Engine.listActs("books").mapNotNull<String, Pair<String, () -> Unit>> { a ->
                    when (a) {
                        "about" -> "About it" to { Engine.openAbout(item) }
                        "together" -> "Play together" to together
                        "over" -> if (canOver) "Start over" to over else null
                        "chapters" -> if (item.chapters > 1) "Chapters" to chapters else null
                        "bookmarks" -> "Bookmarks" to marks
                        "download" -> dlLabel(item) to { dlDo(item) { dlAsk = true } }
                        "finished" -> (if (item.finished) "Mark as not finished" else "Mark as finished") to { Engine.bookFinished(item, !item.finished) }
                        "delete" -> if (Engine.canDelete(item)) "Delete…" to { Engine.deleteStart(item) } else null
                        else -> null
                    }
                }
                RowButton(p.joinToString(", "), acts(*ch.map { act(it.first, it.second) }.toTypedArray())) {
                    if (Engine.opensAbout("books")) Engine.openAbout(item) else Engine.bookPlay(item, true, null)
                }
                if (ch.isNotEmpty()) FlowRow(actionsOnly, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ch.forEach { (l, f) -> OutlinedButton(onClick = f, modifier = noKeys) { Text(l) } }
                }
            }
            "Series" -> {
                val ch = Engine.listActs("video").mapNotNull<String, Pair<String, () -> Unit>> { a ->
                    when (a) {
                        "about" -> "About it" to { Engine.openAbout(item) }
                        "fav" -> (if (item.favorite) "Remove from favorites" else "Add to favorites") to { Engine.toggleFavorite(item) }
                        "ask_ad" -> if (item.hasAd == false) (if (item.requested) "Asked for audio description" else "Ask for audio description") to { Engine.askForAd(item) } else null
                        "delete" -> if (Engine.canDelete(item)) "Delete…" to { Engine.deleteStart(item) } else null
                        else -> null
                    }
                }
                RowButton(item.label + (if (item.count > 0) ", ${item.count} season" + (if (item.count == 1) "" else "s") else "") + item.adPart(),
                    acts(*ch.map { act(it.first, it.second) }.toTypedArray())) {
                    if (Engine.opensAbout("video")) Engine.openAbout(item) else Engine.push(Engine.View("seasons", item.id, "${item.label} seasons"))
                }
                if (ch.isNotEmpty()) FlowRow(actionsOnly, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ch.forEach { (l, f) -> OutlinedButton(onClick = f, modifier = noKeys) { Text(l) } }
                }
            }
            "NewEpisodes" -> RowButton("${item.label}, ${item.newEps()}") { Engine.openItem(item) }
            "Season" -> {
                val pl = W.isPlayed(item)
                val ch = Engine.listActs("video").mapNotNull<String, Pair<String, () -> Unit>> { a ->
                    when (a) {
                        "watched" -> words(if (pl) "Mark as not watched, every episode" else "Mark as watched, every episode", item) to { W.markPlayed(item, !pl) }
                        "delete" -> if (Engine.canDelete(item)) "Delete…" to { Engine.deleteStart(item) } else null
                        else -> null
                    }
                }
                RowButton(item.label + (if (item.count > 0) ", ${item.count} episode" + (if (item.count == 1) "" else "s") else "") + item.adPart() + (if (pl) words(", watched", item) else ""),
                    acts(*ch.map { act(it.first, it.second) }.toTypedArray())) {
                    Engine.push(Engine.View("episodes", item.id, v.title.removeSuffix(" seasons") + ", " + item.label))
                }
                if (ch.isNotEmpty()) FlowRow(actionsOnly, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ch.forEach { (l, f) -> OutlinedButton(onClick = f, modifier = noKeys) { Text(l) } }
                }
            }
            else -> {
                val pl = W.isPlayed(item)
                val p = mutableListOf(item.label)
                if (item.length.isNotEmpty()) p.add(item.length)
                if (item.resume.isNotEmpty() && !pl) p.add("resumes at ${item.resume}") else if (pl) p.add(words("watched", item))
                if (item.hasAd == false) p.add("no audio description")
                val fr = remember { androidx.compose.ui.focus.FocusRequester() }
                val want = Engine.focusId == item.id
                LaunchedEffect(want) { if (want) { kotlinx.coroutines.delay(400); runCatching { fr.requestFocus() }; Engine.focusId = "" } }
                val vid = item.type == "Movie" || item.type == "Episode"
                val ch = Engine.listActs("video").mapNotNull<String, Pair<String, () -> Unit>> { a ->
                    when (a) {
                        "about" -> if (vid) "About it" to { Engine.openAbout(item) } else null
                        "together" -> "Play together" to { Engine.start(item, item.resume.isNotEmpty(), together = true) }
                        "over" -> if (item.resume.isNotEmpty()) "Start over" to { Engine.start(item, false) } else null
                        "watched" -> if (vid) words(if (pl) "Mark as not watched" else "Mark as watched", item) to { W.markPlayed(item, !pl) } else null
                        "download" -> if (vid) dlLabel(item) to { dlDo(item) { dlAsk = true } } else null
                        "fav" -> if (item.type == "Movie") (if (item.favorite) "Remove from favorites" else "Add to favorites") to { Engine.toggleFavorite(item) } else null
                        "ask_ad" -> if (item.hasAd == false) (if (item.requested) "Asked for audio description" else "Ask for audio description") to { Engine.askForAd(item) } else null
                        "delete" -> if (Engine.canDelete(item)) "Delete…" to { Engine.deleteStart(item) } else null
                        else -> null
                    }
                }
                RowButton(p.joinToString(", "), Modifier.focusRequester(fr).then(acts(*ch.map { act(it.first, it.second) }.toTypedArray()))) {
                    if (vid && Engine.opensAbout("video")) Engine.openAbout(item) else Engine.start(item, item.resume.isNotEmpty())
                }
                if (ch.isNotEmpty()) FlowRow(actionsOnly, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ch.forEach { (l, f) -> OutlinedButton(onClick = f, modifier = noKeys) { Text(l) } }
                }
            }
        }
    }
}
