package com.surya.meowsic.data.auth

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest

data class YouTubeAccountInfo(
    val isLoggedIn: Boolean = false,
    val accountName: String = "",
    val channelHandle: String = "",
    val avatarUrl: String = "",
    val cookie: String = ""
)

object YouTubeAccountManager {
    private const val PREFS_NAME = "meowsic_yt_auth"
    private const val KEY_COOKIE = "yt_cookie"
    private const val KEY_NAME = "yt_account_name"
    private const val KEY_HANDLE = "yt_channel_handle"
    private const val KEY_AVATAR = "yt_avatar_url"
    private const val YTM_ORIGIN = "https://music.youtube.com"

    const val LOGIN_URL =
        "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&passive=true" +
            "&continue=https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue" +
            "%26next%3Dhttps%253A%252F%252Fmusic.youtube.com%252F"
    const val YOUTUBE_MUSIC_MAIN_URL = "https://music.youtube.com/"

    private val _accountState = MutableStateFlow(YouTubeAccountInfo())
    val accountState: StateFlow<YouTubeAccountInfo> = _accountState.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cookie = prefs.getString(KEY_COOKIE, "").orEmpty()
        if (cookie.isNotBlank() && extractSapisid(cookie) != null) {
            _accountState.value = YouTubeAccountInfo(
                isLoggedIn = true,
                accountName = prefs.getString(KEY_NAME, "YouTube Account").orEmpty(),
                channelHandle = prefs.getString(KEY_HANDLE, "").orEmpty(),
                avatarUrl = prefs.getString(KEY_AVATAR, "").orEmpty(),
                cookie = cookie
            )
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
        val profile = fetchAccountProfile(cookie, client)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_COOKIE, cookie)
            .putString(KEY_NAME, profile.first)
            .putString(KEY_HANDLE, profile.second)
            .putString(KEY_AVATAR, profile.third)
            .apply()

        _accountState.value = YouTubeAccountInfo(
            isLoggedIn = true,
            accountName = profile.first,
            channelHandle = profile.second,
            avatarUrl = profile.third,
            cookie = cookie
        )
        return true
    }

    fun logout(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().apply()
        _accountState.value = YouTubeAccountInfo()
    }

    fun extractSapisid(cookie: String): String? {
        val map = cookie.split(";").mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx > 0) part.substring(0, idx).trim() to part.substring(idx + 1).trim() else null
        }.toMap()
        return map["SAPISID"] ?: map["__Secure-3PAPISID"]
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
                    put("context", JSONObject().apply {
                        put("client", JSONObject().apply {
                            put("clientName", "WEB_REMIX")
                            put("clientVersion", "1.20250101.01.00")
                            put("hl", "en")
                        })
                    })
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
                    val body = resp.body?.string().orEmpty()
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
