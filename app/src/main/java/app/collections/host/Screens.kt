package app.collections.host

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

fun Context.openUrl(u: String) {
    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
}
fun Context.shareToApps(text: String) {
    try {
        val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        startActivity(Intent.createChooser(i, "Share the list").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {}
}

@Composable fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

fun greeting(): String { val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); return if (h < 12) "Good morning" else if (h < 17) "Good afternoon" else "Good evening" }

@Composable fun Header(vm: Vm, title: String, back: (() -> Unit)? = null) {
    val p = pal()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (back != null) IconBtn(Icons.Outlined.ArrowBack, "Back", back) else Av(vm.me?.name ?: "Host")
        Column(Modifier.weight(1f)) {
            Txt(if (back != null) "Collections" else "${greeting()}, ${(vm.me?.name ?: "host").split(" ").first()}", 12, color = p.mute, maxLines = 1)
            Txt(title, 19, FontWeight.SemiBold, maxLines = 1)
        }
        if (back == null) IconBtn(Icons.Outlined.Settings, "Settings", { vm.sub = "settings" })
    }
}

@Composable fun ChipsRow(vm: Vm) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        vm.cols.forEach { c -> Chip(c.title, c.id == vm.sel) { vm.select(c.id) } }
        Chip("+ New", false) { vm.sub = "new" }
    }
}

// ---------------------------------------------------------------- sign in

@Composable fun AuthScreen(vm: Vm) {
    val p = pal()
    var reg by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var wa by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                listOf(46f, 80f, 116f).forEach { r -> drawCircle(color = p.ib.copy(alpha = 0.35f), radius = r.dp.toPx(), style = Stroke(width = 1.dp.toPx())) }
            }
            Box(Modifier.size(74.dp).clip(CircleShape).background(Brush.linearGradient(listOf(p.tint1, p.tint2))), contentAlignment = Alignment.Center) { Txt("KES", 16, FontWeight.Bold, p.deep) }
        }
        Txt("Collect together,", 36, FontWeight.SemiBold, ls = -1.4, lh = 40.sp)
        Txt("every shilling counted.", 40, serif = true, lh = 42.sp)
        Txt("Pledges, payments and the numbered list for your group, in one calm place.", 14, color = p.mute)
        Spacer(Modifier.height(2.dp))
        if (reg) Field(name, { name = it }, "Your name")
        Field(email, { email = it }, "Email", keyboard = KeyboardType.Email)
        Field(pw, { pw = it }, if (reg) "Password (8+ characters)" else "Password", password = true)
        if (reg) Field(wa, { wa = it }, "Your WhatsApp number, for payment alerts", keyboard = KeyboardType.Phone)
        var code by remember { mutableStateOf("") }
        var fresh by remember { mutableStateOf("") }
        if (vm.lost == 2) { Field(code, { code = it }, "Code from your email", keyboard = KeyboardType.Number); Field(fresh, { fresh = it }, "New password (8+ characters)", keyboard = KeyboardType.Password) }
        if (vm.lost > 0) PBtn(if (vm.lost == 1) "Email me a code" else "Set new password", { vm.recover(email, code, fresh) }, Modifier.fillMaxWidth(), enabled = !vm.busy && email.isNotBlank())
        Txt(if (vm.lost > 0) "Back to sign in" else "Forgot password? Enter your email, then tap here", 13, color = p.mute, modifier = Modifier.clickable { vm.lost = if (vm.lost > 0) 0 else 1; vm.error = "" })
        if (vm.error.isNotEmpty()) Txt(vm.error, 13, color = p.err)
        PBtn(if (vm.busy) "One moment…" else if (reg) "Create my account" else "Sign in", { vm.signIn(email, pw, reg, name, wa) }, Modifier.fillMaxWidth(), enabled = !vm.busy && email.isNotBlank() && pw.isNotEmpty())
        Txt(if (reg) "I already have an account" else "Create a host account", 14, color = p.mute, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().clickable { reg = !reg; vm.error = "" }.padding(10.dp))
    }
}

// ---------------------------------------------------------------- new collection

@Composable fun Opt(title: String, desc: String, on: Boolean, enabled: Boolean, note: String? = null, onClick: () -> Unit) {
    val p = pal()
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(p.card).border(if (on) 2.dp else 1.dp, if (on) p.solid else p.line, shape).clickable(enabled = enabled, onClick = onClick).padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Txt(title, 14, FontWeight.SemiBold, if (enabled) p.ink else p.mute)
        Txt(desc, 12, color = p.mute)
        if (note != null) Txt(note, 12, color = p.err)
    }
}

@Composable fun CreateScreen(vm: Vm) {
    val p = pal()
    var title by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(if (vm.me?.stk == true) "stk" else "manual") }
    var amounts by remember { mutableStateOf("1000, 2000, 5000") }
    var payTo by remember { mutableStateOf("") }
    Page {
        Header(vm, "New collection", back = { vm.sub = null })
        CardBox {
            Txt("About a minute. You can change everything later.", 13, color = p.mute)
            Spacer(Modifier.height(12.dp))
            Txt("Start from a template", 12, color = p.mute)
            listOf(listOf("Medical", "Medical fund for …", "100000", "500, 1000, 2000"), listOf("Wedding", "Wedding of …", "200000", "1000, 2000, 5000"), listOf("Funeral", "In memory of …", "150000", "500, 1000, 2000"), listOf("Church project", "Building fund", "500000", "200, 500, 1000"), listOf("Chama", "Monthly contribution", "", "1000, 2000, 5000")).chunked(2).forEach { pair ->
                androidx.compose.foundation.layout.Row { pair.forEach { t -> SBtn(t[0], { title = t[1]; target = t[2]; amounts = t[3] }, Modifier.padding(end = 8.dp, top = 8.dp)) } }
            }
            Spacer(Modifier.height(12.dp))
            Field(title, { title = it }, "Mama Njeri's medical fund", label = "What is it for?")
            Spacer(Modifier.height(12.dp))
            Field(target, { target = it }, "100000", keyboard = KeyboardType.Number, label = "Target in KES (optional)")
            Spacer(Modifier.height(14.dp))
            Txt("How will people pay?", 12, color = p.mute)
            Spacer(Modifier.height(6.dp))
            Opt("M-Pesa prompt", "Members enter their number and approve on their phone. Confirmed automatically.", mode == "stk", vm.me?.stk == true, if (vm.me?.stk == true) null else "Set up M-Pesa in Settings first") { mode = "stk" }
            Spacer(Modifier.height(8.dp))
            Opt("My till, Paybill or Pochi", "Members pay you directly. This phone reads the payment messages.", mode == "manual", true) { mode = "manual" }
            Spacer(Modifier.height(12.dp))
            if (mode == "stk") Field(amounts, { amounts = it }, "1000, 2000, 5000", label = "Amounts to offer, separated by commas")
            else Field(payTo, { payTo = it }, "Till 123456 (Jane Doe)", label = "Payment details members will see")
            if (vm.error.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Txt(vm.error, 13, color = p.err) }
            Spacer(Modifier.height(16.dp))
            PBtn(if (vm.busy) "Creating…" else "Create collection", { vm.create(title, target, mode, payTo, amounts) { vm.sub = null; vm.tab = 0 } }, enabled = !vm.busy && title.isNotBlank())
        }
    }
}

// ---------------------------------------------------------------- home

@Composable fun Action(icon: ImageVector, label: String, solid: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = pal()
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.heightIn(min = 70.dp).clip(shape).background(if (solid) p.solid else p.card).border(1.dp, if (solid) p.solid else p.line, shape).clickable(onClick = onClick).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = if (solid) p.solidInk else p.ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Txt(label, 12, FontWeight.SemiBold, if (solid) p.solidInk else p.ink, maxLines = 1)
    }
}

@Composable fun Tick(done: Boolean) {
    val p = pal()
    Box(Modifier.size(22.dp).clip(CircleShape).background(if (done) p.pos else Color.Transparent).border(if (done) 0.dp else 1.5.dp, p.ib, CircleShape), contentAlignment = Alignment.Center) {
        if (done) Icon(Icons.Outlined.Check, null, tint = p.solidInk, modifier = Modifier.size(14.dp))
    }
}

@Composable fun HomeScreen(vm: Vm) {
    val p = pal()
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val c = vm.col
    vm.tick
    Page {
        Header(vm, c?.title ?: "Collections")
        ChipsRow(vm)
        if (c == null) {
            CardBox {
                Txt("No collections yet", 16, FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Txt("Create one to start collecting and sharing the list.", 13, color = p.mute)
                Spacer(Modifier.height(12.dp))
                PBtn("Create a collection", { vm.sub = "new" })
            }
            return@Page
        }
        val toCome = vm.people.sumOf { it.balance }
        val pledged = vm.people.sumOf { it.pledged }
        val pct = if (c.target > 0) minOf(100, Math.round(c.raised * 100.0 / c.target).toInt()) else 0
        val big = kes(c.raised)
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Txt("Total raised · KES", 12, color = p.mute, modifier = Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(99.dp)).background(if (c.active) p.pos.copy(alpha = 0.16f) else p.fill2).padding(horizontal = 12.dp, vertical = 3.dp)) {
                    Txt(if (c.active) "Open" else "Closed", 12, FontWeight.SemiBold, if (c.active) p.pos else p.mute)
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Txt(big, if (big.length > 9) 34 else if (big.length > 7) 42 else 52, FontWeight.Bold, ls = -2.0, maxLines = 1)
                Txt(".00", 22, color = p.mute)
            }
            Txt("${c.count} paid · ${vm.people.size} members" + (if (pledged > 0) " · KES ${kes(toCome)} still to come" else ""), 13, color = p.mute)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Action(Icons.Outlined.Share, "Share list", true, Modifier.weight(1f)) { vm.shareOpen = true }
            Action(Icons.Outlined.ChatBubbleOutline, "Message", false, Modifier.weight(1f)) { vm.tab = 2 }
            Action(Icons.Outlined.QrCode2, "Register", false, Modifier.weight(1f)) { vm.tab = 3 }
            Action(Icons.Outlined.FileDownload, "Import", false, Modifier.weight(1f)) { vm.sub = "phone" }
        }

        // setup checklist
        val phoneDone = Prefs.paired(ctx) && ctx.has(android.Manifest.permission.RECEIVE_SMS) && ctx.has(android.Manifest.permission.READ_SMS)
        val steps = listOf(
            Triple("Create your collection", true, {}),
            Triple("Set up this phone to read payments", phoneDone, { vm.sub = "phone" }),
            Triple("Choose how money reaches you", (vm.me?.stk == true) || c.payTo.isNotEmpty(), { vm.sub = "pay" }),
            Triple("Share the link in your group", Prefs.linked(ctx, c.id), { clip.setText(AnnotatedString(vm.payLink(c))); Prefs.setLinked(ctx, c.id); vm.tick++; vm.toast = "Link copied. Paste it in your group" }),
            Triple("Register your members", vm.people.size > 1, { vm.tab = 3 }),
        )
        if (steps.any { !it.second }) {
            CardBox {
                Row(Modifier.fillMaxWidth()) { Txt("Get started", 16, FontWeight.SemiBold, modifier = Modifier.weight(1f)); Txt("${steps.count { it.second }} of ${steps.size}", 12, color = p.mute) }
                steps.forEach { (t, done, go) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).clickable(enabled = !done, onClick = go), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Tick(done)
                        Txt(t, 13, FontWeight.SemiBold, if (done) p.mute else p.ink, modifier = Modifier.weight(1f))
                        if (!done) Icon(Icons.Outlined.ChevronRight, null, tint = p.mute, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // payments to check
        val review = vm.pays.filter { it.status == "review" }
        if (review.isNotEmpty()) {
            CardBox {
                Txt("Check these payments (${review.size})", 16, FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Txt("These came from bank or wallet messages worded differently. Confirm each before it counts.", 12, color = p.mute)
                review.forEach { r ->
                    Spacer(Modifier.height(10.dp))
                    Line()
                    Spacer(Modifier.height(10.dp))
                    Txt("KES ${kes(r.amount)}" + (if (r.regName.isNotEmpty()) " from ${r.regName}" else "") + "  ·  ${r.via}", 14, FontWeight.SemiBold)
                    var show by remember(r.raw) { mutableStateOf(false) }
                    if (r.raw.isNotEmpty()) Txt(if (show) r.raw else "View message", 12, color = p.mute, modifier = Modifier.clickable { show = !show })
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { PBtn("Count it", { vm.review(r, true) }); SBtn("Dismiss", { vm.review(r, false) }) }
                }
            }
        }

        // progress and target
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CardBox(Modifier.weight(1.15f)) {
                Txt("Progress", 12, color = p.mute)
                Txt("${vm.people.size} members", 16, FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                listOf(
                    Triple("Paid in full", vm.people.count { it.paid > 0 && it.balance == 0L }, true),
                    Triple("Part paid", vm.people.count { it.paid > 0 && it.balance > 0 }, true),
                    Triple("Not yet paid", vm.people.count { it.paid == 0L }, false),
                ).forEach { (l, n, d) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tick(d); Txt(l, 12, modifier = Modifier.weight(1f), maxLines = 1); Txt("$n", 13, FontWeight.SemiBold)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(p.tint1, p.tint2))).padding(14.dp)) {
                    Txt("Target", 12, color = p.deep)
                    Txt(if (c.target > 0) "KES ${kes(c.target)}" else "No target", 18, FontWeight.SemiBold, p.deep, maxLines = 1)
                    if (c.target > 0) {
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(5.dp)).background(p.deep.copy(alpha = 0.18f))) { Box(Modifier.fillMaxWidth(pct / 100f).fillMaxHeight().background(p.deep)) }
                        Spacer(Modifier.height(4.dp))
                        Txt("$pct% reached", 12, color = p.deep)
                    }
                }
            }
        }

        // members and recent payments
        Section("Members", "See all") { vm.tab = 1 }
        CardBox {
            if (!vm.loaded) Txt("Loading…", 13, color = p.mute)
            else if (vm.people.isEmpty()) Txt("No members yet. Show the registration QR so people can sign up.", 13, color = p.mute)
            else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                vm.people.sortedBy { it.first }.take(12).forEach { x ->
                    Column(Modifier.width(64.dp).clickable { vm.tab = 1 }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Av(x.display, 46.dp)
                        Txt(x.display.split(" ").first(), 12, FontWeight.SemiBold, maxLines = 1)
                        Txt(if (x.paid > 0) kes(x.paid) else if (x.pledged > 0) "pledged" else "joined", 11, color = p.mute, maxLines = 1)
                    }
                }
            }
        }
        Section("Recent")
        val paid = vm.pays.filter { it.status == "paid" }.take(6)
        if (paid.isEmpty()) CardBox { Txt("Payments appear here the moment they arrive.", 13, color = p.mute) }
        paid.forEach { r ->
            CardBox(pad = 12.dp, onClick = { vm.receipt = r }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Av(r.who, 40.dp)
                    Column(Modifier.weight(1f)) { Txt(r.who, 14, FontWeight.SemiBold, maxLines = 1); Txt(whenText(r.at), 12, color = p.mute, maxLines = 1) }
                    Txt("+KES ${kes(r.amount)}", 14, FontWeight.SemiBold, p.pos, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
