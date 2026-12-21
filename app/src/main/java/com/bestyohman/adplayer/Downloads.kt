package com.bestyohman.adplayer

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** The listener's whole audio track, kept on the phone (the last few), so it plays without the network. */
object Downloads {
    private lateinit var dir: File

    // One download of a file at a time (the piece played and the one fetched ahead could both write the same part,
    // and it came out mixed up): the second waits, then finds it done.
    private val busy = java.util.concurrent.ConcurrentHashMap<String, Mutex>()
    private suspend fun <T> one(f: File, block: suspend () -> T): T = busy.getOrPut(f.path) { Mutex() }.withLock { block() }

    /** The PC's answer to "the rest from here" when the part already holds it all (or more): the part was finished but
     *  not yet named as done, or isn't this file - it was asked for that way at every try, and never finished. */
    private const val PAST_END = 416

    fun init(c: Context) {
        if (::dir.isInitialized) return
        dir = File(c.applicationContext.cacheDir, "listen").apply { mkdirs() }
        // half-fetched ones left from before (more than a day old): never carried on, so they go
        val d = dir
        disk.execute {
            val old = System.currentTimeMillis() - 24 * 3600_000L
            try { d.listFiles()?.filter { it.isFile && it.name.endsWith(".part") && it.lastModified() < old }?.forEach { it.delete() } } catch (e: Exception) { }
        }
    }

    /** Downloads [url] as [name] (carrying on where it stopped if the connection dropped). Null if it didn't finish. */
    suspend fun get(url: String, name: String): File? = one(File(dir, name)) { withContext(Dispatchers.IO) {
        val f = File(dir, name)
        if (f.exists() && f.length() > 1000) { f.setLastModified(System.currentTimeMillis()); return@withContext f }
        val tmp = File(dir, "$name.part")
        try {
            val have = if (tmp.exists()) tmp.length() else 0L
            val rb = Request.Builder().url(url)
            if (have > 0) rb.header("Range", "bytes=$have-")
            Api.http.newCall(rb.build()).execute().use { r ->
                if (r.code == PAST_END) { tmp.delete(); return@withContext null }    // (starts again next time)
                if (!r.isSuccessful) return@withContext null
                val body = r.body ?: return@withContext null
                val append = have > 0 && r.code == 206
                FileOutputStream(tmp, append).use { out -> body.byteStream().copyTo(out, 64 * 1024) }
            }
            if (tmp.length() < 1000) return@withContext null
            if (!tmp.renameTo(f)) return@withContext null
            prune()
            f
        } catch (e: IOException) {
            null                       // the part kept so far is used next time
        }
    } }

    /** Downloads [url] to [f] (carrying on where it stopped). Null if it didn't finish. */
    /** [stop]: asked between chunks - true stops it (what it has is kept, and the next fetch carries on from there). */
    suspend fun fetch(url: String, f: File, stop: () -> Boolean = { false }): File? = one(f) { withContext(Dispatchers.IO) {
        if (f.exists() && f.length() > 1000) { f.setLastModified(System.currentTimeMillis()); return@withContext f }
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, f.name + ".part")
        try {
            val have = if (tmp.exists()) tmp.length() else 0L
            val rb = Request.Builder().url(url)
            if (have > 0) rb.header("Range", "bytes=$have-")
            Api.http.newCall(rb.build()).execute().use { r ->
                if (r.code == PAST_END) { tmp.delete(); return@withContext null }    // (starts again next time)
                if (!r.isSuccessful) return@withContext null
                val body = r.body ?: return@withContext null
                var stopped = false
                FileOutputStream(tmp, have > 0 && r.code == 206).use { out ->
                    val inp = body.byteStream(); val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (stop()) { stopped = true; break }
                        val n = inp.read(buf); if (n < 0) break
                        out.write(buf, 0, n)
                    }
                }
                if (stopped) return@withContext null
            }
            if (tmp.length() < 1000 || !tmp.renameTo(f)) return@withContext null
            f
        } catch (e: IOException) { null }
    } }

    /** A book's pieces, kept on the phone while it's played (the piece it's on, and the next few). */
    fun bookDir(bookId: String): File = File(dir.parentFile, "bookparts/" + bookId.replace(Regex("[^\\w-]"), "_"))

    /** A piece of a book on the phone - named after its address, which says which file of the book it's from and at
     *  what quality: an upgraded book, or another quality, never plays an old piece (it was "6.m4a" whatever it held,
     *  and a book upgraded to Atmos played its old pieces in stereo up to where it hadn't fetched yet). */
    fun bookPart(bookId: String, i: Int, url: String): File {
        val h = java.security.MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).take(6).joinToString("") { "%02x".format(it) }
        return File(bookDir(bookId), "$i-$h." + url.substringBefore('?').substringAfterLast('.', "mp3").take(4))
    }

    /** Only the book being played keeps its pieces - and only the pieces it has now (not an older file's or quality's). */
    fun keepOnlyBook(bookId: String, urls: List<String> = emptyList()) {
        val keep = bookDir(bookId)
        keep.parentFile?.listFiles()?.forEach { if (it != keep) it.deleteRecursively() }
        if (urls.isNotEmpty()) {
            val names = urls.mapIndexed { i, u -> bookPart(bookId, i, u).name }.toSet()
            keep.listFiles()?.forEach { if (it.name.removeSuffix(".part") !in names) it.delete() }
        }
    }

    private fun prune() {
        val files = dir.listFiles()?.filter { it.name.endsWith(".m4a") }?.sortedByDescending { it.lastModified() } ?: return
        files.drop(4).forEach { it.delete() }
    }
}
