package com.schoolweb.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import kotlin.math.max

// ---- Enrollment maths (pure Kotlin so it can be unit tested) ----

data class Row(val cls: String, val cat: String, val boys: Int, val girls: Int)
data class Group(val name: String, val boys: Int, val girls: Int) { val total get() = boys + girls }

/** Filters by category/class ("" = all) and groups by class, or by category when only a class is picked. */
fun groupEnrollments(rows: List<Row>, cat: String, cls: String): List<Group> {
    val byCategory = cls.isNotEmpty() && cat.isEmpty()
    return rows.filter { (cat.isEmpty() || it.cat == cat) && (cls.isEmpty() || it.cls == cls) }
        .groupBy { if (byCategory) it.cat else it.cls }
        .map { (k, g) -> Group(k, g.sumOf { it.boys }, g.sumOf { it.girls }) }
}

// ---- JSON helpers: the app works directly on the same data.json the website uses ----

fun JSONObject.s(key: String): String = optString(key, "")
fun JSONObject.list(key: String): List<JSONObject> =
    optJSONArray(key)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
fun JSONObject.school(): JSONObject = optJSONObject("school") ?: JSONObject()
fun JSONObject.rows(): List<Row> = list("enrollments").map { Row(it.s("class"), it.s("category"), it.optInt("boys"), it.optInt("girls")) }
fun JSONObject.copy(): JSONObject = JSONObject(toString())
fun JSONArray.swap(i: Int, j: Int) { val a = get(i); put(i, get(j)); put(j, a) }

class SessionExpired : IOException("Your admin session expired. Log in again — your edits are kept.")

/**
 * Holds the school data shown on every screen. It comes from the school server (server.js),
 * and the last copy is kept on the phone so the app still opens offline.
 */
class Store(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("school", Context.MODE_PRIVATE)
    private val cache = File(ctx.filesDir, "data.json")

    var baseUrl by mutableStateOf(normalize(prefs.getString("url", null) ?: ctx.getString(R.string.site_url)))
        private set
    var data by mutableStateOf(runCatching { JSONObject(cache.readText()) }.getOrNull())
        private set
    var token by mutableStateOf<String?>(null)

    fun setServer(url: String) {
        baseUrl = normalize(url)
        prefs.edit().putString("url", baseUrl).apply()
    }

    /** Full address for a photo path stored in the data, e.g. "uploads/x.jpg". */
    fun img(src: String): String? = when {
        src.isBlank() -> null
        src.startsWith("http://") || src.startsWith("https://") -> src
        else -> baseUrl + src.trimStart('/')
    }

    /** Reloads from the server. Returns a message for the user, or null on success. */
    suspend fun refresh(): String? = attempt {
        val text = http("GET", "api/data")
        data = JSONObject(text)
        withContext(Dispatchers.IO) { cache.writeText(text) }
    }

    suspend fun login(user: String, pass: String): String? = attempt {
        val body = JSONObject().put("user", user).put("pass", pass).toString()
        token = JSONObject(http("POST", "api/login", body)).getString("token")
    }

    suspend fun save(draft: JSONObject): String? = attempt {
        http("PUT", "api/data", draft.toString(), auth = true)
        data = draft.copy()
        withContext(Dispatchers.IO) { cache.writeText(draft.toString()) }
    }

    /** Shrinks the photo (max 1600 px, JPEG) and uploads it. Returns the stored path. */
    suspend fun upload(uri: Uri): String {
        val dataUrl = withContext(Dispatchers.IO) {
            val bmp = decode(uri) ?: throw IOException("That file isn't a photo the app can read.")
            val k = minOf(1f, 1600f / max(bmp.width, bmp.height))
            val scaled = if (k < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true) else bmp
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }
        val body = JSONObject().put("name", "photo").put("data", dataUrl).toString()
        return JSONObject(http("POST", "api/upload", body, auth = true)).getString("src")
    }

    private fun decode(uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            // ImageDecoder applies the camera's rotation; target size keeps memory low for big photos.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
                val s = minOf(1f, 2000f / max(info.size.width, info.size.height))
                d.setTargetSize((info.size.width * s).toInt().coerceAtLeast(1), (info.size.height * s).toInt().coerceAtLeast(1))
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    private suspend fun attempt(block: suspend () -> Unit): String? = try {
        block(); null
    } catch (e: SessionExpired) {
        token = null; e.message
    } catch (e: Exception) {
        friendly(e)
    }

    private fun friendly(e: Exception): String = when (e) {
        is UnknownHostException, is ConnectException -> "Can't reach the school server at $baseUrl. Check the internet connection or the server address."
        is SocketTimeoutException -> "The school server took too long to answer. Try again."
        is IOException -> e.message ?: "Something went wrong talking to the school server."
        else -> "The school server sent something unexpected. Check the server address."
    }

    private suspend fun http(method: String, path: String, body: String? = null, auth: Boolean = false): String =
        withContext(Dispatchers.IO) {
            val c = URL(baseUrl + path).openConnection() as HttpURLConnection
            try {
                c.requestMethod = method
                c.connectTimeout = 10_000
                c.readTimeout = 60_000
                c.useCaches = false
                c.setRequestProperty("Content-Type", "application/json")
                if (auth) c.setRequestProperty("Authorization", "Bearer ${token ?: throw SessionExpired()}")
                if (body != null) {
                    c.doOutput = true
                    c.outputStream.use { it.write(body.toByteArray()) }
                }
                val code = c.responseCode
                val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                if (code == 401 && auth) throw SessionExpired()
                if (code >= 400) throw IOException(runCatching { JSONObject(text).getString("error") }.getOrDefault("The server answered with error $code."))
                text
            } finally {
                c.disconnect()
            }
        }

    companion object {
        fun normalize(url: String): String {
            var u = url.trim()
            if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://$u"
            return u.trimEnd('/') + "/"
        }
    }
}
