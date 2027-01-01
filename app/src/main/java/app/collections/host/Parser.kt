package app.collections.host

import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

/** One payment found in a message. Only these facts ever leave the phone, never the message itself. */
data class Rec(
    val receipt: String,
    val amount: Double,
    val name: String,
    val phone: String,
    val account: String,
    val time: String,
    val review: Boolean,
    val via: String,
    val raw: String,
) {
    fun toJson(): JSONObject = JSONObject().put("receipt", receipt).put("amount", amount).put("name", name).put("phone", phone)
        .put("account", account).put("time", time).put("review", review).put("via", via).put("raw", raw)
}

/** Reads M-Pesa style "received" messages and, for other senders, bank credit alerts. Mirrors the server's parser. */
object Parser {
    private val PHONE = Regex("""(?:\+?254|0)[17]\d{8}|(?:\+?254|0)?[17]\d{0,2}\*+\d{3}""")
    private val SPACES = Regex("""[\s\u00A0]+""")
    private val WORD = Regex("""\b\w""")
    private val RC = Regex("""\b(?=[A-Z0-9]*\d)([A-Z0-9]{10})\s+Confirmed""")
    private val RECEIVED = Regex("""received""", RegexOption.IGNORE_CASE)
    private val AM = Regex("""Ksh\.?\s?([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val FR = Regex("""from\s+(.+?)(?:\s+for\s+account|\s+on\s+\d{1,2}/\d{1,2}/\d{2,4}|\s+at\s+\d|\.\s|\s+Account|\s+New\s|\s+Transaction|$)""", RegexOption.IGNORE_CASE)
    private val AC = Regex("""for\s+account\s+(.+?)\s+on\s+\d{1,2}/\d{1,2}/\d{2,4}""", RegexOption.IGNORE_CASE)
    private val DT = Regex("""on\s+(\d{1,2})/(\d{1,2})/(\d{2,4})\s+at\s+(\d{1,2}:\d{2})\s*(AM|PM)?""", RegexOption.IGNORE_CASE)
    private val CREDIT = Regex("""\b(received|credited|credit|deposit(?:ed)?)\b""", RegexOption.IGNORE_CASE)
    private val DEBIT = Regex("""\b(debit(?:ed)?|withdraw(?:n|al)?|sent to|paid to|purchase|airtime|bundle)\b""", RegexOption.IGNORE_CASE)
    private val BAM = Regex("""(?:KES|KSH)\.?\s?([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val BNAME = Regex("""\b(?:from|by)\s+([A-Za-z][A-Za-z.'\- ]{2,40}?)(?=\s+(?:on|at|ref|via|for|acc|a/c|account|to)\b|[.,;]|$)""", RegexOption.IGNORE_CASE)

    private fun clean(s: String) = SPACES.replace(s, " ").trim()
    private fun title(s: String) = WORD.replace(s.lowercase()) { it.value.uppercase() }
    private fun sha1(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun normPhone(p: String): String {
        if (p.isEmpty()) return ""
        val x = p.removePrefix("+")
        if (x.contains('*')) return if (x.startsWith("0")) "254" + x.substring(1) else x
        val d = x.filter { it.isDigit() }
        return if (Regex("""^0[17]\d{8}$""").matches(d)) "254" + d.substring(1) else d
    }

    /** "JOHN DOE 0712345678", "254712345678 JOHN DOE" or "2547***345 JOHN DOE" gives (phone, name). */
    private fun who(seg: String): Pair<String, String> {
        val raw = PHONE.find(seg)?.value ?: ""
        val rest = if (raw.isEmpty()) seg else seg.replaceFirst(raw, "")
        return Pair(normPhone(raw), title(clean(rest.replace("-", " ").replace("\u2013", " "))))
    }

    private fun whenIso(d: String, mo: String, y: String, hm: String, ap: String): String = try {
        val parts = hm.split(":")
        var h = parts[0].toInt()
        val mi = parts[1].toInt()
        if (ap.equals("PM", true) && h < 12) h += 12
        if (ap.equals("AM", true) && h == 12) h = 0
        val yy = if (y.length == 2) 2000 + y.toInt() else y.toInt()
        LocalDateTime.of(yy, mo.toInt(), d.toInt(), h, mi).toInstant(ZoneOffset.ofHours(3)).toString()
    } catch (e: Exception) { Instant.now().toString() }

    fun parseSms(raw: String): Rec? {
        val t = clean(raw)
        val rc = RC.find(t) ?: return null
        if (!RECEIVED.containsMatchIn(t)) return null
        val am = AM.find(t) ?: return null
        val fr = FR.find(t) ?: return null
        val amount = am.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val dt = DT.find(t)
        val (phone, name) = who(fr.groupValues[1])
        val time = if (dt != null) whenIso(dt.groupValues[1], dt.groupValues[2], dt.groupValues[3], dt.groupValues[4], dt.groupValues[5]) else Instant.now().toString()
        return Rec(rc.groupValues[1], amount, name, phone, AC.find(t)?.groupValues?.get(1)?.trim() ?: "", time, false, "", "")
    }

    /** Banks word their alerts differently, so these are always held for the treasurer to confirm. */
    fun parseBank(raw: String, sender: String): Rec? {
        val t = clean(raw)
        if (!CREDIT.containsMatchIn(t) || DEBIT.containsMatchIn(t)) return null
        val am = BAM.find(t) ?: return null
        val amount = am.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val nm = BNAME.find(t)
        val ph = PHONE.find(t)
        return Rec("B" + sha1("$sender|$t").substring(0, 9).uppercase(), amount, if (nm != null) title(clean(nm.groupValues[1])) else "",
            if (ph != null) normPhone(ph.value) else "", "", Instant.now().toString(), true, sender, t.take(300))
    }

    fun parse(sender: String, body: String): Rec? {
        parseSms(body)?.let { return it }
        return if (!sender.contains("mpesa", true)) parseBank(body, sender) else null
    }
}
