package app.collections.host

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/** Wakes up for every incoming SMS. The message is read here on the phone; only a found payment is uploaded. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(i) ?: return
        Prefs.setLastBroadcast(c, System.currentTimeMillis())
        val bySender = LinkedHashMap<String, StringBuilder>()
        for (p in parts) bySender.getOrPut(p.originatingAddress ?: "") { StringBuilder() }.append(p.messageBody ?: "")
        for ((sender, body) in bySender) SmsPipeline.handle(c, sender, body.toString())
    }
}

/** Keeps listening after the phone restarts or the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Prefs.svcOn(c) && Prefs.paired(c)) ListenerService.start(c)
        if (Prefs.paired(c)) TickWorker.schedule(c)
    }
}

/**
 * A small always-on service. It watches the message inbox for new messages, which keeps working
 * even on phones that do not deliver the normal "message received" signal to apps.
 */
class ListenerService : Service() {
    private var obs: ContentObserver? = null
    private val h = Handler(Looper.getMainLooper())
    private val scan = Runnable {
        Thread {
            try {
                val r = InboxScanner.scanNew(this)
                if (r.payments > 0) Prefs.log(this, "inbox", "watcher found ${r.payments} payment(s), ${r.added} added", false)
            } catch (_: Exception) {}
        }.start()
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        val ch = NotificationChannel("listen", "Payment listening", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = NotificationCompat.Builder(this, "listen")
            .setSmallIcon(R.drawable.ic_stat).setContentTitle("Listening for payments")
            .setContentText("Payment messages from your chosen senders are being recorded.")
            .setContentIntent(open).setOngoing(true).setPriority(NotificationCompat.PRIORITY_LOW).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(7, n)
        val o = object : ContentObserver(h) {
            override fun onChange(selfChange: Boolean) { h.removeCallbacks(scan); h.postDelayed(scan, 1500) }
        }
        obs = o
        contentResolver.registerContentObserver(Uri.parse("content://sms"), true, o)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        obs?.let { contentResolver.unregisterContentObserver(it) }
        super.onDestroy()
    }

    companion object {
        @Volatile var running = false
        fun start(c: Context) {
            try { ContextCompat.startForegroundService(c, Intent(c, ListenerService::class.java)); Prefs.setSvc(c, true) } catch (_: Exception) {}
        }
        fun stop(c: Context) { Prefs.setSvc(c, false); c.stopService(Intent(c, ListenerService::class.java)) }
    }
}
