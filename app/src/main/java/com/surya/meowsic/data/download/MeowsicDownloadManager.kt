package com.surya.meowsic.data.download

import android.content.Context
import android.net.Uri
import android.util.Log
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.preferences.MeowsicAppearancePrefs
import com.surya.meowsic.data.security.SecurityValidators
import com.surya.meowsic.data.stream.NewPipeDownloader
import com.surya.meowsic.data.stream.YouTubeStreamResolver
import com.surya.meowsic.domain.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class DownloadedSong(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val localAudioPath: String,
    val localThumbPath: String,
    val remoteThumbUrl: String,
    val fileSizeBytes: Long,
    val downloadedAt: Long
)

sealed class DownloadStatus {
    data object NotDownloaded : DownloadStatus()
    data class Downloading(val progress: Float) : DownloadStatus() // 0f..1f
    data object Downloaded : DownloadStatus()
    data class Failed(val reason: String) : DownloadStatus()
}

/**
 * Offline song download engine backed by YouTubeStreamResolver, OkHttpClient,
 * internal app storage (filesDir/downloads/), and a lightweight JSON metadata index.
 */
object MeowsicDownloadManager {

    private const val TAG = "MeowsicDownloadManager"
    private const val DOWNLOADS_DIR_NAME = "downloads"
    private const val INDEX_FILE_NAME = "index.json"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val indexLock = Any()

    @Volatile
    private var initialized = false

    @Volatile
    private var downloadsDir: File? = null

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(SecurityValidators.ssrfSafeDns)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(false)
            .addNetworkInterceptor { chain ->
                val req = chain.request()
                val cleanedReq = if (!SecurityValidators.isDomainOrSubdomainHttps(
                        req.url.toString(),
                        SecurityValidators.YOUTUBE_COOKIE_BASE_DOMAINS
                    )
                ) {
                    req.newBuilder().removeHeader("Cookie").build()
                } else {
                    req
                }
                chain.proceed(cleanedReq)
            }
            .build()
    }

    private val _activeSongs = MutableStateFlow<Map<String, Song>>(emptyMap())
    val activeSongs = _activeSongs.asStateFlow()

    private val _downloadedSongs = MutableStateFlow<List<DownloadedSong>>(emptyList())
    val downloadedSongs: StateFlow<List<DownloadedSong>> = _downloadedSongs.asStateFlow()

    private val _downloadStates = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadStatus>> = _downloadStates.asStateFlow()

    /**
     * Loads downloads/index.json on Dispatchers.IO, verifies each file exists on disk,
     * prunes missing entries, and populates StateFlows.
     */
    fun init(context: Context) {
        val appContext = context.applicationContext
        val dir = File(appContext.filesDir, DOWNLOADS_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        downloadsDir = dir

        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
        }

        scope.launch {
            reloadIndexFromDisk(dir)
        }
    }

    private fun ensureDir(context: Context): File {
        val existing = downloadsDir
        if (existing != null) {
            if (!existing.exists()) existing.mkdirs()
            return existing
        }
        val dir = File(context.applicationContext.filesDir, DOWNLOADS_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        downloadsDir = dir
        return dir
    }

    private fun validatedIdOrNull(videoId: String?): String? {
        return SecurityValidators.sanitizeValidatedMediaId(videoId)
    }

    private fun reloadIndexFromDisk(dir: File) {
        synchronized(indexLock) {
            val indexFile = File(dir, INDEX_FILE_NAME)
            if (!indexFile.exists()) {
                _downloadedSongs.value = emptyList()
                return
            }

            val loaded = mutableListOf<DownloadedSong>()
            var needsPrune = false

            runCatching {
                val raw = indexFile.readText()
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = validatedIdOrNull(obj.optString("id", ""))
                    val audioPath = obj.optString("localAudioPath", "").trim()
                    if (id == null || audioPath.isBlank()) {
                        needsPrune = true
                        continue
                    }
                    val audioFile = SecurityValidators.resolveContainedFile(dir, File(audioPath))
                    if (audioFile == null || !audioFile.exists() || audioFile.length() <= 0L) {
                        needsPrune = true
                        continue
                    }
                    val thumbPath = obj.optString("localThumbPath", "").trim()
                    val containedThumb = if (thumbPath.isNotBlank()) {
                        SecurityValidators.resolveContainedFile(dir, File(thumbPath))
                    } else null
                    val verifiedThumbPath = if (containedThumb != null && containedThumb.exists() && containedThumb.length() > 0L) {
                        containedThumb.absolutePath
                    } else ""

                    loaded.add(
                        DownloadedSong(
                            id = id,
                            title = obj.optString("title", "Unknown Title"),
                            artist = obj.optString("artist", "Unknown Artist"),
                            durationMs = obj.optLong("durationMs", 0L),
                            localAudioPath = audioFile.absolutePath,
                            localThumbPath = verifiedThumbPath,
                            remoteThumbUrl = obj.optString("remoteThumbUrl", ""),
                            fileSizeBytes = audioFile.length(),
                            downloadedAt = obj.optLong("downloadedAt", audioFile.lastModified())
                        )
                    )
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to parse downloads index.json", err)
            }

            val sorted = loaded.sortedByDescending { it.downloadedAt }
            if (needsPrune) {
                writeIndexLocked(dir, sorted)
            }

            _downloadedSongs.value = sorted
            _downloadStates.update { current ->
                val updated = current.toMutableMap()
                sorted.forEach { song ->
                    if (updated[song.id] !is DownloadStatus.Downloading) {
                        updated[song.id] = DownloadStatus.Downloaded
                    }
                }
                updated
            }
        }
    }

    /**
     * Downloads audio and cover art for [song] into internal app storage.
     */
    fun downloadSong(context: Context, song: Song, durationMs: Long = 0L) {
        val sId = validatedIdOrNull(song.id) ?: return
        val appContext = context.applicationContext
        val dir = ensureDir(appContext)
        if (!initialized) {
            init(appContext)
        }

        // Prevent duplicate concurrent downloads for the same track
        if (activeJobs[sId]?.isActive == true) {
            return
        }

        // If already downloaded & valid on disk, ensure state reflects Downloaded
        val existingUri = getLocalAudioUri(sId)
        if (existingUri != null && _downloadedSongs.value.any { it.id == sId }) {
            updateDownloadState(sId, DownloadStatus.Downloaded)
            return
        }

        val partFile = SecurityValidators.resolveContainedChild(dir, "$sId.part") ?: return
        val finalFile = SecurityValidators.resolveContainedChild(dir, "$sId.audio") ?: return
        val thumbPartFile = SecurityValidators.resolveContainedChild(dir, "$sId.jpg.part") ?: return
        val thumbFile = SecurityValidators.resolveContainedChild(dir, "$sId.jpg") ?: return

        val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {

            try {
                updateDownloadState(sId, DownloadStatus.Downloading(0f))

                // 1. Resolve playable stream URL honoring user's Download quality preference
                val targetQuality = MeowsicAppearancePrefs.downloadQuality.value
                var streamUrl = YouTubeStreamResolver.resolveAudioStream(
                    videoIdOrUrl = sId,
                    forceRefresh = false,
                    downloadQuality = targetQuality
                )
                if (streamUrl.isNullOrBlank()) {
                    throw IllegalStateException("Could not resolve audio stream")
                }

                // 2. Download audio stream to .part file (retry once with fresh URL on 403/410)
                var downloaded = runCatching {
                    streamUrlToFile(
                        url = streamUrl,
                        destFile = partFile,
                        onProgress = { progress ->
                            updateDownloadState(sId, DownloadStatus.Downloading(progress))
                        }
                    )
                }

                if (downloaded.isFailure && downloaded.exceptionOrNull() !is CancellationException) {
                    Log.w(TAG, "Initial download stream failed for $sId, refreshing stream URL", downloaded.exceptionOrNull())
                    YouTubeStreamResolver.invalidate(sId)
                    val refreshedUrl = YouTubeStreamResolver.resolveAudioStream(
                        videoIdOrUrl = sId,
                        forceRefresh = true,
                        downloadQuality = targetQuality
                    )
                    if (!refreshedUrl.isNullOrBlank()) {
                        streamUrl = refreshedUrl
                        if (partFile.exists()) partFile.delete()
                        downloaded = runCatching {
                            streamUrlToFile(
                                url = refreshedUrl,
                                destFile = partFile,
                                onProgress = { progress ->
                                    updateDownloadState(sId, DownloadStatus.Downloading(progress))
                                }
                            )
                        }
                    }
                }

                downloaded.getOrThrow()
                ensureActive()

                if (!partFile.exists() || partFile.length() <= 0L) {
                    throw IllegalStateException("Downloaded audio file is empty")
                }

                // 3. Atomic rename .part -> .audio
                if (finalFile.exists()) finalFile.delete()
                val renamed = partFile.renameTo(finalFile)
                if (!renamed) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                // 4. Download cover artwork locally for 100% offline display
                val highResThumbUrl = upgradeThumbUrl(song.thumbnailUrl, sId)
                val localThumbPath = if (highResThumbUrl.isNotBlank()) {
                    val artSuccess = runCatching {
                        downloadSmallFile(highResThumbUrl, thumbPartFile)
                        if (thumbPartFile.exists() && thumbPartFile.length() > 0L) {
                            if (thumbFile.exists()) thumbFile.delete()
                            if (!thumbPartFile.renameTo(thumbFile)) {
                                thumbPartFile.copyTo(thumbFile, overwrite = true)
                                thumbPartFile.delete()
                            }
                            true
                        } else false
                    }.getOrDefault(false)
                    if (artSuccess && thumbFile.exists()) thumbFile.absolutePath else ""
                } else ""

                // 5. Persist metadata entry
                val resolvedDurationMs = if (durationMs > 0L) durationMs else parseDurationTextMs(song.duration)
                val entry = DownloadedSong(
                    id = sId,
                    title = song.title,
                    artist = song.artist,
                    durationMs = resolvedDurationMs,
                    localAudioPath = finalFile.absolutePath,
                    localThumbPath = localThumbPath,
                    remoteThumbUrl = highResThumbUrl,
                    fileSizeBytes = finalFile.length(),
                    downloadedAt = System.currentTimeMillis()
                )

                synchronized(indexLock) {
                    val updatedList = (_downloadedSongs.value.filterNot { it.id == sId } + entry)
                        .sortedByDescending { it.downloadedAt }
                    writeIndexLocked(dir, updatedList)
                    _downloadedSongs.value = updatedList
                }

                updateDownloadState(sId, DownloadStatus.Downloaded)
                Log.d(TAG, "Successfully downloaded ${song.title} (${formatFileSize(finalFile.length())})")
            } catch (ce: CancellationException) {
                if (partFile.exists()) partFile.delete()
                if (thumbPartFile.exists()) thumbPartFile.delete()
                val hasComplete = finalFile.exists() && finalFile.length() > 0L
                updateDownloadState(
                    sId,
                    if (hasComplete) DownloadStatus.Downloaded else DownloadStatus.NotDownloaded
                )
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Failed to download ${song.title} ($sId)", e)
                if (partFile.exists()) partFile.delete()
                if (thumbPartFile.exists()) thumbPartFile.delete()
                updateDownloadState(
                    sId,
                    DownloadStatus.Failed(e.localizedMessage ?: "Download failed")
                )
            }
        }
        if (activeJobs.putIfAbsent(sId, job) != null) {
            job.cancel()
            return
        }
        _activeSongs.update { it + (sId to song.copy(id = sId)) }
        job.invokeOnCompletion {
            if (activeJobs.remove(sId, job)) _activeSongs.update { it - sId }
        }
        job.start()
    }

    /**
     * Cancels an in-progress download cleanly and removes temporary .part files.
     */
    fun cancelDownload(videoId: String) {
        val sId = validatedIdOrNull(videoId) ?: return
        activeJobs[sId]?.cancel()
        _activeSongs.update { it - sId }
        val dir = downloadsDir
        if (dir != null) {
            SecurityValidators.resolveContainedChild(dir, "$sId.part")?.delete()
            SecurityValidators.resolveContainedChild(dir, "$sId.jpg.part")?.delete()
        }
        val hasAudio = getLocalAudioUri(sId) != null
        updateDownloadState(
            sId,
            if (hasAudio) DownloadStatus.Downloaded else DownloadStatus.NotDownloaded
        )
    }

    /**
     * Deletes a downloaded track and its cached artwork from disk and index.json.
     */
    fun deleteDownload(context: Context, videoId: String) {
        val sId = validatedIdOrNull(videoId) ?: return
        val dir = ensureDir(context)
        activeJobs[sId]?.cancel()
        _activeSongs.update { it - sId }

        scope.launch {
            SecurityValidators.resolveContainedChild(dir, "$sId.part")?.delete()
            SecurityValidators.resolveContainedChild(dir, "$sId.audio")?.delete()
            SecurityValidators.resolveContainedChild(dir, "$sId.jpg.part")?.delete()
            SecurityValidators.resolveContainedChild(dir, "$sId.jpg")?.delete()

            synchronized(indexLock) {
                val existing = _downloadedSongs.value.firstOrNull { it.id == sId }
                if (existing != null) {
                    runCatching {
                        SecurityValidators.resolveContainedFile(dir, File(existing.localAudioPath))?.delete()
                    }
                    if (existing.localThumbPath.isNotBlank()) {
                        runCatching {
                            SecurityValidators.resolveContainedFile(dir, File(existing.localThumbPath))?.delete()
                        }
                    }
                }
                val updatedList = _downloadedSongs.value.filterNot { it.id == sId }
                writeIndexLocked(dir, updatedList)
                _downloadedSongs.value = updatedList
            }

            updateDownloadState(sId, DownloadStatus.NotDownloaded)
        }
    }

    /**
     * Returns file:// Uri if downloads/${videoId}.audio exists and is > 16 KB (non-corrupt), else null.
     */
    fun getLocalAudioUri(videoId: String): Uri? {
        val sId = validatedIdOrNull(videoId) ?: return null
        val dir = downloadsDir ?: return null
        val indexed = _downloadedSongs.value.firstOrNull { it.id == sId }
        if (indexed != null) {
            val file = SecurityValidators.resolveContainedFile(dir, File(indexed.localAudioPath))
            if (file != null && file.exists() && file.length() > 16_384L) {
                return Uri.fromFile(file)
            }
        }
        val fallbackFile = SecurityValidators.resolveContainedChild(dir, "$sId.audio")
        return if (fallbackFile != null && fallbackFile.exists() && fallbackFile.length() > 16_384L) {
            Uri.fromFile(fallbackFile)
        } else null
    }

    /**
     * Returns local cached artwork Uri if available offline, else null.
     */
    fun getLocalArtworkUri(videoId: String): Uri? {
        val sId = validatedIdOrNull(videoId) ?: return null
        val dir = downloadsDir ?: return null
        val indexed = _downloadedSongs.value.firstOrNull { it.id == sId }
        if (indexed != null && indexed.localThumbPath.isNotBlank()) {
            val file = SecurityValidators.resolveContainedFile(dir, File(indexed.localThumbPath))
            if (file != null && file.exists() && file.length() > 0L) {
                return Uri.fromFile(file)
            }
        }
        val fallbackThumb = SecurityValidators.resolveContainedChild(dir, "$sId.jpg")
        return if (fallbackThumb != null && fallbackThumb.exists() && fallbackThumb.length() > 0L) {
            Uri.fromFile(fallbackThumb)
        } else null
    }

    fun totalStorageBytes(): Long {
        return _downloadedSongs.value.sumOf { it.fileSizeBytes }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        }
    }

    private fun updateDownloadState(videoId: String, status: DownloadStatus) {
        _downloadStates.update { current ->
            current + (videoId to status)
        }
    }

    private suspend fun streamUrlToFile(
        url: String,
        destFile: File,
        onProgress: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val parsed = url.toHttpUrlOrNull()
        if (parsed == null || !parsed.isHttps) {
            throw IllegalArgumentException("Only HTTPS download URLs are supported")
        }

        val reqBuilder = Request.Builder()
            .url(parsed)
            .header("User-Agent", NewPipeDownloader.DEFAULT_USER_AGENT)

        val authCookie = YouTubeAccountManager.accountState.value.cookie
        if (authCookie.isNotBlank() && SecurityValidators.isDomainOrSubdomainHttps(
                parsed.toString(),
                SecurityValidators.YOUTUBE_COOKIE_BASE_DOMAINS
            )
        ) {
            reqBuilder.header("Cookie", authCookie)
        }

        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} downloading audio")
            }
            val body = response.body ?: throw IllegalStateException("Empty response body")
            val totalBytes = body.contentLength()
            var bytesReadTotal = 0L
            var lastEmitTime = 0L

            body.byteStream().use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        bytesReadTotal += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 150L) {
                            lastEmitTime = now
                            val progress = if (totalBytes > 0L) {
                                (bytesReadTotal.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                            } else {
                                // Smooth pseudo-progress when server omits Content-Length
                                (1f - 1f / (1f + bytesReadTotal / 1_500_000f)).coerceIn(0.05f, 0.95f)
                            }
                            onProgress(progress)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(1f)
        }
    }

    private suspend fun downloadSmallFile(url: String, destFile: File) = withContext(Dispatchers.IO) {
        val parsed = url.toHttpUrlOrNull()
        if (parsed == null || !parsed.isHttps) return@withContext
        val request = Request.Builder()
            .url(parsed)
            .header("User-Agent", NewPipeDownloader.DEFAULT_USER_AGENT)
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext
            val body = response.body ?: return@withContext
            body.byteStream().use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
        }
    }

    private fun writeIndexLocked(dir: File, songs: List<DownloadedSong>) {
        runCatching {
            val arr = JSONArray()
            songs.forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("title", s.title)
                        put("artist", s.artist)
                        put("durationMs", s.durationMs)
                        put("localAudioPath", s.localAudioPath)
                        put("localThumbPath", s.localThumbPath)
                        put("remoteThumbUrl", s.remoteThumbUrl)
                        put("fileSizeBytes", s.fileSizeBytes)
                        put("downloadedAt", s.downloadedAt)
                    }
                )
            }
            val tmpFile = File(dir, "$INDEX_FILE_NAME.tmp")
            val indexFile = File(dir, INDEX_FILE_NAME)
            tmpFile.writeText(arr.toString())
            if (indexFile.exists()) indexFile.delete()
            if (!tmpFile.renameTo(indexFile)) {
                tmpFile.copyTo(indexFile, overwrite = true)
                tmpFile.delete()
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed to persist downloads index.json", err)
        }
    }

    private fun upgradeThumbUrl(rawUrl: String, videoId: String): String {
        val url = rawUrl.trim()
        if (url.contains("googleusercontent.com") || url.contains("ggpht.com")) {
            return "${url.substringBefore("=")}=w1200-h1200-l90-rj"
        }
        if (url.contains("ytimg.com") || url.contains("youtube.com")) {
            val idFromUrl = Regex("(?:vi|vi_webp)/([a-zA-Z0-9_-]{11})")
                .find(url)?.groupValues?.getOrNull(1)
                ?: videoId.trim()
            if (idFromUrl.isNotBlank()) {
                return "https://i.ytimg.com/vi/$idFromUrl/hqdefault.jpg"
            }
        }
        if (url.isNotEmpty()) return url
        return if (videoId.isNotBlank()) "https://i.ytimg.com/vi/${videoId.trim()}/hqdefault.jpg" else ""
    }

    private fun parseDurationTextMs(durationText: String): Long {
        val parts = durationText.trim().split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60L + parts[1]) * 1000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
            else -> 0L
        }
    }
}
