package app.collections.host

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Api {
    data class Res(val code: Int, val body: String) {
        val ok get() = code in 200..299
        fun obj(): JSONObject = try { JSONObject(body) } catch (e: Exception) { JSONObject() }
        fun arr(): JSONArray = try { JSONArray(body) } catch (e: Exception) { JSONArray() }
    }

    /** PATCH and DELETE are sent as POST with an override header, which Android's HTTP client handles reliably. */
    fun call(c: Context, method: String, path: String, json: String? = null, token: String? = null): Res {
        val h = URL(Prefs.server(c) + path).openConnection() as HttpURLConnection
        try {
            val real = if (method == "PATCH" || method == "DELETE") "POST" else method
            h.requestMethod = real
            h.connectTimeout = 15000
            h.readTimeout = 25000
            h.setRequestProperty("Content-Type", "application/json")
            h.setRequestProperty("ngrok-skip-browser-warning", "1")
            if (real != method) h.setRequestProperty("X-HTTP-Method-Override", method)
            if (!token.isNullOrEmpty()) h.setRequestProperty("Authorization", "Bearer $token")
            if (json != null || real == "POST") {
                h.doOutput = true
                h.outputStream.use { it.write((json ?: "{}").toByteArray()) }
            }
            val code = h.responseCode
            val stream = if (code in 200..299) h.inputStream else h.errorStream
            return Res(code, stream?.bufferedReader()?.use { it.readText() } ?: "")
        } finally {
            h.disconnect()
        }
    }
}
