package app.collections.host

import org.json.JSONObject

data class Rec(val amount: Double, val name: String, val phone: String, val receipt: String, val review: Boolean) {
    fun toJson(): JSONObject = JSONObject().put("amount", amount).put("name", name).put("phone", phone)
        .put("receipt", receipt).put("review", review)
}

/** Draft: written from the usual M-Pesa "you have received" wording. Test with real messages. */
object Parser {
    private val mpesa = Regex("""^\s*([A-Z0-9]{10})\s+Confirmed\.?\s*You have received\s+Ksh\s?([\d,]+(?:\.\d\d)?)\s+from\s+(.+?)\s+([\d*]{9,13})?\s*on\s+\d""", RegexOption.IGNORE_CASE)

    fun parse(sender: String, body: String): Rec? {
        if (!sender.replace("-", "").contains("MPESA", true)) return null
        val m = mpesa.find(body) ?: return null
        val (code, amt, name, phone) = m.destructured
        return Rec(amt.replace(",", "").toDouble(), name.trim(), phone, code, false)
    }
}
