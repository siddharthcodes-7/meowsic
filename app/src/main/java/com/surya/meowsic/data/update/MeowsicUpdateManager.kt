package com.surya.meowsic.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.surya.meowsic.BuildConfig
import com.surya.meowsic.data.security.SecurityValidators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

data class MeowsicUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseTitle: String,
    val changelog: List<String>,
    val apkUrl: String,
    val downloadPageUrl: String,
    val forceUpdate: Boolean
)

data class MeowsicAnnouncement(
    val id: String,
    val title: String,
    val message: String,
    val buttonText: String = "Got it",
    val actionUrl: String = "",
    val enabled: Boolean = true
)

data class MeowsicRemoteCheckResult(
    val update: MeowsicUpdateInfo? = null,
    val announcement: MeowsicAnnouncement? = null
)

object MeowsicUpdateManager {

    const val UPDATE_MANIFEST_URL = "https://getmeowsic.vercel.app/version.json"
    const val DEFAULT_APK_URL =
        "https://github.com/siddharthcodes-7/meowsic/releases/latest/download/Meowsic-debug.apk"
    const val WEBSITE_URL = "https://getmeowsic.vercel.app"

    private const val PREFS_NAME = "meowsic_update_prefs"
    private const val KEY_DISMISSED_VERSION = "dismissed_version_tag"
    private const val KEY_DISMISSED_ANNOUNCEMENT = "dismissed_announcement_id"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Fetches https://getmeowsic.vercel.app/version.json on Dispatchers.IO.
     * Returns any pending in-app Update Popup and/or in-app Announcement Popup.
     */
    suspend fun checkRemote(
        context: Context,
        isManualCheck: Boolean = false
    ): MeowsicRemoteCheckResult = try {
        fetchRemoteOrThrow(context, isManualCheck)
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        MeowsicRemoteCheckResult()
    }

    /**
     * Fetches https://getmeowsic.vercel.app/version.json on Dispatchers.IO, throwing on
     * network/HTTP failures so background workers can schedule retries cleanly.
     */
    internal suspend fun fetchRemoteOrThrow(
        context: Context,
        isManualCheck: Boolean = false
    ): MeowsicRemoteCheckResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$UPDATE_MANIFEST_URL?t=${System.currentTimeMillis()}")
            .header("Cache-Control", "no-cache")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = SecurityValidators.readBoundedUtf8(response.body).orEmpty()
            if (body.isBlank()) return@withContext MeowsicRemoteCheckResult()

            val json = JSONObject(body)
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

            // 1. Check App Update
            val remoteCode = json.optInt("versionCode", 0)
            val remoteName = json.optString("versionName", "")
                .ifBlank { json.optString("version", "") }
                .removePrefix("v")
                .trim()

            val isNewerByCode = remoteCode > 0 && remoteCode > BuildConfig.VERSION_CODE
            val isNewerBySemVer = remoteName.isNotBlank() &&
                compareSemVer(remoteName, BuildConfig.VERSION_NAME.removePrefix("v")) > 0

            val updateInfo = if (isNewerByCode || isNewerBySemVer) {
                val versionTag = if (remoteCode > 0) "$remoteCode:$remoteName" else remoteName
                val force = json.optBoolean("forceUpdate", false)
                val dismissedTag = prefs.getString(KEY_DISMISSED_VERSION, null)

                if (isManualCheck || force || dismissedTag != versionTag) {
                    val displayVersion = remoteName.ifBlank { "$remoteCode" }
                    MeowsicUpdateInfo(
                        versionCode = remoteCode,
                        versionName = displayVersion,
                        releaseTitle = json.optString("releaseTitle", "")
                            .ifBlank { json.optString("title", "Meowsic v$displayVersion is here") },
                        changelog = parseChangelog(json),
                        apkUrl = json.optString("apkUrl", "")
                            .ifBlank { json.optString("downloadUrl", "") }
                            .ifBlank { json.optString("url", "") }
                            .ifBlank { DEFAULT_APK_URL },
                        downloadPageUrl = json.optString("downloadPageUrl", WEBSITE_URL)
                            .ifBlank { WEBSITE_URL },
                        forceUpdate = force
                    )
                } else null
            } else null

            // 2. Check Optional In-App Announcement Popup
            val annObj = json.optJSONObject("announcement")
            val announcement = if (annObj != null && annObj.optBoolean("enabled", true)) {
                val annId = annObj.optString("id", "").trim()
                val annTitle = annObj.optString("title", "").trim()
                val annMessage = annObj.optString("message", "").trim()
                val dismissedAnnId = prefs.getString(KEY_DISMISSED_ANNOUNCEMENT, null)
                if (annId.isNotBlank() && annMessage.isNotBlank() && dismissedAnnId != annId) {
                    MeowsicAnnouncement(
                        id = annId,
                        title = annTitle.ifBlank { "Meowsic Notice" },
                        message = annMessage,
                        buttonText = annObj.optString("buttonText", "Got it").ifBlank { "Got it" },
                        actionUrl = annObj.optString("actionUrl", "").trim(),
                        enabled = true
                    )
                } else null
            } else null

            MeowsicRemoteCheckResult(update = updateInfo, announcement = announcement)
        }
    }

    private fun parseChangelog(json: JSONObject): List<String> {
        val raw = json.opt("changelog") ?: json.opt("releaseNotes") ?: json.opt("notes")
        return when (raw) {
            is JSONArray -> (0 until raw.length())
                .mapNotNull { raw.optString(it)?.trim()?.takeIf { s -> s.isNotBlank() } }
            is String -> raw.lines()
                .map { it.trim().removePrefix("-").removePrefix("•").trim() }
                .filter { it.isNotBlank() }
            else -> emptyList()
        }
    }

    private fun compareSemVer(remote: String, local: String): Int {
        val r = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val l = local.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(r.size, l.size)
        for (i in 0 until maxLen) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }
        return 0
    }

    fun dismissVersion(context: Context, info: MeowsicUpdateInfo) {
        val tag = if (info.versionCode > 0) "${info.versionCode}:${info.versionName}" else info.versionName
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_VERSION, tag)
            .apply()
    }

    fun dismissAnnouncement(context: Context, announcementId: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_ANNOUNCEMENT, announcementId)
            .apply()
    }

    fun isAnnouncementDismissed(context: Context, announcementId: String): Boolean {
        if (announcementId.isBlank()) return true
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DISMISSED_ANNOUNCEMENT, null) == announcementId
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        info: MeowsicUpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val targetUrl = info.apkUrl.ifBlank { DEFAULT_APK_URL }
        if (!targetUrl.startsWith("https://")) {
            val fallbackUrl = info.downloadPageUrl.takeIf { it.startsWith("https://") } ?: WEBSITE_URL
            withContext(Dispatchers.Main) { openInBrowser(context, fallbackUrl) }
            return@withContext Result.success(Unit)
        }

        var apkFile: File? = null
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { it.delete() }
            val safeVersion = info.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { info.versionCode.toString() }
            apkFile = SecurityValidators.resolveContainedChild(updatesDir, "Meowsic-v$safeVersion.apk")
                ?: error("Invalid APK cache path")

            val request = Request.Builder().url(targetUrl).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("Empty body")
                val totalBytes = body.contentLength()
                var lastReportedProgress = -1f

                body.byteStream().use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val nextProgress = (downloaded.toFloat() / totalBytes).coerceIn(0f, 1f)
                                if (nextProgress - lastReportedProgress >= 0.01f || downloaded >= totalBytes) {
                                    lastReportedProgress = nextProgress
                                    withContext(Dispatchers.Main) {
                                        onProgress(nextProgress)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val completedApk = apkFile
            withContext(Dispatchers.Main) { launchApkInstaller(context, completedApk) }
            Result.success(Unit)
        } catch (e: Exception) {
            apkFile?.delete()
            Result.failure(e)
        }
    }

    private fun launchApkInstaller(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.update.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    fun openInBrowser(context: Context, url: String) {
        if (!url.startsWith("https://")) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
