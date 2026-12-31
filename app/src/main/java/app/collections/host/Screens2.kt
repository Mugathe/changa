package app.collections.host

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private fun Context.copy(t: String) =
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("link", t))

@Composable private fun Note(t: String) = Txt(t, 13, color = pal().mute)

@Composable private fun LinkCard(title: String, note: String, url: String) {
    val c = LocalContext.current
    CardBox {
        Txt(title, 15, FontWeight.SemiBold); Note(note); Txt(url, 12)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SBtn("Copy link", { c.copy(url) }); SBtn("Share", { c.shareToApps(url) })
        }
    }
}

@Composable fun MembersScreen(vm: Vm) = Page {
    var q by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var open by remember { mutableStateOf<Person?>(null) }
    Header(vm, "Members"); ChipsRow(vm)
    Field(q, { q = it }, "Search by name")
    Seg(listOf("all" to "All", "paid" to "Paid", "part" to "Part paid", "none" to "Not paid"), filter, { filter = it })
    val list = vm.people.sortedBy { it.first }.mapIndexed { i, x -> i + 1 to x }.filter { (_, x) ->
        x.display.contains(q.trim(), true) && when (filter) {
            "paid" -> x.paid > 0 && x.balance <= 0
            "part" -> x.paid > 0 && x.balance > 0
            "none" -> x.paid == 0L
            else -> true
        }
    }
    if (list.isEmpty()) Note(if (vm.people.isEmpty()) "No members yet. Share the registration link so people can sign up." else "Nobody matches.")
    list.forEach { (n, x) ->
        CardBox(pad = 12.dp, onClick = { open = if (open == x) null else x }) {
            Txt("$n. ${x.display}", 14, FontWeight.SemiBold)
            Note("Paid KES ${kes(x.paid)}" + if (x.balance > 0) ", balance ${kes(x.balance)}" else "")
            if (open == x) {
                var name by remember { mutableStateOf(x.display) }
                x.fullPhone?.let { Note(it) }
                Field(name, { name = it }, "Name")
                SBtn("Save name", { vm.rename(x, name) })
            }
        }
    }
    vm.col?.let { LinkCard("Member registration", "Members open this and enter their details and pledge.", vm.regLink(it)) }
}

@Composable fun MessagesScreen(vm: Vm) = Page {
    var to by remember { mutableStateOf("balance") }
    var text by remember { mutableStateOf("Hi {name}, your balance for {title} is KES {balance}. Pay here: {link}") }
    var confirm by remember { mutableStateOf(false) }
    Header(vm, "Messages"); ChipsRow(vm)
    Note("Sent from this phone using its airtime. Use {name} {balance} {paid} {amount} {title} {link}.")
    Seg(listOf("balance" to "With balance", "paid" to "Paid", "all" to "Everyone"), to, { to = it; confirm = false })
    Field(text, { text = it; confirm = false }, "Message", singleLine = false, minLines = 4)
    val n = vm.people.count { it.fullPhone != null && (to == "all" || (to == "paid" && it.paid > 0) || (to == "balance" && it.balance > 0)) }
    if (!confirm) PBtn("Review and send", { confirm = true }, enabled = n > 0 && text.isNotBlank())
    else {
        Txt("Send about $n text(s)?", 15, FontWeight.SemiBold)
        PBtn("Send", { confirm = false; vm.queueTexts(to, text) }); SBtn("Cancel", { confirm = false })
    }
}

@Composable fun MoreScreen(vm: Vm) = Page {
    Header(vm, "More"); ChipsRow(vm)
    val c = vm.col
    if (c != null) {
        val check = vm.pays.filter { it.status == "review" }
        if (check.isNotEmpty()) Section("Check these payments")
        check.forEach { r -> CardBox(onClick = { vm.receipt = r }) { Txt("${r.who}: KES ${kes(r.amount)}"); Note("Tap to review") } }
        LinkCard("Pay page", "Post this in your WhatsApp group.", vm.payLink(c))
        SBtn(if (c.active) "Close collection" else "Reopen collection", { vm.setActive(!c.active) }, danger = c.active)
    }
    SBtn("Settings", { vm.sub = "settings" })
}

@Composable fun SettingsHost(vm: Vm) = Page {
    val ctx = LocalContext.current
    when (vm.sub) {
        "phone" -> {
            Header(vm, "Phone setup", { vm.sub = "settings" })
            val tick = vm.tick
            val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.tick++ }
            val connected = remember(tick) { Prefs.paired(ctx) }
            var senders by remember { mutableStateOf(Prefs.senders(ctx).joinToString(", ")) }
            PBtn(if (connected) "Phone connected" else "1. Connect this phone", { vm.connectPhone() }, enabled = !connected)
            SBtn("2. Allow messages and notifications", {
                ask.launch(arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS, "android.permission.POST_NOTIFICATIONS"))
            })
            vm.col?.let { c ->
                val here = vm.me?.listen == c.id
                SBtn(if (here) "Recording here (tap to stop)" else "3. Record into ${c.title}", { vm.recordHere(!here) })
            }
            val on = remember(tick) { Prefs.svcOn(ctx) }
            SBtn(if (on) "Stop listening" else "4. Start listening", { if (on) vm.stopListening() else vm.startListening() })
            SBtn(if (vm.scanning) "Scanning…" else "Scan the last 30 days", { if (!vm.scanning) vm.scanNow(30) })
            Field(senders, { senders = it }, "Senders, separated by commas", singleLine = false)
            SBtn("Save senders", { vm.saveSenders(senders.split(",").map { it.trim() }.filter { it.isNotEmpty() }) })
        }
        "pay" -> {
            Header(vm, "Payment details", { vm.sub = "settings" })
            vm.col?.let { c -> CardBox { Note("Paybill account number"); Txt(c.code.ifEmpty { c.slug }, 18, FontWeight.SemiBold); if (c.payTo.isNotEmpty()) Note("Pay to: ${c.payTo}") } }
        }
        else -> {
            Header(vm, "Settings", { vm.sub = null })
            var wa by remember { mutableStateOf(vm.me?.waNumber ?: "") }
            var server by remember { mutableStateOf(vm.server) }
            SBtn("Phone setup", { vm.sub = "phone" }); SBtn("Payment details", { vm.sub = "pay" })
            Field(wa, { wa = it }, "WhatsApp number"); SBtn("Save number", { vm.saveWa(wa) })
            Field(server, { server = it }, "Server address"); SBtn("Save server", { vm.saveServer(server) })
            SBtn("Sign out", { vm.signOut() }, danger = true)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ReceiptSheet(vm: Vm, r: Pay) = ModalBottomSheet(onDismissRequest = { vm.receipt = null }, containerColor = pal().card) {
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(r.who, 18, FontWeight.SemiBold); Txt("KES ${kes(r.amount)}", 30, FontWeight.Bold)
        Note(whenText(r.at))
        if (r.receipt.isNotEmpty()) Note("Receipt ${r.receipt}")
        if (r.raw.isNotEmpty()) Note(r.raw)
        if (r.status == "review") {
            PBtn("Count it", { vm.review(r, true); vm.receipt = null })
            SBtn("Dismiss", { vm.review(r, false); vm.receipt = null })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ShareSheet(vm: Vm) = ModalBottomSheet(onDismissRequest = { vm.shareOpen = false }, containerColor = pal().card) {
    val ctx = LocalContext.current
    var who by remember { mutableStateOf("all") }
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val c = vm.col
        if (c == null) Note("Create a collection first.") else {
            val text = shareText(c, vm.people, vm.payLink(c), who == "all")
            Seg(listOf("all" to "Everyone", "paid" to "Paid only"), who, { who = it })
            Box(Modifier.heightIn(max = 300.dp)) { Page { Txt(text, 13) } }
            PBtn("Share", { ctx.shareToApps(text) }); SBtn("Copy", { ctx.copy(text) })
        }
    }
}
