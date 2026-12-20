package com.otamatab

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** New versions are GitHub releases: the tag is the version and OtamaTab.apk is attached. */
object Update {
    const val REPO = "https://github.com/Jose94D/OtamaTab"
    private const val LATEST = "https://api.github.com/repos/Jose94D/OtamaTab/releases/latest"

    /** True when [tag] ("v0.1.7") is a later version than [current] ("0.1.6"). */
    fun newer(tag: String, current: String): Boolean {
        fun parts(v: String) = v.trimStart('v', 'V').split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val a = parts(tag); val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    class Release(val version: String, val apk: String, val notes: String)

    /** After "Más tarde", the same [version] waits a day; a newer one is offered right away. */
    fun waiting(version: String, laterVersion: String?, laterAt: Long, now: Long) =
        version == laterVersion && now - laterAt in 0 until 24 * 60 * 60 * 1000L

    /**
     * The release notes' first section as plain text: Markdown marks removed, later sections (like "Instalar") dropped.
     * In English it is the "## What's new" section, when the release has one.
     */
    fun notes(body: String): String {
        val all = body.lines().map { it.trim() }
        val lines = all.drop(maxOf(0, all.indexOf(tr("## Novedades", "## What's new"))))
        val start = lines.indexOfFirst { it.isNotBlank() && !it.startsWith("#") }
        if (start < 0) return ""
        val end = lines.drop(start).indexOfFirst { it.startsWith("#") }.let { if (it < 0) lines.size else start + it }
        return lines.subList(start, end).joinToString("\n").replace("**", "").replace("`", "")
            .replace(Regex("(?m)^[-*] "), "• ").trim()
    }

    fun installed(context: Context) = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""

    /** The latest release when it is newer than [current], else null. Throws when GitHub cannot be reached. */
    fun check(current: String): Release? {
        val o = JSONObject(open(LATEST).inputStream.bufferedReader().use { it.readText() })
        val tag = o.getString("tag_name")
        val assets = o.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
            .first { it.getString("name").endsWith(".apk") }.getString("browser_download_url")
        return if (newer(tag, current)) Release(tag.trimStart('v'), apk, notes(o.optString("body"))) else null
    }

    /** Downloads the APK to [to], reporting progress 0..1. */
    fun download(url: String, to: File, onProgress: (Float) -> Unit) {
        val c = open(url)  // GitHub answers with a redirect to its file host, which HttpURLConnection follows.
        val total = c.contentLengthLong
        to.parentFile!!.mkdirs()
        c.inputStream.use { input ->
            to.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n); done += n
                    if (total > 0) onProgress(done.toFloat() / total)
                }
            }
        }
    }

    /** Opens Android's installer; the first time it asks to allow installs from OtamaTab. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000; readTimeout = 20_000
        if (responseCode !in 200..299) error("HTTP $responseCode")
    }
}

/** On start, asks GitHub for a newer version and offers to download and install it. */
@Composable
fun UpdateCheck() {
    val context = LocalContext.current
    var found by remember { mutableStateOf<Update.Release?>(null) }
    val prefs = remember { context.getSharedPreferences("otamatab", Context.MODE_PRIVATE) }
    LaunchedEffect(Unit) {
        // The phone may still be connecting when the app opens, so a failed check is tried again for about a minute.
        val r = listOf(0L, 5L, 15L, 45L).firstNotNullOfOrNull { wait ->
            delay(wait * 1000)
            withContext(Dispatchers.IO) { runCatching { Update.check(Update.installed(context)) } }.takeIf { it.isSuccess }
        }?.getOrNull() ?: return@LaunchedEffect
        if (!Update.waiting(r.version, prefs.getString("laterVersion", null), prefs.getLong("laterAt", 0), System.currentTimeMillis())) found = r
    }
    found?.let { r ->
        UpdateDialog(r) { later ->
            if (later) prefs.edit().putString("laterVersion", r.version).putLong("laterAt", System.currentTimeMillis()).apply()
            found = null
        }
    }
}

/** What is new in [release], and the button that downloads and installs it. [onClose] gets true for "Más tarde". */
@Composable
fun UpdateDialog(release: Update.Release, onClose: (later: Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Float?>(null) }  // null until the download starts
    var failed by remember { mutableStateOf(false) }
    val version = release.version
    AlertDialog(
        onDismissRequest = { if (progress == null) onClose(true) },
        title = { Text(tr("Hay una versión nueva", "There is a new version")) },
        text = {
            Text(
                when {
                    failed -> tr("No pude descargar la versión $version. Revisa tu conexión e inténtalo de nuevo.", "I couldn't download version $version. Check your connection and try again.")
                    progress != null -> tr("Descargando la versión $version… ${(progress!! * 100).toInt()}%", "Downloading version $version… ${(progress!! * 100).toInt()}%")
                    else -> tr("OtamaTab $version ya está disponible.", "OtamaTab $version is available.") +
                        (if (release.notes.isNotEmpty()) tr("\n\nNovedades:\n${release.notes}", "\n\nWhat's new:\n${release.notes}") else "") +
                        tr("\n\nAl actualizar, tus tabs y tu calibración se mantienen.", "\n\nUpdating keeps your tabs and your calibration.")
                },
                // Long notes scroll inside the dialog instead of pushing the buttons off screen.
                Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(enabled = progress == null || failed, onClick = {
                failed = false; progress = 0f
                scope.launch {
                    val apk = File(context.cacheDir, "update/OtamaTab.apk")
                    val ok = withContext(Dispatchers.IO) {
                        runCatching { Update.download(release.apk, apk) { p -> progress = p } }.isSuccess
                    }
                    if (ok) { onClose(false); Update.install(context, apk) } else failed = true
                }
            }) { Text(if (failed) tr("Reintentar", "Retry") else tr("Actualizar", "Update")) }
        },
        dismissButton = {
            TextButton(enabled = progress == null || failed, onClick = { onClose(true) }) { Text(tr("Más tarde", "Later")) }
        },
    )
}
