package com.bocchifan.app.data

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Busca versiones nuevas en los Releases de GitHub del repositorio de APKs y las instala.
 *
 * Para publicar una actualización basta con crear un Release en ese repositorio con una etiqueta
 * como `v1.2.1` y el `.apk` adjunto: la app compara la etiqueta con su propia versión.
 * El texto del Release se muestra como "Novedades".
 */
object AppUpdater {
    private const val TAG = "AppUpdater"
    private const val LATEST_RELEASE = "https://api.github.com/repos/ItsThemassii/AppBocchiTheRock-apk/releases/latest"
    private const val APK_MIME = "application/vnd.android.package-archive"

    data class Release(val version: String, val notes: String, val apkUrl: String, val sizeBytes: Long) {
        val sizeMb: Int get() = ((sizeBytes + 512 * 1024) / (1024 * 1024)).toInt()
    }

    enum class Failure { Network, Download }

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Available(val release: Release) : State
        /** [progress] va de 0 a 1, o es negativo si aún no se sabe el tamaño. */
        data class Downloading(val release: Release, val progress: Float) : State
        data class Ready(val release: Release, val file: File) : State
        data class NeedsPermission(val release: Release, val file: File) : State
        data class Failed(val failure: Failure) : State
    }

    private val _state = mutableStateOf<State>(State.Idle)
    val state: androidx.compose.runtime.State<State> = _state

    /** true cuando hay que mostrar el aviso de "¡Nueva versión!" (solo en la búsqueda automática). */
    val showPrompt = mutableStateOf(false)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var app: Context? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    /** Búsqueda silenciosa al abrir la app: si falla no dice nada, si hay versión nueva muestra el aviso. */
    fun checkOnLaunch() = check(auto = true)

    fun checkNow() = check(auto = false)

    private fun check(auto: Boolean) {
        val context = app ?: return
        if (_state.value is State.Checking || _state.value is State.Downloading) return
        _state.value = State.Checking
        scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { fetchLatest() } }
            val release = result.getOrNull()
            _state.value = when {
                result.isFailure -> {
                    Log.w(TAG, "No se pudo buscar actualizaciones", result.exceptionOrNull())
                    if (auto) State.Idle else State.Failed(Failure.Network)
                }
                release != null && isNewer(release.version, installedVersion(context)) -> {
                    if (auto) showPrompt.value = true
                    State.Available(release)
                }
                else -> if (auto) State.Idle else State.UpToDate
            }
        }
    }

    private fun fetchLatest(): Release? {
        val conn = URL(LATEST_RELEASE).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "BocchiFan-app")
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets") ?: return null
            val apk = (0 until assets.length())
                .map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
                ?: return null
            return Release(
                version = json.optString("tag_name").trimStart('v', 'V'),
                notes = json.optString("body").trim(),
                apkUrl = apk.optString("browser_download_url"),
                sizeBytes = apk.optLong("size"),
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun installedVersion(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "0"

    /** Compara versiones tipo "1.2.10" número a número ("1.2.10" es más nueva que "1.2.9"). */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.split('.', '-', ' ').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Descarga el APK con el gestor de descargas de Android (con notificación) y luego abre el instalador. */
    fun download(release: Release) {
        val context = app ?: return
        if (_state.value is State.Downloading) return
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        if (dir == null) {
            _state.value = State.Failed(Failure.Download)
            return
        }
        dir.listFiles { f -> f.name.endsWith(".apk") }?.forEach { it.delete() } // borra descargas anteriores
        val file = File(dir, "BocchiFan-${release.version}.apk")
        val manager = context.getSystemService(DownloadManager::class.java)
        val id = runCatching {
            manager.enqueue(
                DownloadManager.Request(Uri.parse(release.apkUrl))
                    .setTitle("Bocchi Fan ${release.version}")
                    .setMimeType(APK_MIME)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                    .setDestinationUri(Uri.fromFile(file)),
            )
        }.getOrElse {
            Log.w(TAG, "No se pudo iniciar la descarga", it)
            _state.value = State.Failed(Failure.Download)
            return
        }
        _state.value = State.Downloading(release, -1f)
        scope.launch {
            while (true) {
                delay(400)
                val status = withContext(Dispatchers.IO) { queryDownload(manager, id) }
                when {
                    status == null || status.first == DownloadManager.STATUS_FAILED -> {
                        _state.value = State.Failed(Failure.Download)
                        return@launch
                    }
                    status.first == DownloadManager.STATUS_SUCCESSFUL -> {
                        _state.value = State.Ready(release, file)
                        install()
                        return@launch
                    }
                    else -> _state.value = State.Downloading(release, status.second)
                }
            }
        }
    }

    /** (estado, progreso) de una descarga, o null si ya no existe (por ejemplo, si se canceló). */
    private fun queryDownload(manager: DownloadManager, id: Long): Pair<Int, Float>? =
        manager.query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (!c.moveToFirst()) return null
            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            status to if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else -1f
        }

    /** Abre el instalador de Android con el APK descargado (o pide el permiso si aún no lo hay). */
    fun install() {
        val context = app ?: return
        val (release, file) = when (val s = _state.value) {
            is State.Ready -> s.release to s.file
            is State.NeedsPermission -> s.release to s.file
            else -> return
        }
        if (!file.exists()) {
            _state.value = State.Available(release)
            return
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            _state.value = State.NeedsPermission(release, file)
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        _state.value = State.Ready(release, file)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, APK_MIME)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { Log.w(TAG, "No se pudo abrir el instalador", it) }
    }

    /** Al volver a la app desde los ajustes del permiso, sigue con la instalación si ya se concedió. */
    fun onResume() {
        val context = app ?: return
        if (_state.value is State.NeedsPermission && context.packageManager.canRequestPackageInstalls()) install()
    }
}
