package app.collections.host

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.telephony.SmsManager
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

fun Context.has(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

/** One place that turns a message into a recorded payment: live receiver, inbox scan and watcher all use this. */
object SmsPipeline {
    /** Used by the live receiver. Parses on the phone and queues an upload of just the facts. */
    fun handle(c: Context, sender: String, body: String): String {
        if (!Prefs.paired(c)) return Prefs.log(c, sender, "not used: this phone is not connected yet")
        if (!Prefs.matches(c, sender)) return Prefs.log(c, sender, "ignored: sender is not on your list")
        val rec = Parser.parse(sender, body) ?: return Prefs.log(c, sender, "not a payment message, so it stays on this phone")
        val kes = rec.amount.toLong()
        Prefs.log(c, sender, if (rec.review) "possible payment of KES $kes, sent for you to check" else "payment of KES $kes found, sending")
        enqueue(c, sender, listOf(rec))
        return "ok"
    }

    fun enqueue(c: Context, sender: String, recs: List<Rec>) {
        val data = Data.Builder().putString("sender", sender).putString("records", JSONArray(recs.map { it.toJson() }).toString()).build()
        val req = OneTimeWorkRequestBuilder<UploadWorker>()
            .setInputData(data)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(c).enqueue(req)
    }

    fun upload(c: Context, sender: String, recs: List<Rec>): Api.Res =
        Api.call(c, "POST", "/api/device/records", JSONObject().put("sender", sender).put("records", JSONArray(recs.map { it.toJson() })).toString(), Prefs.token(c))
}

class UploadWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        val c = applicationContext
        val sender = inputData.getString("sender") ?: ""
        val body = JSONObject().put("sender", sender).put("records", JSONArray(inputData.getString("records") ?: "[]"))
        return try {
            val r = Api.call(c, "POST", "/api/device/records", body.toString(), Prefs.token(c))
            when {
                r.ok -> {
                    val o = r.obj()
                    Prefs.log(c, sender, "done: ${o.optInt("added")} added, ${o.optInt("matched")} names filled, ${o.optInt("duplicate")} already recorded", false)
                    Prefs.setNote(c, "Last payment from $sender reached the server")
                    Result.success()
                }
                r.code == 401 -> { Prefs.log(c, sender, "server does not recognise this phone. Set it up again", false); Result.failure() }
                r.code == 409 -> { Prefs.log(c, sender, "no collection yet. Create one in the app", false); retryOrStop() }
                else -> { Prefs.log(c, sender, "server answered ${r.code}, will retry", false); retryOrStop() }
            }
        } catch (e: Exception) {
            Prefs.log(c, sender, "could not reach the server, will retry", false)
            retryOrStop()
        }
    }
    private fun retryOrStop(): Result = if (runAttemptCount >= 30) Result.failure() else Result.retry()
}

data class ScanResult(val looked: Int, val fromSenders: Int, val payments: Int, val added: Int, val error: String = "")

/** Reads the phone's message inbox directly, so payments are found even if a live message was missed. */
object InboxScanner {
    private val URI = Uri.parse("content://sms/inbox")

    fun canRead(c: Context) = c.has(Manifest.permission.READ_SMS)

    /** Looks back [days] days and uploads every payment it finds. The server skips ones it already has. */
    fun scan(c: Context, days: Int): ScanResult {
        val since = (System.currentTimeMillis() - days * 86400000L).toString()
        val r = run(c, "date > ?", arrayOf(since), "date DESC", 500, false)
        Prefs.setLastScan(c, if (r.error.isNotEmpty()) "Could not scan: ${r.error}" else "Looked at ${r.looked} messages, ${r.fromSenders} from your senders, ${r.payments} payments found, ${r.added} newly added")
        return r
    }

    /** Only messages newer than the last one handled. Used by the background watcher. */
    fun scanNew(c: Context): ScanResult = run(c, "_id > ?", arrayOf(Prefs.lastSmsId(c).toString()), "_id ASC", 100, true)

    /** Remembers where the inbox is now, so only new messages are handled from here on. */
    fun markNow(c: Context) {
        if (!canRead(c)) return
        try {
            c.contentResolver.query(URI, arrayOf("_id"), null, null, "_id DESC")?.use { if (it.moveToFirst()) Prefs.setLastSmsId(c, it.getLong(0)) }
        } catch (e: Exception) { /* ignore */ }
    }

    private fun run(c: Context, sel: String, args: Array<String>, order: String, limit: Int, advance: Boolean): ScanResult {
        if (!canRead(c)) return ScanResult(0, 0, 0, 0, "No permission to read messages")
        if (!Prefs.paired(c)) return ScanResult(0, 0, 0, 0, "This phone is not connected yet")
        var looked = 0
        var from = 0
        var maxId = Prefs.lastSmsId(c)
        val recs = ArrayList<Rec>()
        try {
            c.contentResolver.query(URI, arrayOf("_id", "address", "body", "date"), sel, args, order)?.use { cur ->
                while (cur.moveToNext() && looked < limit) {
                    looked++
                    val id = cur.getLong(0)
                    val addr = cur.getString(1) ?: ""
                    val body = cur.getString(2) ?: ""
                    if (id > maxId) maxId = id
                    if (!Prefs.matches(c, addr)) continue
                    from++
                    Parser.parse(addr, body)?.let { recs.add(it) }
                }
            }
        } catch (e: Exception) {
            return ScanResult(looked, from, recs.size, 0, e.message ?: "Could not read messages")
        }
        var added = 0
        var err = ""
        for (chunk in recs.chunked(20)) {
            val r = try { SmsPipeline.upload(c, "inbox", chunk) } catch (e: Exception) { Api.Res(-1, "") }
            if (r.ok) added += r.obj().optInt("added") else err = if (r.code == -1) "Could not reach the server" else "Server answered ${r.code}"
        }
        if (advance && err.isEmpty()) Prefs.setLastSmsId(c, maxId)
        return ScanResult(looked, from, recs.size, added, err)
    }
}

/** Sends queued texts (reminders, thank-yous) from this phone's SIM. */
object OutboxSender {
    @Synchronized
    fun runOnce(c: Context): Int {
        if (Prefs.sp(c).getBoolean("relay", false) || !Prefs.paired(c) || !c.has(Manifest.permission.SEND_SMS)) return 0
        val r = Api.call(c, "GET", "/api/device/outbox", null, Prefs.token(c))
        if (!r.ok) return 0
        val items = r.obj().optJSONArray("items") ?: return 0
        @Suppress("DEPRECATION")
        val sms = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
        var sent = 0
        for (k in 0 until items.length()) {
            val o = items.getJSONObject(k)
            val ok = try {
                sms.sendMultipartTextMessage("+" + o.getString("to").removePrefix("+"), null, sms.divideMessage(o.getString("text")), null, null)
                true
            } catch (e: Exception) { false }
            Api.call(c, "POST", "/api/device/outbox/ack", JSONObject().put("id", o.getString("id")).put("ok", ok).toString(), Prefs.token(c))
            if (ok) sent++
            Thread.sleep(2500) // go gently: carriers and Android may block rapid bulk sending
        }
        if (sent > 0) Prefs.setNote(c, "Sent $sent text message(s)")
        return sent
    }
}

/** Runs about every 15 minutes: catches any messages the live receiver missed, and sends queued texts. */
class TickWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        try { InboxScanner.scanNew(applicationContext) } catch (_: Exception) {}
        try { OutboxSender.runOnce(applicationContext) } catch (_: Exception) {}
        return Result.success()
    }
    companion object {
        fun schedule(c: Context) {
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("tick", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<TickWorker>(15, TimeUnit.MINUTES).build())
        }
    }
}
