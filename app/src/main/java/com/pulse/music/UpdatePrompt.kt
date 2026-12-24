package com.pulse.music

import android.app.Application
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

private const val SITE = "https://beta.0xhydra.tech"
private const val MAX_BYTES = 150L * 1024 * 1024
private val client by lazy {
    OkHttpClient.Builder().followRedirects(false).callTimeout(3, TimeUnit.MINUTES).build()
}

@Serializable
internal data class AndroidRelease(val versionCode: Int, val versionName: String, val sha256: String, val notes: String = "") {
    fun eligible(installed: Int) = valid() && versionCode > installed
    fun valid() = versionCode > 0 && notes.length <= 2000 &&
        versionName.matches(Regex("""\d+\.\d+\.\d+""")) && sha256.matches(Regex("[a-f0-9]{64}"))

    val filename get() = "Beta-Android-$versionName.apk"
}

private fun latest(): AndroidRelease? {
    val request = Request.Builder().url("$SITE/android-update.json").header("Cache-Control", "no-cache").build()
    return client.newCall(request).execute().use {
        check(it.code == 200)
        Json.decodeFromString<AndroidRelease>(it.peekBody(16384).string())
            .also { release -> check(release.valid()) }
            .takeIf { release -> release.eligible(BuildConfig.VERSION_CODE) }
    }
}

@Suppress("DEPRECATION")
private fun Context.verify(file: File, release: AndroidRelease) {
    val hash = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(65536)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            hash.update(buffer, 0, count)
        }
    }
    check(hash.digest().joinToString("") { "%02x".format(it) } == release.sha256)
    // GET_SIGNATURES also works on API 26–27. Android verifies the signature again at install.
    val archive = checkNotNull(packageManager.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNATURES))
    check(archive.packageName == packageName && PackageInfoCompat.getLongVersionCode(archive) == release.versionCode.toLong())
    val installed = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
    val signatures = checkNotNull(installed.signatures)
    check(signatures.isNotEmpty() && signatures.contentEquals(archive.signatures))
}

private fun Context.onWifi(): Boolean {
    val manager = getSystemService(ConnectivityManager::class.java)
    return manager.getNetworkCapabilities(manager.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
}

private suspend fun Context.prepare(release: AndroidRelease, wifiOnly: Boolean): File? {
    val folder = File(cacheDir, "updates").apply { mkdirs() }
    val apk = File(folder, release.filename)
    if (apk.exists()) {
        if (runCatching { verify(apk, release) }.isSuccess) return apk
        apk.delete()
    }
    if (wifiOnly && !onWifi()) return null
    val temp = File.createTempFile("beta", ".part", folder)
    try {
        val request = Request.Builder().url("$SITE/downloads/${release.filename}").build()
        client.newCall(request).execute().use { response ->
            check(response.code == 200 && response.body.contentLength() <= MAX_BYTES)
            val input = response.body.byteStream()
            temp.outputStream().use { output ->
                val buffer = ByteArray(65536)
                var total = 0L
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    check(total <= MAX_BYTES)
                    if (wifiOnly && total % 524288 < count && !onWifi()) return null
                    output.write(buffer, 0, count)
                }
            }
        }
        verify(temp, release)
        check(temp.renameTo(apk))
        return apk
    } finally {
        temp.delete()
    }
}

internal enum class UpdateStatus {
    IDLE, CHECKING, CURRENT, AVAILABLE, WAITING_WIFI, DOWNLOADING, READY, CHECK_FAILED, DOWNLOAD_FAILED
}

internal fun shouldRemind(code: Int, deferredCode: Int, until: Long, now: Long) =
    code != deferredCode || now >= until

internal class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    var automatic by mutableStateOf(prefs.getBoolean("automatic", true))
        private set
    var wifiOnly by mutableStateOf(prefs.getBoolean("wifi", true))
        private set
    var status by mutableStateOf(UpdateStatus.IDLE)
        private set
    var release by mutableStateOf<AndroidRelease?>(null)
        private set
    var apk by mutableStateOf<File?>(null)
        private set
    var prompt by mutableStateOf(false)
    private var work: Job? = null
    val busy get() = status == UpdateStatus.CHECKING || status == UpdateStatus.DOWNLOADING

    private var lastCheck: Long? = null

    fun onOpen() {
        val elapsed = lastCheck?.let { SystemClock.elapsedRealtime() - it }
        if (automatic && !prompt && status != UpdateStatus.WAITING_WIFI &&
            (elapsed == null || elapsed >= TimeUnit.HOURS.toMillis(1) || status == UpdateStatus.CHECK_FAILED)
        ) checkUpdates()
    }

    fun changeAutomatic(enabled: Boolean) {
        automatic = enabled
        prefs.edit().putBoolean("automatic", enabled).apply()
        if (enabled) checkUpdates() else {
            prompt = false
            cancelPending()
        }
    }

    private fun cancelPending() {
        work?.cancel()
        if (busy) status = if (release == null) UpdateStatus.IDLE else UpdateStatus.AVAILABLE
    }

    fun changeWifi(enabled: Boolean) {
        wifiOnly = enabled
        prefs.edit().putBoolean("wifi", enabled).apply()
        if (status == UpdateStatus.DOWNLOADING || status == UpdateStatus.WAITING_WIFI) {
            cancelPending()
            download(manual = !automatic)
        }
    }

    fun later() {
        prompt = false
        prefs.edit().putInt("deferred", release?.versionCode ?: 0)
            .putLong("until", System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1)).apply()
    }

    fun checkUpdates(manual: Boolean = false) {
        if (busy) return
        lastCheck = SystemClock.elapsedRealtime()
        status = UpdateStatus.CHECKING
        prompt = false
        work = viewModelScope.launch {
            try {
                val next = withContext(Dispatchers.IO) {
                    val next = latest()
                    File(getApplication<Application>().cacheDir, "updates").listFiles()?.filter {
                        it.extension == "apk" && it.name != next?.filename
                    }?.forEach { it.delete() }
                    next
                }
                release = next
                apk = null
                status = if (next == null) UpdateStatus.CURRENT else UpdateStatus.AVAILABLE
                if (next != null && automatic) prepareUpdate(next, manual)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                status = UpdateStatus.CHECK_FAILED
            }
        }
    }

    fun download(manual: Boolean = true) {
        val next = release ?: return
        if (busy) return
        work = viewModelScope.launch { prepareUpdate(next, manual) }
    }

    private suspend fun prepareUpdate(next: AndroidRelease, manual: Boolean) {
        status = UpdateStatus.DOWNLOADING
        val wifi = wifiOnly
        try {
            apk = withContext(Dispatchers.IO) { getApplication<Application>().prepare(next, wifi) }
            status = if (apk == null) UpdateStatus.WAITING_WIFI else UpdateStatus.READY
            prompt = apk != null && (manual || shouldRemind(
                next.versionCode, prefs.getInt("deferred", 0), prefs.getLong("until", 0), System.currentTimeMillis()
            ))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            status = if (wifi && !getApplication<Application>().onWifi()) {
                UpdateStatus.WAITING_WIFI
            } else UpdateStatus.DOWNLOAD_FAILED
        }
    }
}

@Composable
internal fun UpdatePrompt(updates: UpdateViewModel, playing: Boolean) {
    val context = LocalContext.current
    LifecycleStartEffect(updates) {
        updates.onOpen()
        onStopOrDispose { }
    }
    if (updates.status == UpdateStatus.WAITING_WIFI) {
        DisposableEffect(updates) {
            val manager = context.getSystemService(ConnectivityManager::class.java)
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        updates.viewModelScope.launch {
                            if (updates.status == UpdateStatus.WAITING_WIFI && context.onWifi()) {
                                updates.download(manual = !updates.automatic)
                            }
                        }
                    }
                }
            }
            manager.registerDefaultNetworkCallback(callback)
            onDispose { manager.unregisterNetworkCallback(callback) }
        }
    }
    val active by rememberUpdatedState(playing)
    fun install() {
        if (active) return
        runCatching {
            val file = checkNotNull(updates.apk)
            check(file.exists())
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
            context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
            updates.prompt = false
        }.onFailure {
            updates.prompt = false
            Toast.makeText(context, "Unable to open installer. Check for updates again.", Toast.LENGTH_LONG).show()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (updates.prompt && context.packageManager.canRequestPackageInstalls()) install()
    }
    val update = updates.release ?: return
    if (!updates.prompt || playing || updates.apk == null) return
    AlertDialog(
        onDismissRequest = updates::later,
        title = { Text("Beta ${update.versionName} is ready") },
        text = { ReleaseNotes(update, "Installing will close Beta.") },
        dismissButton = { TextButton(onClick = updates::later) { Text("Later") } },
        confirmButton = {
            TextButton(onClick = {
                if (context.packageManager.canRequestPackageInstalls()) install()
                else runCatching {
                    permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                }.onFailure {
                    Toast.makeText(context, "Allow installs from Beta in Android settings.", Toast.LENGTH_LONG).show()
                }
            }) { Text("Install now") }
        },
    )
}
