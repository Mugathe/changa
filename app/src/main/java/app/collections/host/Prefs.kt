package app.collections.host

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Everything the phone remembers: server address, sign-in, senders to listen to, and a short activity log. */
object Prefs {
    // Matched as "the sender's name contains this", ignoring case and spaces.
    val DEFAULT_SENDERS = listOf("MPESA", "AIRTEL", "KCB", "EQUITY", "COOP", "FAMILY", "NCBA", "ABSA", "UNAITAS", "AMICA", "VISA", "STANBIC", "DTB")

    private fun sp(c: Context) = c.getSharedPreferences("host", Context.MODE_PRIVATE)

    fun server(c: Context): String { val s = sp(c).getString("server", "") ?: ""; return if (s.isNotEmpty()) s else BuildConfig.SERVER_URL }
    fun saveServer(c: Context, s: String) = sp(c).edit().putString("server", s.trim().trimEnd('/')).apply()
    fun user(c: Context) = sp(c).getString("user", "") ?: ""
    fun saveUser(c: Context, t: String) = sp(c).edit().putString("user", t).apply()
    fun token(c: Context) = sp(c).getString("token", "") ?: ""
    fun saveToken(c: Context, t: String) = sp(c).edit().putString("token", t).apply()
    fun paired(c: Context) = server(c).isNotEmpty() && token(c).isNotEmpty()
    fun signOut(c: Context) = sp(c).edit().remove("user").remove("token").apply()

    fun senders(c: Context): List<String> =
        sp(c).getString("senders", null)?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: DEFAULT_SENDERS
    fun saveSenders(c: Context, list: List<String>) = sp(c).edit().putString("senders", list.joinToString(",")).apply()
    fun matches(c: Context, sender: String): Boolean {
        val s = sender.uppercase().replace(" ", "")
        return senders(c).any { s.contains(it.uppercase().replace(" ", "")) }
    }

    fun svcOn(c: Context) = sp(c).getBoolean("svc", false)
    fun setSvc(c: Context, on: Boolean) = sp(c).edit().putBoolean("svc", on).apply()
    fun linked(c: Context, collectionId: String) = sp(c).getBoolean("linked:$collectionId", false)
    fun setLinked(c: Context, collectionId: String) = sp(c).edit().putBoolean("linked:$collectionId", true).apply()
    fun lastSmsId(c: Context) = sp(c).getLong("lastId", 0L)
    fun setLastSmsId(c: Context, v: Long) = sp(c).edit().putLong("lastId", v).apply()
    fun lastBroadcast(c: Context) = sp(c).getLong("lastBc", 0L)
    fun setLastBroadcast(c: Context, v: Long) = sp(c).edit().putLong("lastBc", v).apply()
    fun lastScan(c: Context) = sp(c).getString("lastScan", "") ?: ""
    fun setLastScan(c: Context, s: String) = sp(c).edit().putString("lastScan", s).apply()
    fun note(c: Context) = sp(c).getString("note", "") ?: ""
    fun setNote(c: Context, t: String) = sp(c).edit().putString("note", t).apply()

    /** A short activity log. Only the sender is kept, never the message. */
    fun log(c: Context, sender: String, result: String, count: Boolean = true): String {
        val old = events(c)
        val fresh = JSONArray().put(JSONObject().put("t", System.currentTimeMillis()).put("sender", sender).put("result", result))
        for (i in 0 until minOf(old.length(), 19)) fresh.put(old.get(i))
        sp(c).edit().putString("events", fresh.toString()).putInt("seen", sp(c).getInt("seen", 0) + (if (count) 1 else 0)).apply()
        return result
    }
    fun events(c: Context): JSONArray = try { JSONArray(sp(c).getString("events", "[]")) } catch (e: Exception) { JSONArray() }
    fun seen(c: Context) = sp(c).getInt("seen", 0)
}
