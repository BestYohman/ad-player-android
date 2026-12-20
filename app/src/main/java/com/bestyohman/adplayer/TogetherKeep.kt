package com.bestyohman.adplayer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager

/** Keeps the app running from starting or joining playing together until leaving it - also while nothing plays yet
 *  (waiting for the others), when Android would otherwise freeze an app in the background: then its beats stop, the
 *  others start without this phone, and it only catches up when the app is opened again. A quiet notification says
 *  what it is and how it's going, with Leave. */
class TogetherKeep : Service() {
    companion object {
        // its own channel, quiet: not the invitations' (heads-up) - Android keeps a channel's loudness as first made
        private const val CHANNEL = "together_on"
        private const val ID = 4209
        private const val LEAVE = "com.bestyohman.adplayer.TOGETHER_LEAVE"

        fun start(c: Context) {
            try {
                val i = Intent(c, TogetherKeep::class.java)
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            } catch (e: Exception) { }
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private var wifi: WifiManager.WifiLock? = null
    private var wake: PowerManager.WakeLock? = null
    private var shown = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Playing together", NotificationManager.IMPORTANCE_LOW))
        try {
            wifi = (applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager)
                .createWifiLock(if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF, "adplayer-together")
                .apply { setReferenceCounted(false); acquire() }
        } catch (e: Exception) { }
        try {
            wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "adplayer:together")
                .apply { setReferenceCounted(false); acquire(12 * 3600 * 1000L) }
        } catch (e: Exception) { }
    }

    private fun texts(): Pair<String, String> {
        val t = Engine.tg ?: return "Playing together" to ""
        val title = t.last.s("title")
        val st = t.last.s("status").ifEmpty { Engine.status().text }
        return (if (title.isNotEmpty()) "Playing together: $title" else "Playing together") to st
    }

    private fun note(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val leave = PendingIntent.getService(this, 1, Intent(this, TogetherKeep::class.java).setAction(LEAVE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val (title, text) = texts()
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(this)
        @Suppress("DEPRECATION")
        return b.setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Leave", leave).build())
            .build()
    }

    /** Every few seconds: the notification follows how it's going; gone once this phone isn't playing together. */
    private val follow = object : Runnable {
        override fun run() {
            if (Engine.tg == null) { stopSelf(); return }
            val (a, b) = texts()
            if (a + b != shown) {
                shown = a + b
                try { getSystemService(NotificationManager::class.java).notify(ID, note()) } catch (e: Exception) { }
            }
            main.postDelayed(this, 3000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            else startForeground(ID, note())
        } catch (e: Exception) { stopSelf(); return START_NOT_STICKY }
        if (intent?.action == LEAVE) { main.post { Engine.tgLeave(false) }; stopSelf(); return START_NOT_STICKY }
        main.removeCallbacks(follow)
        main.postDelayed(follow, 3000)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        main.removeCallbacks(follow)
        try { wifi?.release() } catch (e: Exception) { }
        try { wake?.release() } catch (e: Exception) { }
        super.onDestroy()
    }
}
