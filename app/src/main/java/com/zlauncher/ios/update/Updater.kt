package com.zlauncher.ios.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.zlauncher.ios.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Release(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val publishedAt: String,
)

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Available(val release: Release) : UpdateStatus
    data class Downloading(val release: Release, val progress: Float) : UpdateStatus
    data class Installing(val release: Release) : UpdateStatus
    data class Error(val message: String, val release: Release? = null) : UpdateStatus
}

/**
 * Checks GitHub Releases of [BuildConfig.GITHUB_REPO] for a newer version, downloads the APK
 * and installs it over the current app (same signature), from inside the app.
 */
object Updater {
    private val _status = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val status: StateFlow<UpdateStatus> = _status
    private var lastCheck = 0L

    val currentVersion: String get() = BuildConfig.VERSION_NAME
    val isLite: Boolean get() = BuildConfig.EDITION == "lite"

    /** Downloads only over HTTPS from GitHub (release files are served by githubusercontent.com). */
    private fun isTrustedUrl(u: String?): Boolean = runCatching {
        val url = URL(u)
        val host = url.host.lowercase()
        url.protocol == "https" && (host == "github.com" || host == "api.github.com" || host.endsWith(".githubusercontent.com"))
    }.getOrDefault(false)

    private fun sha256(bytes: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Suppress("DEPRECATION")
    private fun signers(info: android.content.pm.PackageInfo?): Set<String> {
        info ?: return emptySet()
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.let { si ->
                if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
            }
        } else {
            info.signatures
        }
        return sigs.orEmpty().map { sha256(it.toByteArray()) }.toSet()
    }

    /**
     * Refuses anything that isn't a newer build of this same app signed with the same key,
     * so a tampered or foreign APK can never be installed by the updater.
     */
    @Suppress("DEPRECATION")
    private fun verify(ctx: Context, apk: File): String? {
        val pm = ctx.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            android.content.pm.PackageManager.GET_SIGNATURES
        }
        val archive = pm.getPackageArchiveInfo(apk.absolutePath, flags) ?: return "O arquivo baixado está corrompido."
        if (archive.packageName != ctx.packageName) return "O arquivo baixado não é do Z Launcher iOS."
        val installed = pm.getPackageInfo(ctx.packageName, flags)
        val newCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) archive.longVersionCode else archive.versionCode.toLong()
        val oldCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) installed.longVersionCode else installed.versionCode.toLong()
        if (newCode <= oldCode) return "O arquivo baixado não é uma versão mais nova."
        val a = signers(archive)
        val b = signers(installed)
        if (a.isEmpty() || b.isEmpty() || a.intersect(b).isEmpty()) return "A assinatura da atualização não confere. Instalação bloqueada por segurança."
        return null
    }

    /** "1.10.2" > "1.9" — compares number by number. */
    fun isNewer(remote: String, local: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").removePrefix("V")
            .split('.', '-', '+').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Checks at most once every 6 hours unless [force]. */
    suspend fun check(force: Boolean = false) {
        val s = _status.value
        if (s is UpdateStatus.Downloading || s is UpdateStatus.Installing) return
        if (!force && System.currentTimeMillis() - lastCheck < 6 * 3600_000L && s !is UpdateStatus.Idle) return
        lastCheck = System.currentTimeMillis()
        _status.value = UpdateStatus.Checking
        _status.value = withContext(Dispatchers.IO) {
            try {
                val conn = URL("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest")
                    .openConnection() as HttpURLConnection
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "ZLauncherIOS-Updater")
                conn.connectTimeout = 15_000
                conn.readTimeout = 15_000
                when (conn.responseCode) {
                    200 -> {
                        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                        val tag = json.optString("tag_name")
                        val assets = json.optJSONArray("assets")
                        var apk: JSONObject? = null
                        if (assets != null) {
                            for (i in 0 until assets.length()) {
                                val a = assets.getJSONObject(i)
                                val name = a.optString("name")
                                val isLiteAsset = name.contains("lite", ignoreCase = true)
                                // Each edition only ever updates to its own edition.
                                if (name.endsWith(".apk", ignoreCase = true) && isLiteAsset == isLite &&
                                    isTrustedUrl(a.optString("browser_download_url"))
                                ) {
                                    apk = a
                                    break
                                }
                            }
                        }
                        if (apk == null || !isNewer(tag, currentVersion)) {
                            UpdateStatus.UpToDate
                        } else {
                            UpdateStatus.Available(
                                Release(
                                    version = tag.removePrefix("v"),
                                    notes = json.optString("body").trim(),
                                    apkUrl = apk.optString("browser_download_url"),
                                    sizeBytes = apk.optLong("size"),
                                    publishedAt = json.optString("published_at"),
                                ),
                            )
                        }
                    }
                    404 -> UpdateStatus.UpToDate
                    else -> UpdateStatus.Error("O servidor respondeu ${conn.responseCode}. Tente novamente mais tarde.")
                }
            } catch (e: Exception) {
                UpdateStatus.Error("Não foi possível verificar atualizações. Verifique sua conexão com a internet.")
            }
        }
    }

    fun canInstall(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ctx.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Downloads the release APK and hands it to the system installer. */
    suspend fun downloadAndInstall(ctx: Context, release: Release) {
        val app = ctx.applicationContext
        _status.value = UpdateStatus.Downloading(release, 0f)
        val file = withContext(Dispatchers.IO) {
            try {
                val dir = File(app.cacheDir, "updates").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val out = File(dir, "ZLauncherIOS-${release.version}.apk")
                if (!isTrustedUrl(release.apkUrl)) error("untrusted url")
                var url = URL(release.apkUrl)
                var conn: HttpURLConnection
                var redirects = 0
                while (true) {
                    conn = url.openConnection() as HttpURLConnection
                    conn.instanceFollowRedirects = false
                    conn.setRequestProperty("User-Agent", "ZLauncherIOS-Updater")
                    conn.connectTimeout = 20_000
                    conn.readTimeout = 30_000
                    val code = conn.responseCode
                    if (code in 300..399 && redirects < 5) {
                        url = URL(url, conn.getHeaderField("Location"))
                        if (!isTrustedUrl(url.toString())) error("untrusted redirect")
                        redirects++
                        continue
                    }
                    if (code != 200) error("HTTP $code")
                    break
                }
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.sizeBytes
                conn.inputStream.use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        var read: Int
                        var done = 0L
                        var lastEmit = 0L
                        while (input.read(buf).also { read = it } >= 0) {
                            output.write(buf, 0, read)
                            done += read
                            if (total > 0 && done - lastEmit > 128 * 1024) {
                                lastEmit = done
                                _status.value = UpdateStatus.Downloading(release, (done.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                out
            } catch (e: Exception) {
                null
            }
        }
        if (file == null) {
            _status.value = UpdateStatus.Error("O download falhou. Verifique sua conexão e tente novamente.", release)
            return
        }
        val problem = withContext(Dispatchers.IO) { runCatching { verify(app, file) }.getOrElse { "Não foi possível verificar a atualização." } }
        if (problem != null) {
            file.delete()
            _status.value = UpdateStatus.Error(problem, release)
            return
        }
        _status.value = UpdateStatus.Installing(release)
        val ok = withContext(Dispatchers.IO) { install(app, file) }
        if (!ok) _status.value = UpdateStatus.Error("Não foi possível iniciar a instalação.", release)
    }

    private fun install(ctx: Context, apk: File): Boolean = try {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(ctx, InstallReceiver::class.java).setAction(InstallReceiver.ACTION)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(ctx, id, intent, flags)
            session.commit(pi.intentSender)
        }
        true
    } catch (e: Exception) {
        false
    }

    internal fun onInstallFailed(message: String?) {
        val r = when (val s = _status.value) {
            is UpdateStatus.Installing -> s.release
            is UpdateStatus.Downloading -> s.release
            else -> null
        }
        _status.value = UpdateStatus.Error(message ?: "A instalação foi cancelada.", r)
    }
}
