package app.collections.host

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** All the app's state and every call to the server. Screens only read from here and call its functions. */
class Vm(app: Application) : AndroidViewModel(app) {
    private val ctx: Context get() = getApplication<Application>().applicationContext

    var signedIn by mutableStateOf(Prefs.user(app).isNotEmpty())
    var server by mutableStateOf(Prefs.server(app))
    var me by mutableStateOf<Me?>(null)
    var cols by mutableStateOf<List<Col>>(emptyList())
    var sel by mutableStateOf("")
    var people by mutableStateOf<List<Person>>(emptyList())
    var pays by mutableStateOf<List<Pay>>(emptyList())
    var loaded by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var error by mutableStateOf("")
    var toast by mutableStateOf<String?>(null)
    var offline by mutableStateOf(false)
    var tab by mutableIntStateOf(0)
    var sub by mutableStateOf<String?>(null)
    var receipt by mutableStateOf<Pay?>(null)
    var shareOpen by mutableStateOf(false)
    var tick by mutableIntStateOf(0)
    var scanning by mutableStateOf(false)

    val col: Col? get() = cols.firstOrNull { it.id == sel }
    val publicUrl: String get() = (me?.publicUrl?.ifEmpty { null } ?: server).trimEnd('/')
    fun payLink(c: Col) = "$publicUrl/c/${c.slug}"
    fun regLink(c: Col) = "$publicUrl/r/${c.slug}"
    private fun say(t: String) { toast = t }

    suspend fun req(method: String, path: String, body: JSONObject? = null): Api.Res = withContext(Dispatchers.IO) {
        try {
            Api.call(ctx, method, path, body?.toString(), Prefs.user(ctx)).also { offline = false }
        } catch (e: Exception) {
            offline = true
            Api.Res(-1, """{"error":"Could not reach the server. Check your connection and the server address."}""")
        }
    }
    private fun msgOf(r: Api.Res, fallback: String) = r.obj().str("error").ifEmpty { fallback }

    // ---- sign in ----
    var lost by mutableStateOf(0)
    fun recover(email: String, code: String, password: String) {
        viewModelScope.launch {
            busy = true; error = ""
            Prefs.saveServer(ctx, server)
            val body = JSONObject().put("email", email.trim()).put("code", code.trim()).put("password", password)
            val r = withContext(Dispatchers.IO) { try { Api.call(ctx, "POST", if (lost == 1) "/api/auth/forgot" else "/api/auth/reset", body.toString(), null) } catch (e: Exception) { null } }
            busy = false
            if (r == null || !r.ok) error = if (r == null) "Could not reach the server" else msgOf(r, "That did not work")
            else if (lost == 1) lost = 2 else { lost = 0; say("Password changed. Sign in with it.") }
        }
    }
    fun signIn(email: String, password: String, register: Boolean, name: String, wa: String) {
        viewModelScope.launch {
            busy = true; error = ""
            Prefs.saveServer(ctx, server)
            val body = JSONObject().put("email", email.trim()).put("password", password).put("name", name.trim()).put("waNumber", wa.trim())
            val r = withContext(Dispatchers.IO) {
                try { Api.call(ctx, "POST", if (register) "/api/auth/register" else "/api/auth/login", body.toString(), null) }
                catch (e: Exception) { Api.Res(-1, """{"error":"Could not reach the server. Check the address and your connection."}""") }
            }
            busy = false
            if (r.ok) { Prefs.saveUser(ctx, r.obj().str("token")); signedIn = true; load() } else error = msgOf(r, "Could not sign in")
        }
    }
    fun signOut() {
        ListenerService.stop(ctx); Prefs.signOut(ctx)
        signedIn = false; me = null; cols = emptyList(); sel = ""; people = emptyList(); pays = emptyList(); loaded = false; sub = null; tab = 0
    }

    // ---- loading ----
    fun reload() { viewModelScope.launch { load() } }
    suspend fun load() {
        val m = req("GET", "/api/me")
        if (m.code == 401) { signOut(); return }
        if (m.ok) me = m.obj().toMe()
        val cs = req("GET", "/api/collections")
        if (cs.ok) {
            cols = cs.arr().objs().map { it.toCol() }
            if (sel.isEmpty() || cols.none { it.id == sel }) sel = cols.firstOrNull()?.id ?: ""
        }
        loadCollection()
    }
    suspend fun loadCollection() {
        if (sel.isEmpty()) { people = emptyList(); pays = emptyList(); loaded = true; return }
        val id = sel
        val p = req("GET", "/api/collections/$id/people")
        val y = req("GET", "/api/collections/$id/payments")
        if (id != sel) return
        if (p.ok) people = p.arr().objs().map { it.toPerson() }
        if (y.ok) pays = y.arr().objs().map { it.toPay() }
        val h = req("GET", "/api/collections/$id/history")
        val m = req("GET", "/api/collections/$id/sms")
        if (id != sel) return
        history = if (h.ok) h.arr().objs() else emptyList()
        smsLog = if (m.ok) m.obj().optJSONArray("log")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: emptyList() else emptyList()
        loaded = true
    }
    suspend fun refreshQuiet() { if (signedIn && !busy) load() }
    fun select(id: String) { sel = id; loaded = false; people = emptyList(); pays = emptyList(); viewModelScope.launch { loadCollection() } }

    // ---- collections ----
    fun create(title: String, target: String, mode: String, payTo: String, amounts: String, onDone: () -> Unit) {
        viewModelScope.launch {
            busy = true; error = ""
            val list = JSONArray(); if (mode == "stk") amounts.split(Regex("[ ,]+")).mapNotNull { it.toLongOrNull() }.forEach { list.put(it) }
            val body = JSONObject().put("title", title.trim()).put("target", target.trim().toLongOrNull() ?: 0).put("mode", mode).put("payTo", payTo.trim())
                .put("amounts", list).put("allowCustom", true)
            val r = req("POST", "/api/collections", body)
            busy = false
            if (r.ok) { val id = r.obj().str("id"); load(); sel = id; loadCollection(); say("Collection created"); onDone() } else error = msgOf(r, "Could not create it")
        }
    }
    fun setActive(on: Boolean) {
        val c = col ?: return
        viewModelScope.launch { val r = req("PATCH", "/api/collections/${c.id}", JSONObject().put("active", on)); if (r.ok) { load(); say(if (on) "Reopened" else "Closed") } else say(msgOf(r, "Could not change it")) }
    }
    fun setTheme(k: String) {
        val c = col ?: return
        viewModelScope.launch { val r = req("PATCH", "/api/collections/${c.id}", JSONObject().put("theme", k)); if (r.ok) load() else say(msgOf(r, "Could not change it")) }
    }
    fun addCash(name: String, phone: String, amount: String) {
        val c = col ?: return
        viewModelScope.launch { val r = req("POST", "/api/collections/${c.id}/cash", JSONObject().put("name", name.trim()).put("phone", phone.trim()).put("amount", amount.toLongOrNull() ?: 0L)); if (r.ok) { load(); say("Cash recorded") } else say(msgOf(r, "Could not record it")) }
    }
    var history by mutableStateOf<List<JSONObject>>(emptyList())
    var smsLog by mutableStateOf<List<JSONObject>>(emptyList())
    fun editMember(x: Person, reg: String, phone: String) {
        val c = col ?: return
        val body = JSONObject().put("paymentIds", JSONArray(x.paymentIds)).put("pledgeIds", JSONArray(x.pledgeIds)).put("regName", reg.trim()).put("phone", phone.trim())
        viewModelScope.launch { val r = req("PATCH", "/api/collections/${c.id}/people", body); if (r.ok) { loadCollection(); say("Saved") } else say(msgOf(r, "Could not save")) }
    }
    fun undo(id: String) {
        val c = col ?: return
        viewModelScope.launch { val r = req("POST", "/api/collections/${c.id}/history/$id/undo", JSONObject()); if (r.ok) { loadCollection(); say("Restored") } else say(msgOf(r, "Could not undo")) }
    }
    var look by mutableStateOf(Prefs.sp(ctx).getString("look", "auto")!!)
    fun chooseLook(v: String) { look = v; Prefs.sp(ctx).edit().putString("look", v).apply() }
    fun rename(p: Person, name: String) {
        val c = col ?: return
        viewModelScope.launch {
            val body = JSONObject().put("name", name.trim()).put("paymentIds", JSONArray(p.paymentIds)).put("pledgeIds", JSONArray(p.pledgeIds))
            val r = req("PATCH", "/api/collections/${c.id}/people", body)
            if (r.ok) { loadCollection(); say("Saved") } else say(msgOf(r, "Could not save"))
        }
    }
    fun review(p: Pay, accept: Boolean) {
        viewModelScope.launch {
            val r = req("POST", "/api/payments/${p.id}/review", JSONObject().put("accept", accept))
            if (r.ok) { load(); say(if (accept) "Counted" else "Dismissed") } else say(msgOf(r, "Could not update"))
        }
    }
    fun queueTexts(audience: String, text: String) {
        val c = col ?: return
        viewModelScope.launch {
            val r = req("POST", "/api/collections/${c.id}/sms", JSONObject().put("audience", audience).put("text", text))
            if (r.ok) say("${r.obj().optInt("queued")} text(s) queued. They send from this phone.") else say(msgOf(r, "Could not queue them"))
            OutboxSender.let { withContext(Dispatchers.IO) { try { it.runOnce(ctx) } catch (_: Exception) {} } }
        }
    }
    fun recordHere(on: Boolean) {
        val c = col ?: return
        viewModelScope.launch { val r = req("PATCH", "/api/me", JSONObject().put("listenCollection", if (on) c.id else "")); if (r.ok) { load(); say(if (on) "Recording here" else "Stopped") } }
    }
    fun emailCampaign(audience: String, text: String) {
        val c = col ?: return
        say("Sending emails…")
        viewModelScope.launch { val r = req("POST", "/api/collections/${c.id}/campaign-email", JSONObject().put("audience", audience).put("text", text)); say(if (r.ok) "${r.obj().optInt("sent")} emailed, ${r.obj().optInt("failed")} failed" else msgOf(r, "Could not send")) }
    }
    var relay by mutableStateOf("")
    fun relayCode() {
        viewModelScope.launch { val r = req("POST", "/api/me/pair", JSONObject()); if (r.ok) relay = r.obj().optString("code") else say(msgOf(r, "Could not get a code")) }
    }
    var notice by mutableStateOf("")
    fun loadNotice() {
        viewModelScope.launch {
            val r = req("GET", "/api/announcement")
            if (r.ok) { val o = r.obj(); if (o.optString("id") != Prefs.sp(ctx).getString("notice", "")) { notice = o.optString("text"); Prefs.sp(ctx).edit().putString("notice", o.optString("id")).apply() } }
        }
    }
    fun emailReport() {
        val c = col ?: return
        viewModelScope.launch { val r = req("POST", "/api/collections/${c.id}/report/email", JSONObject()); say(if (r.ok) "Report emailed" else msgOf(r, "Could not send it")) }
    }
    fun saveName(n: String) {
        viewModelScope.launch { val r = req("PATCH", "/api/me", JSONObject().put("name", n.trim())); if (r.ok) { load(); say("Saved") } else say(msgOf(r, "Could not save")) }
    }
    fun changePassword(current: String, password: String) {
        viewModelScope.launch { val r = req("POST", "/api/me/password", JSONObject().put("current", current).put("password", password)); say(if (r.ok) "Password changed" else msgOf(r, "Could not change it")) }
    }
    fun saveWa(num: String) {
        viewModelScope.launch { val r = req("PATCH", "/api/me", JSONObject().put("waNumber", num.trim())); if (r.ok) { load(); say("Saved") } else say(msgOf(r, "Could not save")) }
    }

    // ---- this phone ----
    fun connectPhone() {
        viewModelScope.launch {
            val r = req("POST", "/api/me/device-token", JSONObject().put("name", Build.MODEL))
            if (r.ok) { Prefs.saveToken(ctx, r.obj().str("token")); say("Phone connected"); tick++; load() } else say(msgOf(r, "Could not connect this phone"))
        }
    }
    fun startListening() {
        if (Prefs.lastSmsId(ctx) == 0L) InboxScanner.markNow(ctx)
        ListenerService.start(ctx); TickWorker.schedule(ctx); tick++
        viewModelScope.launch { delay(900); tick++ }
    }
    fun stopListening() { ListenerService.stop(ctx); tick++ }
    fun scanNow(days: Int) {
        viewModelScope.launch {
            scanning = true
            val r = withContext(Dispatchers.IO) { try { InboxScanner.scan(ctx, days) } catch (e: Exception) { ScanResult(0, 0, 0, 0, e.message ?: "Scan failed") } }
            scanning = false; tick++
            say(if (r.error.isNotEmpty()) r.error else "${r.payments} payments found, ${r.added} new")
            loadCollection()
        }
    }
    fun saveSenders(list: List<String>) { Prefs.saveSenders(ctx, list); tick++ }
    fun saveServer(s: String) { server = s.trim().trimEnd('/'); Prefs.saveServer(ctx, server); say("Server saved") }
}
