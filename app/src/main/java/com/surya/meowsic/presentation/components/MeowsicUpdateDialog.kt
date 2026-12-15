package com.surya.meowsic.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.surya.meowsic.BuildConfig
import com.surya.meowsic.R
import com.surya.meowsic.data.update.MeowsicAnnouncement
import com.surya.meowsic.data.update.MeowsicUpdateInfo
import com.surya.meowsic.data.update.MeowsicUpdateManager
import kotlinx.coroutines.launch

@Composable
fun MeowsicUpdateDialog(
    updateInfo: MeowsicUpdateInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = {
            if (!updateInfo.forceUpdate && !isDownloading) {
                MeowsicUpdateManager.dismissVersion(context, updateInfo)
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !updateInfo.forceUpdate && !isDownloading,
            dismissOnClickOutside = !updateInfo.forceUpdate && !isDownloading
        )
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(0.75.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f), shape)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MeowsicDialogAppBadge(
                    size = 48.dp,
                    cornerRadius = 14.dp,
                    iconSize = 36.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = updateInfo.releaseTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} → v${updateInfo.versionName}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFFA243C)
                    )
                }
            }

            if (updateInfo.changelog.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "What's new",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    updateInfo.changelog.forEach { item ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFA243C))
                            )
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (isDownloading) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = Color(0xFFFA243C),
                        trackColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                    Text(
                        text = "Downloading update… ${(progress * 100).toInt()}%",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            errorMessage?.let { err ->
                Text(text = err, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!updateInfo.forceUpdate) {
                    TextButton(
                        onClick = {
                            MeowsicUpdateManager.dismissVersion(context, updateInfo)
                            onDismiss()
                        },
                        enabled = !isDownloading,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Later", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Button(
                    onClick = {
                        isDownloading = true
                        progress = 0f
                        errorMessage = null
                        scope.launch {
                            val result = MeowsicUpdateManager.downloadAndInstallApk(
                                context = context,
                                info = updateInfo,
                                onProgress = { progress = it }
                            )
                            isDownloading = false
                            result.onFailure {
                                errorMessage = "Download failed. Opening getmeowsic.vercel.app…"
                                val fallbackUrl = updateInfo.downloadPageUrl
                                    .takeIf { url -> url.startsWith("https://") }
                                    ?: MeowsicUpdateManager.WEBSITE_URL
                                MeowsicUpdateManager.openInBrowser(context, fallbackUrl)
                            }
                        }
                    },
                    enabled = !isDownloading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFA243C),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1.3f)
                ) {
                    Text(
                        text = if (isDownloading) "Downloading…" else "Update Now",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun MeowsicAnnouncementDialog(
    announcement: MeowsicAnnouncement,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = {
            MeowsicUpdateManager.dismissAnnouncement(context, announcement.id)
            onDismiss()
        }
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(0.75.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f), shape)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MeowsicDialogAppBadge(
                    size = 40.dp,
                    cornerRadius = 12.dp,
                    iconSize = 32.dp
                )
                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = announcement.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = {
                    MeowsicUpdateManager.dismissAnnouncement(context, announcement.id)
                    if (announcement.actionUrl.startsWith("https://")) {
                        MeowsicUpdateManager.openInBrowser(context, announcement.actionUrl)
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFA243C),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(announcement.buttonText, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MeowsicDialogAppBadge(
    size: Dp,
    cornerRadius: Dp,
    iconSize: Dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFF141418)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_music_glass_foreground),
            contentDescription = "Meowsic",
            tint = Color.Unspecified,
            modifier = Modifier.size(iconSize)
        )
    }
}

