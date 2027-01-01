package app.collections.host

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val vm: Vm by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val th = vm.col?.theme ?: Prefs.sp(this).getString("theme", "paper")!!
            val dark = if (vm.look == "device") androidx.compose.foundation.isSystemInDarkTheme() else vm.look == "dark"
            AppTheme(if (vm.look == "auto") th else if (!dark) "paper" else if (th == "paper") "forest" else th) { Root(vm) }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.tick++
        if (Prefs.paired(this)) TickWorker.schedule(this)
        if (Prefs.svcOn(this) && Prefs.paired(this) && !ListenerService.running) ListenerService.start(this)
    }
}

@Composable fun Root(vm: Vm) {
    val p = pal()
    val ctx = LocalContext.current
    LaunchedEffect(vm.toast) { vm.toast?.let { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show(); vm.toast = null } }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(p.bg))) { var relay by remember { mutableStateOf(Prefs.sp(ctx).getBoolean("relay", false)) }
        if (relay) RelayScreen { relay = false } else if (!vm.signedIn) {
            AuthScreen(vm)
            androidx.compose.material3.TextButton({ relay = true }, Modifier.align(androidx.compose.ui.Alignment.BottomCenter).navigationBarsPadding()) { androidx.compose.material3.Text("Use as a relay phone", color = p.ink) }
        } else {
            Main(vm)
            LaunchedEffect(Unit) { vm.loadNotice() }
            if (vm.notice.isNotEmpty()) androidx.compose.material3.AlertDialog(onDismissRequest = { vm.notice = "" }, title = { androidx.compose.material3.Text("Announcement") }, text = { androidx.compose.material3.Text(vm.notice) }, confirmButton = { androidx.compose.material3.TextButton({ vm.notice = "" }) { androidx.compose.material3.Text("OK") } })
        } }
}

@Composable fun Main(vm: Vm) {
    val p = pal()
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(vm.col?.theme) { vm.col?.let { Prefs.sp(ctx).edit().putString("theme", it.theme).apply() } }
    LaunchedEffect(vm.signedIn) {
        vm.load()
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { while (true) { vm.refreshQuiet(); delay(5_000) } }
    }
    BackHandler(enabled = vm.sub != null) { vm.sub = if (vm.sub == "settings" || vm.sub == "new") null else "settings" }
    Scaffold(containerColor = Color.Transparent, bottomBar = { BottomBar(vm) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (vm.offline) Box(Modifier.fillMaxWidth().background(p.warn).padding(10.dp)) { Txt("You are offline. Payments are still recorded; this catches up when you are back online.", 12, FontWeight.SemiBold, p.warnInk) }
            when (vm.sub) {
                null -> when (vm.tab) { 0 -> HomeScreen(vm); 1 -> MembersScreen(vm); 2 -> MessagesScreen(vm); else -> MoreScreen(vm) }
                "new" -> CreateScreen(vm)
                else -> SettingsHost(vm)
            }
        }
    }
    vm.receipt?.let { ReceiptSheet(vm, it) }
    if (vm.shareOpen) ShareSheet(vm)
}

@Composable fun BottomBar(vm: Vm) {
    val p = pal()
    val items = listOf(
        Triple(0, "Home", Icons.Outlined.Home), Triple(1, "Members", Icons.Outlined.Groups), Triple(-1, "Share", Icons.Outlined.Share),
        Triple(2, "Messages", Icons.Outlined.ChatBubbleOutline), Triple(3, "More", Icons.Outlined.MoreHoriz),
    )
    NavigationBar(containerColor = p.card) {
        items.forEach { (i, label, icon) ->
            NavigationBarItem(
                selected = i >= 0 && vm.sub == null && vm.tab == i,
                onClick = { if (i < 0) vm.shareOpen = true else { vm.sub = null; vm.tab = i } },
                icon = { Icon(icon, label) },
                label = { Txt(label, 11, FontWeight.SemiBold) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = p.solid, selectedTextColor = p.solid, indicatorColor = p.fill2, unselectedIconColor = p.mute, unselectedTextColor = p.mute),
            )
        }
    }
}
