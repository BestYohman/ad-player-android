package com.bestyohman.adplayer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** The PC app's admin, as the app's own screens (status and the queue; more to come). Only for an admin (Settings on
 *  the PC, AD Player: Admins - "pc_admin" in /api/play/me); the PC checks it again on every call. */
object Admin {
    var open by mutableStateOf(false)
    val allowed: Boolean get() = Engine.me?.optBoolean("pc_admin", false) == true
}

private fun done(st: String) = Regex("^(Complete|Failed|Cancelled|Skipped)").containsMatchIn(st)
private fun again(st: String) = Regex("^(Skipped|Failed|Cancelled)").containsMatchIn(st)
private fun waiting(st: String) = st == "Pending" || st.startsWith("Waiting - ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminScreen() {
    var s by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf("") }
    var ask by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }   // title, text, what Yes does
    var tick by remember { mutableStateOf(0) }
    BackHandler { Admin.open = false }

    LaunchedEffect(tick) {
        while (Admin.open) {
            try {
                val d = Api.get("/api/admin/summary")
                if (d.err().isNotEmpty()) { err = d.err(); s = null } else { err = ""; s = d }
            } catch (e: ApiError) {
                err = e.message ?: "Couldn't reach the PC."
            }
            delay(3000)
        }
    }
    fun act(path: String, form: Map<String, String> = emptyMap()) {
        Engine.scope.launch {
            try {
                val d = Api.post(path, form)
                Engine.say(d.err().ifEmpty { d.s("message") })
            } catch (e: ApiError) {
                Engine.say(e.message ?: "Couldn't reach the PC.")
            }
            tick++                       // the status again straight away
        }
    }

    Column(Modifier.fillMaxSize().background(EBg).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassButton(Ic.Back, "Back to the AD Player") { Admin.open = false }
            Spacer(Modifier.width(12.dp))
            Text("Admin", color = EFg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
        }
        val d = s
        if (d == null) {
            Text(err.ifEmpty { "Loading…" }, color = EFg, fontSize = 17.sp, modifier = Modifier.padding(20.dp))
            return@Column
        }
        val queue = d.optJSONArray("queue_items").objs()
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // ---- status
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ECard).border(1.dp, ELine, RoundedCornerShape(16.dp)).padding(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Status", color = EFg, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                        val warn = d.s("backup_warn")
                        if (warn.isNotEmpty()) Text("⚠ $warn", color = EWarn, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        val now = d.s("status").ifEmpty { "?" }
                        Text(now, color = EFg, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        val pr = d.d("progress").toFloat()
                        if (pr > 0f) LinearProgressIndicator(progress = { (pr / 100f).coerceIn(0f, 1f) }, color = EGreen,
                            modifier = Modifier.fillMaxWidth().height(6.dp))
                        val cur = d.s("current_file").ifEmpty { d.s("upgrade_51") }
                        if (cur.isNotEmpty()) Text(if (d.s("current_file").isNotEmpty()) "Current: $cur" else cur, color = ESub, fontSize = 15.sp)
                        Text("Scanner: " + d.s("auto_scan_status").ifEmpty { "?" }, color = ESub, fontSize = 15.sp)
                        d.optJSONObject("av_today")?.let { a ->
                            Text("AudioVault today: ${a.i("used")} of ${a.i("limit")} (automatic ${a.i("auto_used")} of ${a.i("auto_limit")}; " +
                                "${a.i("mine_left")} left for Download now)", color = ESub, fontSize = 15.sp)
                        }
                        val sa = d.s("stop_after")
                        val saText = mapOf("stop" to "Will stop after the current file.", "close" to "Will close the app after the current file.",
                            "stopped" to "Stopped - safe to close the app.", "restart" to "Will restart the app after the current file.")[sa]
                        val rs = d.s("restart")
                        if (rs.isNotEmpty() || saText != null) Text(rs.ifEmpty { saText ?: "" }, color = EWarn, fontSize = 15.sp)
                        Text("Version ${d.s("version")} · up ${d.s("uptime")}", color = ESub, fontSize = 14.sp)
                    }
                }
            }
            // ---- buttons
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WebBtn("Start processing", main = true) { act("/api/start") }
                    WebBtn("Stop") { ask = Triple("Stop processing?", "The file being processed stops part-way and goes back in the queue.") { act("/api/stop") } }
                    val sa = d.s("stop_after")
                    WebBtn(if (sa.isNotEmpty()) "Keep going" else "Stop after the current file") { act("/api/stop_after", mapOf("mode" to if (sa.isNotEmpty()) "keep" else "stop")) }
                    WebBtn("Switch auto-scan") { act("/api/toggle_auto_scan") }
                    if (d.s("restart").isNotEmpty()) {
                        WebBtn("Restart now") { ask = Triple("Restart right now?", "A file being processed stops part-way and goes back in the queue, and anything playing through the player stops.") { act("/api/restart", mapOf("mode" to "now")) } }
                        WebBtn("Don't restart") { act("/api/restart", mapOf("mode" to "cancel")) }
                    } else {
                        WebBtn("Restart the app") { ask = Triple("Restart the app on the PC?", "It waits until nothing is being processed or playing through the player, then closes and starts again by itself. Anything waiting in the queue carries on.") { act("/api/restart", mapOf("mode" to "idle")) } }
                    }
                }
            }
            // ---- the queue
            item {
                val n = queue.count { !done(it.s("status")) }
                Text("Queue" + if (n > 0) " · $n waiting or working" else "", color = EFg, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() })
            }
            if (queue.isEmpty()) item { Text("The queue is empty.", color = ESub, fontSize = 16.sp) }
            items(queue, key = { it.s("id") }) { q ->
                val st = q.s("status"); val id = q.s("id"); val name = q.s("video")
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ECard).border(1.dp, ELine, RoundedCornerShape(14.dp)).padding(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(name, color = EFg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        if (q.s("audio").isNotEmpty()) Text(q.s("audio"), color = ESub, fontSize = 14.sp)
                        Text(st, color = if (st.startsWith("Failed")) EWarn else EGreen, fontSize = 15.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                            if (again(st)) WebBtn("Run again", label = "Run $name again") { act("/api/queue/requeue", mapOf("id" to id)) }
                            if (waiting(st) || again(st)) {
                                WebBtn("Top", label = "Move $name to the top") { act("/api/queue/move", mapOf("id" to id, "where" to "top")) }
                                WebBtn("Up", label = "Move $name up") { act("/api/queue/move", mapOf("id" to id, "where" to "up")) }
                                WebBtn("Down", label = "Move $name down") { act("/api/queue/move", mapOf("id" to id, "where" to "down")) }
                            }
                            if (!st.startsWith("Cancelling")) {
                                if (done(st)) WebBtn("Remove", label = "Remove $name from the list") { act("/api/queue/cancel", mapOf("id" to id)) }
                                else WebBtn("Cancel", label = "Cancel $name") { ask = Triple("Cancel $name?", if (waiting(st)) "It's taken out of the queue." else "It stops part-way.") { act("/api/queue/cancel", mapOf("id" to id)) } }
                            }
                        }
                    }
                }
            }
        }
    }
    ask?.let { (title, text, yes) ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { ask = null; yes() }) { Text("Yes") } },
            dismissButton = { TextButton(onClick = { ask = null }) { Text("No") } },
        )
    }
}
