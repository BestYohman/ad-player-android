package com.bestyohman.adplayer

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

/** Files sent from the phone to an admin screen ("upload" in what the PC sends), in pieces: one that doesn't arrive is
 *  sent again, so a described video of many GB gets there over a poor connection too. */
object AdminUpload {
    private const val PIECE = 6 * 1024 * 1024
    var text by mutableStateOf("")
        private set
    var part by mutableStateOf(0f)
        private set
    var busy by mutableStateOf(false)
        private set
    /** goes up when something was sent: the screen looks again */
    var sent by mutableStateOf(0)
        private set
    private var job: Job? = null

    fun stop() { job?.cancel() }

    fun start(ctx: android.content.Context, uris: List<Uri>, post: String, form: Map<String, String>) {
        if (busy || uris.isEmpty()) return
        busy = true
        job = Engine.scope.launch {
            val bad = mutableListOf<String>()
            try {
                uris.forEachIndexed { n, u ->
                    val e = try { one(ctx, u, post, form, if (uris.size > 1) ", ${n + 1} of ${uris.size}" else "") } catch (x: ApiError) { x.message ?: "it couldn't be sent" }
                        catch (x: java.io.IOException) { "it couldn't be read" } catch (x: SecurityException) { "it couldn't be read" }
                    if (e.isNotEmpty()) bad.add(e)
                    sent++
                }
                text = (if (bad.size < uris.size) "Sent. " else "") + bad.joinToString(" ")
            } finally {
                if (job?.isCancelled == true) text = "Stopped."
                busy = false
                if (text.isNotEmpty()) Engine.say(text)
            }
        }
    }

    private fun piece(s: InputStream): ByteArray {
        val b = ByteArray(PIECE)
        var n = 0
        while (n < PIECE) { val r = s.read(b, n, PIECE - n); if (r < 0) break; n += r }
        return if (n == PIECE) b else b.copyOf(n)
    }

    /** "" when it arrived, else what went wrong. */
    private suspend fun one(ctx: android.content.Context, u: Uri, post: String, form: Map<String, String>, which: String): String {
        val cr = ctx.contentResolver
        var name = u.lastPathSegment ?: "file"; var size = 0L
        withContext(Dispatchers.IO) {
            cr.query(u, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { i -> c.getString(i)?.let { name = it } }
                    c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { size = c.getLong(it) }
                }
            }
        }
        text = "Sending $name$which."; part = 0f
        val up = java.util.UUID.randomUUID().toString().replace("-", "")
        val args = (form + mapOf("up" to up, "name" to name, "size" to size.toString())).entries.joinToString("&") { "${it.key}=${Uri.encode(it.value)}" }
        var at = 0L; var tries = 0
        var s = withContext(Dispatchers.IO) { cr.openInputStream(u) } ?: return "$name couldn't be read."
        try {
            var now = withContext(Dispatchers.IO) { piece(s) }
            var next = withContext(Dispatchers.IO) { piece(s) }
            while (true) {
                val d = try { Api.postPiece("$post?$args&at=$at" + if (next.isEmpty()) "&last=1" else "", now) }
                    catch (e: ApiError) { if (++tries > 6) return "$name couldn't be sent: ${e.message}"; delay(2000L * tries); continue }
                tries = 0
                if (d.err().isNotEmpty()) return "$name: ${d.err()}"
                if (d.optBoolean("ok")) return ""
                val have = d.optLong("have", -1L)
                if (have == at + now.size) {
                    at = have; now = next
                    next = withContext(Dispatchers.IO) { if (now.isEmpty()) now else piece(s) }
                } else {
                    // (the PC has another part of it - a piece whose answer was lost, or it started again: on from there)
                    if (have < 0 || ++tries > 6) return "$name couldn't be sent."
                    withContext(Dispatchers.IO) {
                        s.close()
                        s = cr.openInputStream(u) ?: throw java.io.IOException()
                        var skip = have
                        while (skip > 0) { val k = s.skip(skip); if (k <= 0) { if (s.read() < 0) break; skip-- } else skip -= k }
                        at = have; now = piece(s); next = piece(s)
                    }
                }
                if (size > 0) part = (at.toFloat() / size).coerceIn(0f, 1f)
            }
        } finally { try { s.close() } catch (e: Exception) { } }
    }
}
