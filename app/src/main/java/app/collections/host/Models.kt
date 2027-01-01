package app.collections.host

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun JSONObject.str(k: String): String = if (isNull(k)) "" else optString(k, "")
fun JSONArray.objs(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
fun JSONArray.strs(): List<String> = (0 until length()).map { getString(it) }
fun kes(n: Long): String = String.format(Locale.US, "%,d", n)
fun whenText(iso: String): String = try {
    DateTimeFormatter.ofPattern("d MMM, HH:mm").withZone(ZoneId.of("Africa/Nairobi")).format(Instant.parse(iso))
} catch (e: Exception) { "" }

data class Me(val name: String, val waNumber: String, val publicUrl: String, val stk: Boolean, val devices: Int, val listen: String)
data class Col(
    val id: String, val slug: String, val title: String, val target: Long, val raised: Long, val count: Int,
    val active: Boolean, val code: String, val mode: String, val payTo: String, val theme: String,
)
data class Person(
    val name: String, val regName: String, val phones: List<String>, val paid: Long, val pledged: Long, val balance: Long,
    val first: String, val due: String, val label: String, val nameMatch: Boolean, val paymentIds: List<String>, val pledgeIds: List<String>,
) {
    val display: String get() = name.ifEmpty { regName.ifEmpty { "Member" } }
    val fullPhone: String? get() = phones.firstOrNull { it.isNotEmpty() && !it.contains('*') && !it.startsWith("h:") }
}
data class Pay(
    val id: String, val status: String, val name: String, val regName: String, val phone: String, val amount: Long,
    val source: String, val receipt: String, val createdAt: String, val paidAt: String, val via: String, val raw: String,
) {
    val who: String get() = name.ifEmpty { regName.ifEmpty { if (phone.isNotEmpty() && !phone.startsWith("h:")) phone else "Someone" } }
    val at: String get() = paidAt.ifEmpty { createdAt }
}

fun JSONObject.toMe() = Me(str("name"), str("waNumber"), str("publicUrl"), optBoolean("stkEnabled"), optInt("devices"), str("listenCollection"))
fun JSONObject.toCol() = Col(str("id"), str("slug"), str("title"), optLong("target"), optDouble("raised", 0.0).toLong(), optInt("count"), optBoolean("active", true), str("code"), str("mode").ifEmpty { "stk" }, str("payTo"), str("theme").ifEmpty { "paper" })
fun JSONObject.toPerson() = Person(
    str("name"), str("regName"), (optJSONArray("phones") ?: JSONArray()).strs(), optDouble("paid", 0.0).toLong(), optDouble("pledged", 0.0).toLong(),
    optDouble("balance", 0.0).toLong(), str("first"), str("due"), str("label"), optBoolean("nameMatch"),
    (optJSONArray("paymentIds") ?: JSONArray()).strs(), (optJSONArray("pledgeIds") ?: JSONArray()).strs(),
)
fun JSONObject.toPay() = Pay(str("id"), str("status"), str("name"), str("regName"), str("phone"), optDouble("amount", 0.0).toLong(), str("source"), str("receipt"), str("createdAt"), str("paidAt"), str("via"), str("raw"))

/** The numbered list the treasurer posts in the group. Numbered in the order people joined. */
fun shareText(c: Col, people: List<Person>, url: String, everyone: Boolean): String {
    val rows = people.sortedBy { it.first }.filter { everyone || it.paid > 0 }
    val pledged = people.sumOf { it.pledged }
    val toCome = people.sumOf { it.balance }
    val pct = if (c.target > 0) minOf(100, Math.round(c.raised * 100.0 / c.target).toInt()) else 0
    val lines = ArrayList<String>()
    lines.add("\u2705 ${c.title}")
    lines.add(if (c.target > 0) "Raised KES ${kes(c.raised)} of ${kes(c.target)} ($pct%)" else "Raised KES ${kes(c.raised)}")
    if (pledged > 0) lines.add("Pledged KES ${kes(pledged)}, KES ${kes(toCome)} still to come")
    lines.add("")
    if (rows.isEmpty()) lines.add("No contributions yet.")
    rows.forEachIndexed { i, x ->
        val w = "${i + 1}. ${x.label.ifEmpty { x.display }}"
        lines.add(
            when {
                !everyone -> "$w: KES ${kes(x.paid)}"
                x.pledged == 0L && x.paid == 0L -> "$w: registered"
                x.pledged == 0L -> "$w: paid KES ${kes(x.paid)}"
                x.paid > 0 -> "$w: paid KES ${kes(x.paid)} of ${kes(x.pledged)}" + (if (x.balance > 0) ", balance ${kes(x.balance)}" else "")
                else -> "$w: pledged KES ${kes(x.pledged)}, not yet paid"
            }
        )
    }
    lines.add("")
    lines.add("Contribute here: $url")
    return lines.joinToString("\n")
}
