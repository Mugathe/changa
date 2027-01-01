package app.collections.host

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

// ---------------------------------------------------------------- members

@Composable fun MembersScreen(vm: Vm) {
    val p = pal()
    var q by remember { mutableStateOf("") }
    var flt by remember { mutableStateOf("all") }
    var open by remember { mutableStateOf("") }
    val ordered = remember(vm.people) { vm.people.sortedBy { it.first } }
    fun ok(x: Person) = when (flt) {
        "paid" -> x.paid > 0 && x.balance == 0L
        "part" -> x.paid > 0 && x.balance > 0
        "none" -> x.paid == 0L
        else -> true
    }
    var cash by remember { mutableStateOf(false) }
    var cn by remember { mutableStateOf("") }
    var cp by remember { mutableStateOf("") }
    var ca by remember { mutableStateOf("") }
    if (cash) androidx.compose.material3.AlertDialog(
        onDismissRequest = { cash = false }, title = { androidx.compose.material3.Text("Record cash") },
        text = { androidx.compose.foundation.layout.Column {
            androidx.compose.material3.OutlinedTextField(cn, { cn = it }, label = { androidx.compose.material3.Text("Name") })
            androidx.compose.material3.OutlinedTextField(cp, { cp = it }, label = { androidx.compose.material3.Text("Phone (optional)") })
            androidx.compose.material3.OutlinedTextField(ca, { ca = it.filter(Char::isDigit) }, label = { androidx.compose.material3.Text("Amount in KES") })
        } },
        confirmButton = { androidx.compose.material3.TextButton(enabled = cn.isNotBlank() && ca.isNotEmpty(), onClick = { vm.addCash(cn, cp, ca); cash = false; cn = ""; cp = ""; ca = "" }) { androidx.compose.material3.Text("Save") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { cash = false }) { androidx.compose.material3.Text("Cancel") } })
    PBtn("Record cash", { cash = true })
    var past by remember { mutableStateOf(false) }
    if (vm.history.isNotEmpty()) SBtn(if (past) "Hide edit history" else "Edit history", { past = !past })
    if (past) CardBox { vm.history.forEach { h ->
        Txt("${h.optString("label")}  ·  ${h.optString("at").take(16).replace('T', ' ')} UTC", 12, color = pal().mute)
        SBtn("Restore to before this", { vm.undo(h.optString("id")) })
    } }
    val shown = ordered.mapIndexed { i, x -> Pair(i + 1, x) }.filter { (_, x) -> ok(x) && (q.isBlank() || "${x.name} ${x.regName}".contains(q.trim(), ignoreCase = true)) }
    val opts = listOf("all" to "All ${vm.people.size}", "paid" to "Paid ${vm.people.count { it.paid > 0 && it.balance == 0L }}",
        "part" to "Part paid ${vm.people.count { it.paid > 0 && it.balance > 0 }}", "none" to "Not paid ${vm.people.count { it.paid == 0L }}")
    Page {
        Header(vm, "Members")
        ChipsRow(vm)
        CardBox {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Txt("Members", 16, FontWeight.SemiBold, modifier = Modifier.weight(1f))
                SBtn("Share list", { vm.shareOpen = true }, icon = Icons.Outlined.Share)
            }
            Spacer(Modifier.height(12.dp))
            Field(q, { q = it }, "Search by name")
            Spacer(Modifier.height(10.dp))
            Seg(opts, flt) { flt = it }
            Spacer(Modifier.height(12.dp))
            if (!vm.loaded) Txt("Loading…", 13, color = p.mute)
            else if (shown.isEmpty()) Txt(if (vm.people.isEmpty()) "No members yet. Show the registration QR (More) so people can sign up." else "Nobody matches.", 13, color = p.mute)
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { (n, x) -> val key = "${x.phones.firstOrNull() ?: x.regName}$n"; MemberRow(vm, n, x, open == key) { open = if (open == key) "" else key } }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable fun MemberRow(vm: Vm, n: Int, x: Person, open: Boolean, toggle: () -> Unit) {
    val p = pal()
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    var edit by remember(x.name) { mutableStateOf(x.name) }
    val pct = if (x.pledged > 0) minOf(100, Math.round(x.paid * 100.0 / x.pledged).toInt()) else if (x.paid > 0) 100 else 0
    val state = if (x.pledged > 0) (if (x.paid > 0 && x.balance == 0L) "Paid in full" else if (x.paid > 0) "Balance KES ${kes(x.balance)}" else "Pledged KES ${kes(x.pledged)}") else if (x.paid > 0) "Paid" else "Registered"
    Column(Modifier.fillMaxWidth().clip(shape).background(if (open) p.fill2 else p.fill).border(1.dp, p.line, shape)) {
        Row(Modifier.fillMaxWidth().clickableRow(toggle).padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt("$n", 12, FontWeight.SemiBold, p.mute, Modifier.width(22.dp), align = androidx.compose.ui.text.style.TextAlign.Center)
            Av(x.display, 40.dp)
            Column(Modifier.weight(1f)) { Txt(x.display, 14, FontWeight.SemiBold, maxLines = 1); Txt(state + if (x.nameMatch) " · matched by name" else "", 12, color = p.mute, maxLines = 1) }
            Column(horizontalAlignment = Alignment.End) { Txt("KES ${kes(x.paid)}", 13, FontWeight.SemiBold, maxLines = 1); if (x.pledged > 0) Txt("of ${kes(x.pledged)}", 12, color = p.mute, maxLines = 1) }
        }
        if (x.pledged > 0) Box(Modifier.padding(horizontal = 12.dp).padding(bottom = 10.dp).fillMaxWidth().height(3.dp).background(p.fill2)) { Box(Modifier.fillMaxWidth(pct / 100f).height(3.dp).background(p.pos)) }
        if (open) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(edit, { edit = it }, x.regName.split(" ").firstOrNull() ?: "Name", label = "Known as")
            if (edit.trim() != x.name) PBtn("Save name", { vm.rename(x, edit) })
            var reg by remember(x.regName) { mutableStateOf(x.regName) }
            var tel by remember(x.fullPhone) { mutableStateOf(x.fullPhone ?: "") }
            Field(reg, { reg = it }, "As on M-Pesa or ID", label = "Official name")
            Field(tel, { tel = it }, "0712345678", label = "Phone")
            if (reg.trim() != x.regName || tel.trim() != (x.fullPhone ?: "")) PBtn("Save details", { vm.editMember(x, reg, tel) })
            if (x.due.isNotEmpty()) KV("Pledge due", x.due)
            val ph = x.fullPhone
            if (ph != null && x.balance > 0) {
                val t = "Hi ${x.name}, a gentle reminder of your pledge to \"${vm.col?.title ?: ""}\". Balance: KES ${kes(x.balance)}. You can pay here: ${vm.col?.let { vm.payLink(it) } ?: ""}"
                PBtn("Remind on WhatsApp", { ctx.openUrl("https://wa.me/$ph?text=${Uri.encode(t)}") })
            }
        }
    }
}

@Composable fun KV(k: String, v: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Txt(k, 13, color = pal().mute, modifier = Modifier.weight(1f))
        Txt(v, 13, FontWeight.SemiBold, modifier = Modifier.weight(1.2f), align = androidx.compose.ui.text.style.TextAlign.End)
    }
}

fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.then(Modifier.clickable(onClick = onClick))

// ---------------------------------------------------------------- messages

@Composable fun MessagesScreen(vm: Vm) {
    val p = pal()
    var aud by remember { mutableStateOf("balance") }
    var text by remember { mutableStateOf("Hi {name}, a gentle reminder of your pledge to {title}. Balance: KES {balance}. Pay here: {link}") }
    var confirm by remember { mutableStateOf<Triple<Int, Int, String>?>(null) }
    val c = vm.col
    fun fill(tpl: String, x: Person): String = tpl.replace("{name}", x.name.ifEmpty { x.regName.split(" ").first().ifEmpty { "friend" } }).replace("{amount}", kes(x.pledged))
        .replace("{paid}", kes(x.paid)).replace("{balance}", kes(x.balance)).replace("{title}", c?.title ?: "").replace("{link}", if (c != null) vm.payLink(c) else "")
    Page {
        Header(vm, "Messages")
        ChipsRow(vm)
        CardBox {
            Txt("Message members", 16, FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Txt("Sent as text messages from this phone, using its airtime. Use {name} {balance} {paid} {amount} {title} {link}.", 12, color = p.mute)
            Spacer(Modifier.height(12.dp))
            Txt("Texts, including thank-yous, go from this phone\'s SIM. Normal SMS charges apply.", 12, color = pal().mute)
            Seg(listOf("balance" to "Pledge balance", "unpaid" to "Unpaid", "paid" to "Paid", "all" to "Everyone"), aud) { aud = it }
            Spacer(Modifier.height(12.dp))
            listOf("Pledge reminder" to "Hi {name}, a gentle reminder of your pledge to {title}. Balance: KES {balance}. Pay here: {link}", "Invite" to "Hi {name}, we are raising funds for {title}. Any amount helps: {link}", "Thank you" to "Hi {name}, thank you for your KES {paid} towards {title}.", "Last call" to "Hi {name}, {title} closes soon. Please send your contribution: {link}").chunked(2).forEach { pair ->
                androidx.compose.foundation.layout.Row { pair.forEach { (n, t) -> SBtn(n, { text = t }, Modifier.padding(end = 8.dp, bottom = 8.dp)) } }
            }
            SBtn("Send by email instead", { vm.emailCampaign(aud, text) })
            Spacer(Modifier.height(8.dp))
            Field(text, { text = it }, "Message", singleLine = false, minLines = 4)
            Spacer(Modifier.height(14.dp))
            PBtn("Review and send", {
                val pick = vm.people.filter { if (aud == "balance") it.balance > 0 else if (aud == "paid") it.paid > 0 else if (aud == "unpaid") it.paid <= 0 else true }
                val tg = pick.filter { it.fullPhone != null }
                if (tg.isEmpty()) vm.toast = "Nobody to send to yet" else confirm = Triple(tg.size, pick.size - tg.size, fill(text, tg.first()))
            }, enabled = text.isNotBlank() && c != null)
        }
        CardBox { Txt("Tip", 13, FontWeight.SemiBold); Txt("Texts go out one by one, a few seconds apart, so your phone company does not block them. Keep the app open until they finish.", 12, color = p.mute) }
    }
    if (vm.smsLog.isNotEmpty()) CardBox {
        Txt("SMS log", 16, FontWeight.SemiBold)
        vm.smsLog.forEach { m ->
            val st = when (m.optString("status")) { "sent" -> "Sent"; "failed" -> "Failed"; else -> "Waiting" }
            Txt("$st  ·  ${m.optString("to")}", 13, FontWeight.SemiBold)
            Txt(m.optString("text"), 12, color = p.mute, maxLines = 2)
            Spacer(Modifier.height(6.dp))
        }
    }
    confirm?.let { (n, skip, sample) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = p.card,
            title = { Txt("Send $n text${if (n == 1) "" else "s"}?", 17, FontWeight.SemiBold) },
            text = { Column { if (skip > 0) Txt("$skip skipped (no full phone number).", 12, color = p.mute); Spacer(Modifier.height(6.dp)); Txt("Example: \u201C$sample\u201D", 13, color = p.mute) } },
            confirmButton = { PBtn("Send $n", { confirm = null; vm.queueTexts(aud, text) }) },
            dismissButton = { SBtn("Cancel", { confirm = null }) },
        )
    }
}

// ---------------------------------------------------------------- more

@Composable fun QrView(text: String, size: androidx.compose.ui.unit.Dp = 220.dp) {
    val m = remember(text) { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 1, 1, mapOf(EncodeHintType.MARGIN to 1)) }
    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp)) {
        Canvas(Modifier.size(size)) {
            val cell = this.size.width / m.width
            for (y in 0 until m.height) for (x in 0 until m.width) if (m.get(x, y)) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.6f, cell + 0.6f))
        }
    }
}

@Composable fun MoreScreen(vm: Vm) {
    val p = pal()
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val c = vm.col
    fun copy(t: String, what: String) { clip.setText(AnnotatedString(t)); vm.toast = "$what copied" }
    Page {
        Header(vm, "More")
        ChipsRow(vm)
        if (c == null) { CardBox { Txt("Create a collection first.", 13, color = p.mute); Spacer(Modifier.height(10.dp)); PBtn("New collection", { vm.sub = "new" }) }; return@Page }
        CardBox {
            Txt(c.title, 17, FontWeight.SemiBold)
            Txt(if (c.active) "Open for contributions" else "Closed", 13, color = p.mute)
            Spacer(Modifier.height(12.dp))
            SBtn(if (c.active) "Close collection" else "Reopen collection", { vm.setActive(!c.active) })
        }
        ListCard(vm, "Budget", "/api/collections/${c.id}/budget", listOf("name" to "Item", "planned" to "Planned", "spent" to "Spent"), listOf("Venue", "Food", "Transport", "Contingency"))
        ListCard(vm, "Contacts", "/api/me/contacts", listOf("name" to "Name", "phone" to "Phone", "role" to "Role"))
        CardBox {
            Txt("Look", 16, FontWeight.SemiBold)
            Txt("The colour you and your members see for this collection.", 12, color = p.mute)
            Spacer(Modifier.height(10.dp))
            Seg(listOf("paper" to "Paper", "crimson" to "Crimson", "forest" to "Forest", "indigo" to "Indigo"), c.theme) { vm.setTheme(it) }
            Spacer(Modifier.height(12.dp))
            Txt("Appearance on this phone", 13, FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Seg(listOf("auto" to "Colour", "light" to "Light", "dark" to "Dark", "device" to "Device"), vm.look) { vm.chooseLook(it) }
        }
        CardBox {
            Txt("Group links", 16, FontWeight.SemiBold)
            Txt("Post the pay link in your WhatsApp group. It shows the amount raised and lets members pay.", 12, color = p.mute)
            Spacer(Modifier.height(10.dp))
            Txt(vm.payLink(c), 13, maxLines = 2)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PBtn("Copy pay link", { copy(vm.payLink(c), "Pay link"); Prefs.setLinked(ctx, c.id); vm.tick++ }, icon = Icons.Outlined.ContentCopy)
                SBtn("Share", { ctx.shareToApps("${c.title}\n${vm.payLink(c)}") })
            }
            Spacer(Modifier.height(10.dp))
            Txt("Paybill account number: ${c.code.ifEmpty { c.slug }}", 12, color = p.mute)
        }
        CardBox {
            Txt("Member registration", 16, FontWeight.SemiBold)
            Txt("Show this QR on a screen or print it. Members scan it and enter their name, the name on their M-Pesa or ID, phone and a pledge. They are numbered in the order they join.", 12, color = p.mute)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { QrView(vm.regLink(c)) }
            Spacer(Modifier.height(12.dp))
            SBtn("Copy registration link", { copy(vm.regLink(c), "Registration link") }, icon = Icons.Outlined.ContentCopy)
        }
        CardBox {
            Txt("Phone recording", 16, FontWeight.SemiBold)
            Txt("This phone reads payment messages and adds them to a collection. Only one collection records at a time. If none is chosen, your newest open collection is used.", 12, color = p.mute)
            Spacer(Modifier.height(10.dp))
            val here = vm.me?.listen == c.id
            if (here) PBtn("Recording here · tap to stop", { vm.recordHere(false) }) else SBtn("Record phone messages here", { vm.recordHere(true) })
        }
        CardBox {
            Txt("All payments", 16, FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (vm.pays.isEmpty()) Txt("None yet.", 13, color = p.mute)
            vm.pays.forEach { r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).clickableRow { vm.receipt = r }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) { Txt(r.who, 13, FontWeight.SemiBold, maxLines = 1); Txt("${whenText(r.at)} · ${r.status}", 12, color = p.mute, maxLines = 1) }
                    Txt("KES ${kes(r.amount)}", 13, FontWeight.SemiBold, if (r.status == "paid") p.pos else p.mute, maxLines = 1)
                }
                Line()
            }
        }
        SBtn("Email me the PDF report", { vm.emailReport() })
        SBtn("Open the web dashboard", { ctx.openUrl(vm.server) })
        Spacer(Modifier.height(8.dp))
    }
}

// ---------------------------------------------------------------- sheets

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ReceiptSheet(vm: Vm, r: Pay) {
    val p = pal()
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val c = vm.col
    val src = when (r.source) { "web" -> "M-Pesa prompt, pay page"; "whatsapp" -> "M-Pesa prompt, WhatsApp"; "sms" -> "Phone message"; "c2b" -> "Direct from Safaricom"; "import" -> "Statement import"; else -> r.source.ifEmpty { "—" } }
    val text = "Receipt ${r.receipt}\n${r.who} paid KES ${kes(r.amount)} to ${c?.title ?: ""}\n${whenText(r.at)}"
    ModalBottomSheet(onDismissRequest = { vm.receipt = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = p.page) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Av(r.who, 40.dp); Txt("${r.who} · ${c?.title ?: ""}", 13, color = p.mute, maxLines = 2) }
            Txt("+KES ${kes(r.amount)}", 44, FontWeight.Bold, ls = -1.6, maxLines = 1)
            Txt(whenText(r.at), 13, color = p.mute)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PBtn("Copy", { clip.setText(AnnotatedString(text)); vm.toast = "Copied" }, icon = Icons.Outlined.ContentCopy)
                SBtn("Share", { ctx.shareToApps(text) }, icon = Icons.Outlined.Share)
            }
            CardBox {
                KV("Received via", src); Spacer(Modifier.height(10.dp))
                KV("Registered name", r.regName.ifEmpty { "—" }); Spacer(Modifier.height(10.dp))
                KV("Phone", if (r.phone.isNotEmpty() && !r.phone.startsWith("h:")) r.phone else "Hidden by Safaricom"); Spacer(Modifier.height(10.dp))
                KV("Reference", r.receipt.ifEmpty { "—" }); Spacer(Modifier.height(10.dp))
                KV("Status", if (r.status == "paid") "Completed" else r.status)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ShareSheet(vm: Vm) {
    val p = pal()
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val c = vm.col ?: return
    var everyone by remember { mutableStateOf(false) }
    val text = shareText(c, vm.people, vm.payLink(c), everyone)
    ModalBottomSheet(onDismissRequest = { vm.shareOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = p.page) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Txt("Share the list", 20, FontWeight.SemiBold)
            Seg(listOf("paid" to "Contributors", "all" to "Everyone registered"), if (everyone) "all" else "paid") { everyone = it == "all" }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.field).border(1.dp, p.line, RoundedCornerShape(18.dp)).padding(14.dp)) {
                Text(text, color = p.ink, fontSize = 12.5.sp, fontFamily = FontFamily.Monospace, lineHeight = 19.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PBtn("Send to WhatsApp", { ctx.shareToApps(text); vm.shareOpen = false }, Modifier.weight(1f), icon = Icons.Outlined.Share)
                SBtn("Copy", { clip.setText(AnnotatedString(text)); vm.toast = "List copied" })
            }
            Txt("Members are numbered in the order they joined. WhatsApp lets you pick the group.", 12, color = p.mute)
        }
    }
}
