package app.collections.host

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** A second phone that only forwards payment messages to the treasurer's account. */
@Composable fun RelayScreen(onExit: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var linked by remember { mutableStateOf(Prefs.sp(ctx).getBoolean("relay", false) && Prefs.paired(ctx)) }
    var code by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    fun listen() {
        InboxScanner.markNow(ctx); ListenerService.start(ctx); TickWorker.schedule(ctx)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { got ->
        if (got[Manifest.permission.RECEIVE_SMS] == true && got[Manifest.permission.READ_SMS] == true) { listen(); note = "Listening for payment messages." }
        else note = "Allow SMS access, or this phone cannot forward anything."
    }
    fun permissions() {
        val list = mutableListOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
        if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS)
        ask.launch(list.toTypedArray())
    }
    Column(Modifier.safeDrawingPadding().padding(24.dp)) {
        Text("Relay phone", color = pal().ink, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(if (linked) "This phone forwards the payments it receives to the main account. It sends no texts." else "On the treasurer's phone, open Settings, Account, then Get a relay code.", color = pal().ink)
        Spacer(Modifier.height(16.dp))
        if (!linked) {
            OutlinedTextField(code, { code = it.filter(Char::isDigit) }, label = { Text("6-digit code") })
            Button(enabled = code.length == 6, onClick = {
                scope.launch {
                    val r = withContext(Dispatchers.IO) { try { Api.call(ctx, "POST", "/api/device/pair", JSONObject().put("code", code).put("name", "Relay " + Build.MODEL).toString(), null) } catch (e: Exception) { null } }
                    if (r != null && r.ok) {
                        Prefs.saveServer(ctx, Prefs.server(ctx)); Prefs.saveToken(ctx, r.obj().optString("token"))
                        Prefs.sp(ctx).edit().putBoolean("relay", true).apply(); linked = true; permissions()
                    } else note = "That did not work. Check the code and your connection."
                }
            }) { Text("Connect") }
        } else Button(onClick = { permissions() }) { Text("Allow access and start") }
        Text(note, color = pal().ink)
        TextButton(onClick = { ListenerService.stop(ctx); Prefs.signOut(ctx); Prefs.sp(ctx).edit().remove("relay").apply(); onExit() }) { Text("Stop using as a relay") }
    }
}
