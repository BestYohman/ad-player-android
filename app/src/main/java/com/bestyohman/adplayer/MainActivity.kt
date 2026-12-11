package com.bestyohman.adplayer

import android.Manifest
import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.launch

private var netWatched = false

class MainActivity : ComponentActivity() {
    private var controller: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Prefs.init(applicationContext)
        PlayerHolder.init(applicationContext)
        Img.init(applicationContext)
        Downloads.init(applicationContext)
        Offline.init(applicationContext)
        Update.init(applicationContext)
        Engine.scope.launch { Update.check() }                  // a newer version on GitHub? (at most every 6 hours)
        watchNetwork()
        Engine.announcer = { t ->
            @Suppress("DEPRECATION")
            window.decorView.announceForAccessibility(t)
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        Engine.isTv = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) ||
            (getSystemService(android.app.UiModeManager::class.java)?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION)
        setContent { AppTheme { AppRoot(this) } }
        if (Engine.screen == "boot" || Engine.me == null) Engine.boot()
        if (savedInstanceState == null) {                       // (turning the phone makes the page again: the link was already handled)
            openLink(intent)
            voiceSearch(intent)
            joinFrom(intent)
            castFrom(intent)
        }
        TvLink.start(applicationContext)                        // a TV: ready to be played on from a phone
    }

    /** adplayer://cast?... - a phone sent something to this TV (opened by the TV's line to the PC). */
    private fun castFrom(intent: android.content.Intent?) {
        val u = intent?.data ?: return
        if (u.scheme != "adplayer" || u.host != "cast") return
        intent.data = null                                      // (not played again when the app is opened again)
        Engine.castPlay(u)
    }

    /** "Hey Google, play ... on AD Player": the best match on the PC, played where it plays now. */
    private fun voiceSearch(intent: android.content.Intent?) {
        if (intent?.action != android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) return
        val q = intent.getStringExtra(android.app.SearchManager.QUERY) ?: ""
        intent.action = android.content.Intent.ACTION_MAIN          // (not again if the app is opened again)
        Engine.voiceSearch(q)
    }

    /** adplayer://open?kind=item&id=...&extra=Series - opens a page of the watch app (used for the screenshots;
     *  test builds only). A link with bad data is ignored. */
    private fun openLink(intent: android.content.Intent?) {
        if (!BuildConfig.DEBUG) return
        val u = intent?.data ?: return
        if (u.scheme != "adplayer" || u.host != "open") return
        val kind = u.getQueryParameter("kind") ?: return
        if (kind == "book" && (try { org.json.JSONObject(u.getQueryParameter("extra") ?: "").optString("id") } catch (e: Exception) { "" }).isEmpty()) return
        W.player = false
        when (kind) {
            "home", "search", "downloads", "movies" -> W.openTab(kind)
            "books" -> W.openTab("books", Page("books"))
            "favorites" -> W.openTab("home", Page("favorites"))
            "settings" -> W.openTab("you", Page("settings"))
            else -> W.go(Page(kind, u.getQueryParameter("id") ?: "", u.getQueryParameter("title") ?: "", u.getQueryParameter("extra") ?: ""))
        }
    }

    /** The notification's Join button: join now, or as soon as the app has signed in. */
    private fun joinFrom(intent: android.content.Intent?) {
        if (intent?.data?.scheme != "adplayer" || intent.data?.host != "join") return
        val r = intent.data?.getQueryParameter("room") ?: return
        intent.data = null                                      // (not joined again when the app is opened again)
        if (r.isEmpty()) return
        if (Engine.screen == "main") { TogetherNote.cancel(r); Engine.tgJoin(r) } else Engine.joinWhenReady = r
    }

    /** A TV's keyboard can come back by itself when the app comes back: it's closed unless a text box is being typed in. */
    fun hideKeyboard() {
        if (!Engine.isTv) return
        try {
            val imm = getSystemService(android.view.inputmethod.InputMethodManager::class.java)
            val f = currentFocus
            if (f !is android.widget.EditText) imm?.hideSoftInputFromWindow(window.decorView.windowToken, 0)
        } catch (e: Exception) { }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        window.decorView.postDelayed({ hideKeyboard() }, 400)
        // a "play together" notification (adplayer://join): show the Join button straight away
        if (intent.data?.scheme == "adplayer" && intent.data?.host == "join") Engine.scope.launch { try { Engine.pollInvites() } catch (e: Exception) { } }
        castFrom(intent)
        joinFrom(intent)
        openLink(intent)
        voiceSearch(intent)
    }

    override fun onDestroy() {
        if (isFinishing || !isChangingConfigurations) Engine.announcer = null   // (it holds this page; a new one sets its own)
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        Engine.foreground = true
        Cast.init(applicationContext); Cast.discover(true)
        Dlna.init(applicationContext)
        if (Engine.screen == "main") Engine.recheckAddress()
        // connecting starts the playback service, which keeps playing with the screen off
        controller = MediaController.Builder(this, SessionToken(this, ComponentName(this, PlaybackService::class.java))).buildAsync()
    }

    override fun onStop() {
        Engine.foreground = false
        Cast.discover(false)
        controller?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onStop()
    }

    /** Tells the player when the phone finds a network again, and whether it's mobile data (for Auto video quality). */
    private fun watchNetwork() {
        if (netWatched) return
        netWatched = true
        val cm = applicationContext.getSystemService(ConnectivityManager::class.java) ?: return
        fun mobile(n: Network?): Boolean =
            cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        Engine.onMobileData = mobile(cm.activeNetwork)
        Engine.watchHome()
        try {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val m = mobile(network)
                    Engine.scope.launch { Engine.networkBack(m) }
                }
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    val m = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                    val was = Engine.onMobileData
                    Engine.onMobileData = m
                    // Wi-Fi to mobile data (or back) on the same default network: which address, again
                    if (m != was) Engine.scope.launch { Engine.recheckAddress() }
                }
                override fun onLost(network: Network) {
                    // the Wi-Fi went (out of the house): which address, again, once Android has the next network
                    Engine.scope.launch { kotlinx.coroutines.delay(1500); Engine.onMobileData = mobile(cm.activeNetwork); Engine.recheckAddress() }
                }
            })
        } catch (e: Exception) { }
    }

    /** The watch app's player: without the phone's bars (it turns with the phone). */
    fun playerMode(on: Boolean) {
        val ctl = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ctl.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    /** The player's turn button: sideways, or back to however the phone is held. */
    fun toggleLandscape() {
        requestedOrientation = if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    /** Full screen video: sideways, without the phone's bars. */
    fun setFullscreen(on: Boolean) {
        val ctl = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ctl.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(primary = Color(0xFF8AB4F8), secondary = Color(0xFF52B54B))
        else lightColorScheme(primary = Color(0xFF0B57D0), secondary = Color(0xFF2E7D32)),
        content = content
    )
}
