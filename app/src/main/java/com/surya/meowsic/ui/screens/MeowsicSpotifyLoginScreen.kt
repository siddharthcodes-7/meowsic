package com.surya.meowsic.ui.screens

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.surya.meowsic.data.canvas.SpotifyAuthStore
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private const val SPOTIFY_LOGIN_URL = "https://accounts.spotify.com/en/login"
internal val SPOTIFY_STATUS_URL_REGEX =
    Regex("^https://accounts\\.spotify\\.com/(?:[^/]+/)?status(?:\\?.*)?$")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeowsicSpotifyLoginScreen(
    onLoginSuccess: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var loginHandled by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var manualSpDc by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "Log in to Spotify",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
            },
            actions = {
                IconButton(onClick = { showManualDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = "Enter sp_dc manually",
                        tint = Color.White,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black),
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)

                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        isFocusable = true
                        isFocusableInTouchMode = true
                        setBackgroundColor(android.graphics.Color.BLACK)

                        @SuppressLint("SetJavaScriptEnabled")
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.userAgentString = settings.userAgentString.replace("; wv", "")

                        webChromeClient = WebChromeClient()
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean = false

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (url.isNullOrBlank() || loginHandled) return

                                val cookiesForUrl = cookieManager.getCookie(url).orEmpty()
                                val cookiesForOpen = cookieManager.getCookie("https://open.spotify.com").orEmpty()
                                val combined = listOf(cookiesForUrl, cookiesForOpen)
                                    .filter { it.isNotBlank() }
                                    .joinToString("; ")

                                val hasSpDc = combined.contains("sp_dc=", ignoreCase = true)
                                val isStatusOrPlayer =
                                    SPOTIFY_STATUS_URL_REGEX.matches(url) ||
                                        url.startsWith("https://open.spotify.com")

                                if (hasSpDc && isStatusOrPlayer) {
                                    loginHandled = true
                                    cookieManager.removeAllCookies(null)
                                    cookieManager.flush()
                                    Toast.makeText(ctx, "Logged in to Spotify", Toast.LENGTH_SHORT).show()
                                    onLoginSuccess(combined)
                                }
                            }
                        }

                        webViewRef = this
                        loadUrl(SPOTIFY_LOGIN_URL)
                    }
                },
                onRelease = { view ->
                    if (webViewRef === view) webViewRef = null
                    view.stopLoading()
                    view.destroy()
                },
            )
        }
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = Color(0xFF18181B),
            title = { Text("Paste Spotify sp_dc Cookie", color = Color.White, fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Text(
                        text = "Optional fallback: paste your sp_dc cookie value from open.spotify.com.",
                        color = Color(0xFF9A9AA2),
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = manualSpDc,
                        onValueChange = { manualSpDc = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        placeholder = { Text("sp_dc value", color = Color(0xFF71717A)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val extracted = SpotifyAuthStore.extractSpDcValue(manualSpDc)
                        if (extracted.isNotBlank()) {
                            showManualDialog = false
                            Toast.makeText(context, "Spotify cookie saved", Toast.LENGTH_SHORT).show()
                            onLoginSuccess(extracted)
                        } else {
                            Toast.makeText(context, "Invalid or empty sp_dc cookie", Toast.LENGTH_SHORT).show()
                        }
                    },
                ) {
                    Text("Save", color = Color(0xFFFA243C), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("Cancel", color = Color(0xFF9A9AA2))
                }
            },
        )
    }
}
