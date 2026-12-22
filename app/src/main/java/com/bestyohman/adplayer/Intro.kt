package com.bestyohman.adplayer

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Skip intro: where a show's opening theme is comes from the PC (Emby finds it), for what plays on this device, alone
 *  or together. Together it skips for everyone, so only someone who controls it gets the button. */
object Intro {
    private var id = ""
    private var start = 0.0
    private var end = 0.0
    private var told = false                  // said once for each episode
    private var skipped = false               // skipped here already (going back into the opening plays it)
    private var askAt = 0L                    // when to ask the PC again (it couldn't be reached)
    private var quietUntil = 0L               // just skipped: the button stays away while it jumps

    /** The opening is playing, and this device may skip it. */
    var on by mutableStateOf(false)
        private set

    /** Settings: skipped by itself (this device only; never while playing together). */
    val auto: Boolean get() = Prefs.str("intro_auto") == "1"

    private fun playing(): String {
        val t = Engine.tg
        if (t != null) return if (t.kind == "book") "" else t.last.s("item")
        return Engine.vd?.item ?: Engine.loc?.item ?: ""
    }

    /** Every second while something plays. */
    fun tick() {
        val now = SystemClock.elapsedRealtime()
        val cur = playing()
        if (cur != id) { id = cur; start = 0.0; end = 0.0; told = false; skipped = false; askAt = now; quietUntil = 0L }
        if (id.isNotEmpty() && askAt in 1..now) { askAt = 0L; ask(id) }
        if (end <= start || !Engine.mediaReady || now < quietUntil) { on = false; return }
        val pos = Engine.headerPos().first
        val here = pos >= start && pos < end - 1.5 && Engine.tgCan
        if (here && auto && !skipped && Engine.tg == null && PlayerHolder.exo.playWhenReady) { skip(); return }
        on = here
        if (here && !told) { told = true; if (Engine.sight != "full") Engine.say("The opening is playing. Skip intro is available.") }
    }

    private fun ask(item: String) = Engine.launchSafe {
        try {
            val d = Api.get("/api/play/info?id=" + java.net.URLEncoder.encode(item, "UTF-8")).optJSONObject("intro")
            if (item == id && d != null) { start = d.d("start"); end = d.d("end") }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            if (item == id) askAt = SystemClock.elapsedRealtime() + 20_000
        }
    }

    fun skip() {
        if (end <= start) return
        skipped = true; on = false; quietUntil = SystemClock.elapsedRealtime() + 3000
        // (sound made on the go from part way: the player's own time starts there)
        val off = if (Engine.tg == null) Engine.loc?.off ?: 0.0 else 0.0
        Engine.seekTo(end - off)
        Engine.say("Opening skipped.")
    }
}
