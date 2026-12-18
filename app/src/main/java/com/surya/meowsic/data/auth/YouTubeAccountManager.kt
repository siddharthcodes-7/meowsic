package com.surya.meowsic.data.auth

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.surya.meowsic.data.cache.MeowsicQueryClient
import com.surya.meowsic.data.security.SecurityValidators
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class YouTubeAccountInfo(
    val isLoggedIn: Boolean = false,
    val accountName: String = "",
    val channelHandle: String = "",
    val avatarUrl: String = "",
    val cookie: String = "",
    val libraryId: String = ""
) {
    val scopeKey get() = if (isLoggedIn) "synced:" + channelHandle.ifBlank { libraryId } + ":" else ""
}

data class SyncedYouTubePlaylist(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String
)

object YouTubeAccountManager {
    private const val PREFS_NAME = "meowsic_yt_auth"
    private const val KEY_COOKIE_ENC = "yt_cookie_enc"
    private const val KEY_LEGACY_COOKIE = "yt_cookie"
    private const val KEY_NAME = "yt_account_name"
    private const val KEY_HANDLE = "yt_channel_handle"
    private const val KEY_LIBRARY_ID = "library_account_id"
    private const val KEY_AVATAR = "yt_avatar_url"
    private const val YTM_ORIGIN = "https://music.youtube.com"

    const val LOGIN_URL =
        "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"
    const val YOUTUBE_MUSIC_MAIN_URL = "https://music.youtube.com/"

    private val authScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _accountState = MutableStateFlow(YouTubeAccountInfo())
    val accountState: StateFlow<YouTubeAccountInfo> = _accountState.asStateFlow()

    private val _syncedPlaylists = MutableStateFlow<List<SyncedYouTubePlaylist>>(emptyList())
    val syncedPlaylists: StateFlow<List<SyncedYouTubePlaylist>> = _syncedPlaylists.asStateFlow()

    private val _isSyncingPlaylists = MutableStateFlow(false)
    val isSyncingPlaylists: StateFlow<Boolean> = _isSyncingPlaylists.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val encrypted = prefs.getString(KEY_COOKIE_ENC, "").orEmpty()
        var cookie = if (encrypted.isNotBlank()) KeystoreCrypto.decrypt(encrypted).orEmpty() else ""

        // Migrate any legacy plaintext cookie into Keystore AES-256-GCM storage immediately
        val legacyCookie = prefs.getString(KEY_LEGACY_COOKIE, "").orEmpty()
        if (cookie.isBlank() && legacyCookie.isNotBlank() && extractSapisid(legacyCookie) != null) {
            val newlyEncrypted = KeystoreCrypto.encrypt(legacyCookie)
            if (newlyEncrypted != null) {
                prefs.edit()
                    .putString(KEY_COOKIE_ENC, newlyEncrypted)
                    .remove(KEY_LEGACY_COOKIE)
                    .apply()
                cookie = legacyCookie
            } else {
                prefs.edit().clear().apply()
                return
            }
        } else if (prefs.contains(KEY_LEGACY_COOKIE)) {
            prefs.edit().remove(KEY_LEGACY_COOKIE).apply()
        }

        if (cookie.isNotBlank() && extractSapisid(cookie) != null) {
            val libraryId = prefs.getString(KEY_LIBRARY_ID, null) ?: java.util.UUID.randomUUID().toString().also {
                prefs.edit().putString(KEY_LIBRARY_ID, it).apply()
            }
            _accountState.value = YouTubeAccountInfo(
                libraryId = libraryId,
                isLoggedIn = true,
                accountName = prefs.getString(KEY_NAME, "YouTube Account").orEmpty(),
                channelHandle = prefs.getString(KEY_HANDLE, "").orEmpty(),
                avatarUrl = prefs.getString(KEY_AVATAR, "").orEmpty(),
                cookie = cookie
            )
            authScope.launch { refreshUserPlaylists() }
        } else if (encrypted.isNotBlank()) {
            // Corrupted/invalidated ciphertext -> fail closed and clear stale session
            prefs.edit().clear().apply()
            _accountState.value = YouTubeAccountInfo()
        }
    }

    fun getAuthHeaders(): Map<String, String> {
        val cookie = _accountState.value.cookie
        if (cookie.isBlank()) return emptyMap()
        val sapisid = extractSapisid(cookie) ?: return emptyMap()
        val timestamp = System.currentTimeMillis() / 1000L
        val hash = sha1("$timestamp $sapisid $YTM_ORIGIN")
        return mapOf(
            "Cookie" to cookie,
            "Authorization" to "SAPISIDHASH ${timestamp}_$hash",
            "Origin" to YTM_ORIGIN,
            "X-Origin" to YTM_ORIGIN
        )
    }

    suspend fun saveCookieAndFetchProfile(context: Context, cookie: String, client: OkHttpClient = OkHttpClient()): Boolean {
        if (extractSapisid(cookie) == null) return false
        val encryptedCookie = KeystoreCrypto.encrypt(cookie) ?: return false
        val profile = fetchAccountProfile(cookie, client)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val libraryId = java.util.UUID.randomUUID().toString()
        prefs.edit()
            .putString(KEY_LIBRARY_ID, libraryId)
            .putString(KEY_COOKIE_ENC, encryptedCookie)
            .remove(KEY_LEGACY_COOKIE)
            .putString(KEY_NAME, profile.first)
            .putString(KEY_HANDLE, profile.second)
            .putString(KEY_AVATAR, profile.third)
            .apply()

        _syncedPlaylists.value = emptyList()
        _accountState.value = YouTubeAccountInfo(
            libraryId = libraryId,
            isLoggedIn = true,
            accountName = profile.first,
            channelHandle = profile.second,
            avatarUrl = profile.third,
            cookie = cookie
        )
        MeowsicQueryClient.clearAll()
        refreshUserPlaylists(client)
        return true
    }

    fun logout(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().apply()
        KeystoreCrypto.clearKey()
        MeowsicQueryClient.clearAll()
        _syncedPlaylists.value = emptyList()
        _accountState.value = YouTubeAccountInfo()
        _isSyncingPlaylists.value = false
        clearWebViewSessionData()
    }

    /**
     * Purges all WebView cookies and HTML5 WebStorage immediately so no Google/YouTube
     * session tokens linger in the embedded browser container.
     */
    fun clearWebViewSessionData() {
        val wipe = {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
            }
            runCatching {
                WebStorage.getInstance().deleteAllData()
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            wipe()
        } else {
            runCatching { Handler(Looper.getMainLooper()).post { wipe() } }
        }
    }

    fun extractSapisid(cookie: String): String? {
        val map = cookie.split(";").mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx > 0) part.substring(0, idx).trim() to part.substring(idx + 1).trim() else null
        }.toMap()
        return map["SAPISID"] ?: map["__Secure-3PAPISID"]
    }

    suspend fun refreshUserPlaylists(client: OkHttpClient = OkHttpClient()) = withContext(Dispatchers.IO) {
        if (!_accountState.value.isLoggedIn) {
            _syncedPlaylists.value = emptyList()
            return@withContext
        }
        val syncingAccount = _accountState.value
        val headers = getAuthHeaders()
        if (headers.isEmpty()) {
            _syncedPlaylists.value = emptyList()
            return@withContext
        }

        _isSyncingPlaylists.value = true
        try {
            val payload = JSONObject().apply {
                put("context", buildInnerTubeContextJson())
                put("browseId", "FEmusic_liked_playlists")
            }.toString()

            val reqBuilder = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Referer", "$YTM_ORIGIN/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20260213.01.00")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36"
                )
            headers.forEach { (k, v) ->
                val safe = v.replace("\r", "").replace("\n", "").trim()
                if (safe.isNotEmpty()) reqBuilder.header(k, safe)
            }

            val parsed = runCatching {
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val body = SecurityValidators.readBoundedUtf8(resp.body) ?: return@runCatching null
                    parseUserPlaylistsResponse(JSONObject(body))
                }
            }.getOrNull()

            if (parsed != null && syncingAccount == _accountState.value) {
                _syncedPlaylists.value = parsed
            }
        } finally {
            _isSyncingPlaylists.value = false
        }
    }

    private fun buildInnerTubeContextJson(): JSONObject = JSONObject().apply {
        put("client", JSONObject().apply {
            put("clientName", "WEB_REMIX")
            put("clientVersion", "1.20260213.01.00")
            put("hl", "en")
            put("gl", "IN")
        })
    }

    private fun parseUserPlaylistsResponse(root: JSONObject): List<SyncedYouTubePlaylist> {
        val results = mutableListOf<SyncedYouTubePlaylist>()
        val seenIds = mutableSetOf<String>()

        fun collectTwoRowRenderers(node: Any?) {
            when (node) {
                is JSONObject -> {
                    val twoRow = node.optJSONObject("musicTwoRowItemRenderer")
                    if (twoRow != null) {
                        parseTwoRowPlaylist(twoRow)?.let { playlist ->
                            if (seenIds.add(playlist.browseId)) {
                                results.add(playlist)
                            }
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key != "musicTwoRowItemRenderer") {
                            collectTwoRowRenderers(node.opt(key))
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        collectTwoRowRenderers(node.opt(i))
                    }
                }
            }
        }

        collectTwoRowRenderers(root)
        return results
    }

    private fun parseTwoRowPlaylist(renderer: JSONObject): SyncedYouTubePlaylist? {
        val nav = renderer.optJSONObject("navigationEndpoint")
        if (nav?.has("createPlaylistDialogEndpoint") == true) return null

        val rawBrowseId = nav?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty().trim()
        val rawWatchPlaylistId = nav?.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId").orEmpty().trim()
        val effectiveId = when {
            rawBrowseId.isNotBlank() && !rawBrowseId.startsWith("FE") -> rawBrowseId
            rawWatchPlaylistId.isNotBlank() -> {
                if (rawWatchPlaylistId.startsWith("VL")) rawWatchPlaylistId else "VL$rawWatchPlaylistId"
            }
            else -> ""
        }
        if (effectiveId.isBlank()) return null

        val title = extractRunsText(renderer.optJSONObject("title")).trim()
        if (title.isBlank() || title.equals("New playlist", ignoreCase = true)) return null

        val subtitle = extractRunsText(renderer.optJSONObject("subtitle")).trim().ifBlank { "Playlist" }
        val rawThumb = renderer.optJSONObject("thumbnailRenderer")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?.let { arr -> if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null }
            .orEmpty()
        val thumb = if (rawThumb.contains("googleusercontent.com") || rawThumb.contains("ggpht.com")) {
            "${rawThumb.substringBefore("=")}=w544-h544-l90-rj"
        } else {
            rawThumb
        }

        return SyncedYouTubePlaylist(
            browseId = effectiveId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumb
        )
    }

    private fun extractRunsText(obj: JSONObject?): String {
        val runs = obj?.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString()
    }

    private fun sha1(input: String): String =
        MessageDigest.getInstance("SHA-1")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private suspend fun fetchAccountProfile(cookie: String, client: OkHttpClient): Triple<String, String, String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sapisid = extractSapisid(cookie) ?: return@withContext Triple("YouTube Account", "", "")
                val ts = System.currentTimeMillis() / 1000L
                val auth = "SAPISIDHASH ${ts}_${sha1("$ts $sapisid $YTM_ORIGIN")}"
                val payload = JSONObject().apply {
                    put("context", buildInnerTubeContextJson())
                }.toString()

                val req = Request.Builder()
                    .url("https://music.youtube.com/youtubei/v1/account/account_menu?prettyPrint=false")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("Cookie", cookie)
                    .header("Authorization", auth)
                    .header("Origin", YTM_ORIGIN)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36")
                    .build()

                client.newCall(req).execute().use { resp ->
                    val body = SecurityValidators.readBoundedUtf8(resp.body).orEmpty()
                    val header = JSONObject(body)
                        .optJSONArray("actions")?.optJSONObject(0)
                        ?.optJSONObject("openPopupAction")
                        ?.optJSONObject("popup")
                        ?.optJSONObject("multiPageMenuRenderer")
                        ?.optJSONObject("header")
                        ?.optJSONObject("activeAccountHeaderRenderer")

                    val name = header?.optJSONObject("accountName")?.optJSONArray("runs")
                        ?.optJSONObject(0)?.optString("text").orEmpty().ifBlank { "YouTube Account" }
                    val handle = header?.optJSONObject("channelHandle")?.optJSONArray("runs")
                        ?.optJSONObject(0)?.optString("text").orEmpty()
                    val thumbs = header?.optJSONObject("accountPhoto")?.optJSONArray("thumbnails")
                    val avatar = if (thumbs != null && thumbs.length() > 0) {
                        thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty()
                    } else ""
                    Triple(name, handle, avatar)
                }
            }.getOrDefault(Triple("YouTube Account", "", ""))
        }
}
