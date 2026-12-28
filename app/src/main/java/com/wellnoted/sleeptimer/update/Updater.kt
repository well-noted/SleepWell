package com.wellnoted.sleeptimer.update

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import com.wellnoted.sleeptimer.data.TimerStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data object Downloading : UpdateState
    data class Ready(val version: String, val apk: File) : UpdateState
    data object Failed : UpdateState
}

/**
 * The only part of SleepWell that uses the network, and only after the user turns on updates. It asks GitHub
 * for the latest release and downloads its APK; Android's installer asks the user before installing it, and
 * refuses an APK signed with a different key.
 */
object Updater {
    private const val TAG = "Updater"
    private const val LATEST = "https://api.github.com/repos/well-noted/SleepWell/releases/latest"
    private const val ASSET = "SleepWell.apk"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Called whenever the app comes to the front. Does nothing unless updates are on and a check is due. */
    fun checkIfDue(context: Context) {
        val store = TimerStore.get(context)
        if (!store.settings.value.updatesEnabled) return
        // A downloaded update is forgotten when the process ends, so look again (the file is reused).
        val due = store.updateAvailable || VersionMath.isDue(store.lastUpdateCheck, System.currentTimeMillis())
        if (due) check(context)
    }

    @Synchronized
    fun check(context: Context) {
        val current = _state.value
        if (current == UpdateState.Checking || current == UpdateState.Downloading || current is UpdateState.Ready) return
        _state.value = UpdateState.Checking
        val app = context.applicationContext
        scope.launch {
            _state.value = try {
                fetch(app)
            } catch (e: Exception) {
                // Offline, rate limited or an unexpected reply: try again next time.
                Log.w(TAG, "Update check failed", e)
                UpdateState.Failed
            }
        }
    }

    /** Hands the downloaded APK to Android's installer, which asks the user to confirm. */
    fun install(context: Context, ready: UpdateState.Ready) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", ready.apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun fetch(context: Context): UpdateState {
        val store = TimerStore.get(context)
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        val release = JSONObject(open(LATEST).use { it.reader().readText() })
        val tag = release.getString("tag_name")
        val dir = File(context.cacheDir, "updates")
        store.lastUpdateCheck = System.currentTimeMillis()
        if (!VersionMath.isNewer(tag, installed)) {
            store.updateAvailable = false
            dir.deleteRecursively()
            return UpdateState.UpToDate
        }
        store.updateAvailable = true

        val version = tag.removePrefix("v")
        val apk = File(dir, "SleepWell-$version.apk")
        if (!apk.exists()) {
            _state.value = UpdateState.Downloading
            val assets = release.getJSONArray("assets")
            val url = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name") == ASSET }
                ?.getString("browser_download_url")
                ?: throw IOException("Release $tag has no $ASSET")
            dir.deleteRecursively()
            dir.mkdirs()
            val part = File(dir, "download.part")
            open(url).use { input -> part.outputStream().use { input.copyTo(it) } }
            if (!part.renameTo(apk)) throw IOException("Couldn't save the download")
        }
        if (context.packageManager.getPackageArchiveInfo(apk.path, 0)?.packageName != context.packageName) {
            apk.delete()
            throw IOException("The download is not a SleepWell APK")
        }
        return UpdateState.Ready(version, apk)
    }

    private fun open(url: String): java.io.InputStream {
        require(url.startsWith("https://"))
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("User-Agent", "SleepWell")
        if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
        return connection.inputStream
    }
}
