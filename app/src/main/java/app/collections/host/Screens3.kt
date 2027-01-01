package app.collections.host

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable fun SettingsHost(vm: Vm) {
    val s = vm.sub ?: "settings"
    val title = when (s) { "phone" -> "Phone setup"; "pay" -> "Payment methods"; "account" -> "Account"; "help" -> "How it works"; else -> "Settings" }
    Page {
        Header(vm, title, back = { vm.sub = if (s == "settings") null else "settings" })
        when (s) {
            "phone" -> PhoneSection(vm)
            "pay" -> PaySection(vm)
            "account" -> AccountSection(vm)
            "help" -> HelpSection()
            else -> SettingsMenu(vm)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable fun SettingsMenu(vm: Vm) {
    val p = pal()
    val ctx = LocalContext.current
    vm.tick
    val rows = listOf(
        Triple("phone", Icons.Outlined.PhoneAndroid, Pair("Phone setup", if (Prefs.paired(ctx)) (if (ListenerService.running) "Connected and listening" else "Connected, not listening") else "Not connected yet")),
        Triple("pay", Icons.Outlined.AccountBalanceWallet, Pair("Payment methods", if (vm.me?.stk == true) "M-Pesa prompts are on" else "M-Pesa prompts not set up yet")),
        Triple("account", Icons.Outlined.Person, Pair("Account", vm.me?.name ?: "You")),
        Triple("help", Icons.Outlined.HelpOutline, Pair("How it works", "What each part does")),
    )
    rows.forEach { (k, icon, ts) ->
        CardBox(pad = 14.dp, onClick = { vm.sub = k }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(p.fill2), contentAlignment = Alignment.Center) { Icon(icon, null, tint = p.ink, modifier = Modifier.size(22.dp)) }
                Column(Modifier.weight(1f)) { Txt(ts.first, 15, FontWeight.SemiBold); Txt(ts.second, 13, color = p.mute) }
                Icon(Icons.Outlined.ChevronRight, null, tint = p.mute)
            }
        }
    }
}

class Step(val title: String, val desc: String, val done: Boolean, val label: String, val go: () -> Unit)

fun oemTip(): String {
    val m = Build.MANUFACTURER.lowercase()
    return when {
        m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> "Xiaomi, Redmi and Poco: open Security > Permissions > Autostart and turn this app on. In the app's permissions look for \"Notification SMS\" and allow it, and set Battery saver to \"No restrictions\"."
        m.contains("tecno") || m.contains("infinix") || m.contains("itel") -> "Tecno, Infinix and itel: open Phone Master or Settings > Battery, let this app Autostart and run in the background, and lock it in the recent-apps list."
        m.contains("samsung") -> "Samsung: Settings > Battery > Background usage limits > Never sleeping apps, then add this app."
        m.contains("oppo") || m.contains("realme") || m.contains("oneplus") -> "Oppo, Realme and OnePlus: allow Auto-launch for this app and set its battery use to \"Allow background activity\"."
        m.contains("vivo") || m.contains("huawei") || m.contains("honor") -> "Vivo, Huawei and Honor: allow Auto-start and background running for this app in the battery settings."
        else -> "If messages are missed, allow this app to run in the background in your phone's battery settings."
    }
}

@Composable fun Diag(label: String, ok: Boolean, good: String = "Allowed", bad: String = "Not allowed") {
    val p = pal()
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Txt(label, 13, modifier = Modifier.weight(1f))
        Txt(if (ok) good else bad, 13, FontWeight.SemiBold, if (ok) p.pos else p.err)
    }
}

@Composable fun PhoneSection(vm: Vm) {
    val p = pal()
    val ctx = LocalContext.current
    vm.tick
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.tick++
        if (ctx.has(Manifest.permission.RECEIVE_SMS) && Prefs.paired(ctx)) vm.startListening()
    }
    fun askAll() {
        val l = arrayListOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS)
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS)
        launcher.launch(l.toTypedArray())
    }
    fun askBattery() {
        try { ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (e: Exception) { try { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }
    }
    fun appSettings() { try { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }

    val paired = Prefs.paired(ctx)
    val read = ctx.has(Manifest.permission.RECEIVE_SMS)
    val inbox = ctx.has(Manifest.permission.READ_SMS)
    val send = ctx.has(Manifest.permission.SEND_SMS)
    val notif = Build.VERSION.SDK_INT < 33 || ctx.has(Manifest.permission.POST_NOTIFICATIONS)
    val running = ListenerService.running
    val battery = (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)
    val scanned = Prefs.lastScan(ctx)
    val steps = listOf(
        Step("Connect this phone", "Links this phone to your account, so payments it reads reach your server.", paired, "Connect") { vm.connectPhone() },
        Step("Allow messages", "Lets the app read payment messages and send reminders. It only uses senders you choose below.", read && inbox && send, "Allow") { askAll() },
        Step("Start listening", "A small always-on notice keeps the app awake so messages are not missed.", running, if (Prefs.svcOn(ctx)) "Restart" else "Start") { if (paired) vm.startListening() else vm.toast = "Connect this phone first" },
        Step("Keep it running", "Some phones close apps in the background and then miss messages. Allow this app to keep running.", battery, "Open settings") { askBattery() },
        Step("Check your messages", "Scans your last 30 days of messages from your senders and records any payments. This also proves everything works.", scanned.contains("payments found"), "Scan now") { vm.scanNow(30) },
    )
    val cur = steps.indexOfFirst { !it.done }
    CardBox {
        Txt("Set up this phone", 18, FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Txt("${steps.count { it.done }} of ${steps.size} done", 12, color = p.mute)
        Spacer(Modifier.height(10.dp))
        steps.forEachIndexed { i, s ->
            val shape = RoundedCornerShape(18.dp)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(shape).background(if (i == cur) p.card else p.fill).border(if (i == cur) 1.5.dp else 1.dp, if (i == cur) p.solid else p.line, shape).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(if (s.done) p.pos else p.fill2), contentAlignment = Alignment.Center) { Txt(if (s.done) "\u2713" else "${i + 1}", 13, FontWeight.SemiBold, if (s.done) p.solidInk else p.ink) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Txt(s.title, 14, FontWeight.SemiBold)
                    if (!s.done) Txt(s.desc, 12, color = p.mute)
                    if (i == cur) PBtn(if (vm.scanning && s.label == "Scan now") "Scanning…" else s.label, s.go, enabled = !vm.scanning)
                    if (s.done && s.label == "Scan now") Txt(scanned, 12, color = p.mute)
                }
            }
        }
    }
    if (!(read && inbox)) {
        CardBox {
            Txt("Android may be blocking message access", 15, FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Txt("Phones can block message permissions for apps installed from a file. Open app settings, tap the three dots at the top right, choose \"Allow restricted settings\", then come back and press Allow again.", 12, color = p.mute)
            Spacer(Modifier.height(10.dp))
            SBtn("Open app settings", { appSettings() })
        }
    }
    CardBox {
        Txt("What this phone sees", 16, FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Diag("Read new messages", read)
        Diag("Read the message inbox", inbox)
        Diag("Send texts", send)
        Diag("Show the listening notice", notif)
        Diag("Allowed to run in background", battery, "Yes", "Not yet")
        Diag("Listening service", running, "Running", "Not running")
        Diag("Connected to your account", paired, "Yes", "No")
        Spacer(Modifier.height(8.dp))
        val bc = Prefs.lastBroadcast(ctx)
        Txt("Live message signal: " + (if (bc == 0L) "none received yet" else "last at " + SimpleDateFormat("d MMM HH:mm", Locale.US).format(Date(bc))), 12, color = p.mute)
        Txt("Last scan: " + scanned.ifEmpty { "not done yet" }, 12, color = p.mute)
        Txt("Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}", 12, color = p.mute)
        Spacer(Modifier.height(10.dp))
        Txt(oemTip(), 12, color = p.mute)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SBtn(if (vm.scanning) "Scanning…" else "Scan last 30 days", { vm.scanNow(30) })
            if (running) SBtn("Stop listening", { vm.stopListening() })
        }
    }
    var word by remember { mutableStateOf("") }
    val senders = Prefs.senders(ctx)
    CardBox {
        Txt("Banks and wallets to listen to", 16, FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Txt("Type the name as it shows in your messages app. Part of the name is enough, for example EQUITY. Tap a name to remove it.", 12, color = p.mute)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            senders.forEach { s -> Chip("$s  \u2715", false) { vm.saveSenders(senders.filter { it != s }) } }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(word, { word = it }, "Add a bank or wallet", Modifier.weight(1f))
            PBtn("Add", { val w = word.trim(); if (w.isNotEmpty() && senders.none { it.equals(w, true) }) vm.saveSenders(senders + w); word = "" })
        }
    }
    val events = Prefs.events(ctx)
    var more by remember { mutableStateOf(false) }
    SBtn(if (more) "Hide troubleshooting" else "Show troubleshooting", { more = !more })
    if (more) CardBox {
        Txt("Recent activity", 16, FontWeight.SemiBold)
        Txt("Messages seen so far: ${Prefs.seen(ctx)}. Only the sender is kept here, never the message.", 12, color = p.mute)
        Spacer(Modifier.height(8.dp))
        if (events.length() == 0) Txt("Nothing yet. If you are sure a message arrived, run the scan above.", 13, color = p.mute)
        for (i in 0 until minOf(events.length(), 10)) {
            val e = events.getJSONObject(i)
            Column(Modifier.padding(vertical = 5.dp)) {
                Txt(SimpleDateFormat("HH:mm", Locale.US).format(Date(e.optLong("t"))) + "  ·  " + e.optString("sender"), 13, FontWeight.SemiBold, maxLines = 1)
                Txt(e.optString("result"), 12, color = p.mute)
            }
        }
    }
}

@Composable fun PaySection(vm: Vm) {
    val p = pal()
    val ctx = LocalContext.current
    CardBox {
        Txt("M-Pesa prompts", 16, FontWeight.SemiBold)
        Txt(if (vm.me?.stk == true) "On. Members can pay with a prompt on their phone." else "Not set up yet.", 13, FontWeight.SemiBold, if (vm.me?.stk == true) p.pos else p.err)
        Spacer(Modifier.height(6.dp))
        Txt("Needs your Buy Goods till's Daraja details (store number, till, passkey, consumer key and secret). Set these up once on the web dashboard under Settings, Payment methods.", 12, color = p.mute)
        Spacer(Modifier.height(10.dp))
        PBtn("Open the web dashboard", { ctx.openUrl(vm.server) })
    }
    CardBox {
        Txt("Paybill or Till direct connection", 16, FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Txt("Lets Safaricom report every payment straight to your server, with the payer's name. Also set up on the web dashboard.", 12, color = p.mute)
    }
    CardBox {
        Txt("Your till, Paybill or Pochi messages", 16, FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Txt("No setup beyond this phone. It reads the payment messages. Finish Phone setup, and make sure this phone's number receives the till's notifications.", 12, color = p.mute)
        Spacer(Modifier.height(10.dp))
        SBtn("Open Phone setup", { vm.sub = "phone" })
    }
}

@Composable fun AccountSection(vm: Vm) {
    val p = pal()
    var wa by remember { mutableStateOf(vm.me?.waNumber ?: "") }
    CardBox {
        Txt("Signed in as ${vm.me?.name ?: "you"}", 14, FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Field(wa, { wa = it }, "0712345678", keyboard = KeyboardType.Phone, label = "WhatsApp number for payment alerts")
        Spacer(Modifier.height(10.dp))
        PBtn("Save number", { vm.saveWa(wa) })
        Spacer(Modifier.height(18.dp))
        var name by remember { mutableStateOf(vm.me?.name ?: "") }
        var cur by remember { mutableStateOf("") }
        var pw by remember { mutableStateOf("") }
        Field(name, { name = it }, "Your name", label = "Your name")
        Spacer(Modifier.height(10.dp))
        SBtn("Save name", { vm.saveName(name) })
        Spacer(Modifier.height(18.dp))
        Field(cur, { cur = it }, "Current password", keyboard = KeyboardType.Password, label = "Current password")
        Field(pw, { pw = it }, "8+ characters", keyboard = KeyboardType.Password, label = "New password")
        Spacer(Modifier.height(10.dp))
        SBtn("Change password", { vm.changePassword(cur, pw); cur = ""; pw = "" })
        Spacer(Modifier.height(18.dp))
        SBtn("Get a relay code", { vm.relayCode() })
        if (vm.relay.isNotEmpty()) Txt("Enter ${vm.relay} on the other phone within 10 minutes.", 14, FontWeight.SemiBold)
        Spacer(Modifier.height(18.dp))
        SBtn("Sign out", { vm.signOut() }, danger = true)
    }
}

@Composable fun HelpSection() {
    val p = pal()
    CardBox {
        Txt("How it works", 18, FontWeight.SemiBold)
        listOf(
            "Two parts" to "The server is online all the time. It shows members the pay and registration pages, keeps the list, and sends M-Pesa prompts. This app is the treasurer's side: it reads payment messages and sends texts from this phone.",
            "What \"Phone recording\" does" to "When a message arrives from a sender on your list, the app reads it on the phone and sends only the amount, name, receipt number, phone number and time to the server. The server adds it to the collection that is recording. Only one collection records at a time; if you pick none, your newest open collection is used.",
            "If messages are missed" to "The app also scans your message inbox every few minutes and when you press Scan. Open Phone setup to see exactly what is allowed and what is blocked.",
            "What leaves your phone" to "The message stays on the phone. Only the amount, name, receipt number, phone number and time of payments it recognises are sent. For messages from banks it is unsure about, a short copy is sent so you can check them. Texts you send to members use your phone's airtime.",
        ).forEach { (h, t) -> Spacer(Modifier.height(12.dp)); Txt(h, 14, FontWeight.SemiBold); Txt(t, 13, color = p.mute, lh = androidx.compose.ui.unit.TextUnit.Unspecified) }
    }
}
