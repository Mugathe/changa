package app.collections.host

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** An editable list saved whole to the server. Used for the budget and for contacts. */
@Composable fun ListCard(vm: Vm, title: String, url: String, fields: List<Pair<String, String>>, starter: List<String> = emptyList()) {
    var rows by remember(url) { mutableStateOf<List<Map<String, String>>>(emptyList()) }
    var ready by remember(url) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    fun read(a: JSONArray) = (0 until a.length()).map { i -> fields.associate { (k, _) -> k to a.getJSONObject(i).optString(k) } }
    LaunchedEffect(url) { val r = vm.req("GET", url); if (r.ok) { rows = read(r.arr()); ready = true } }
    CardBox {
        Text(title, color = pal().ink, fontWeight = FontWeight.SemiBold)
        if (!ready) Text("Loading…", color = pal().mute) else {
            if (rows.isEmpty() && starter.isNotEmpty()) SBtn("Start with common items", { rows = starter.map { mapOf("name" to it) } })
            rows.forEachIndexed { i, row ->
                fields.forEach { (k, label) ->
                    OutlinedTextField(row[k] ?: "", { v -> rows = rows.mapIndexed { j, r -> if (j == i) r + (k to v) else r } }, label = { Text(label) }, singleLine = true)
                }
                row["phone"]?.takeIf { it.isNotBlank() }?.let { ph -> SBtn("Call", { ctx.openUrl("tel:$ph") }) }
                SBtn("Remove", { rows = rows.filterIndexed { j, _ -> j != i } }, danger = true)
                Spacer(Modifier.height(10.dp))
            }
            if ("planned" in fields.map { it.first }) {
                val planned = rows.sumOf { it["planned"]?.toLongOrNull() ?: 0L }
                val spent = rows.sumOf { it["spent"]?.toLongOrNull() ?: 0L }
                Text("Planned KES $planned · Spent KES $spent · Left KES ${planned - spent}", color = pal().mute)
            }
            SBtn("Add", { rows = rows + emptyMap<String, String>() })
            PBtn("Save", { scope.launch {
                val items = JSONArray(rows.map { JSONObject(it) })
                val r = vm.req("PUT", url, JSONObject().put("items", items))
                if (r.ok) { rows = read(r.arr()); vm.toast = "Saved" } else vm.toast = "Could not save"
            } })
        }
    }
}
