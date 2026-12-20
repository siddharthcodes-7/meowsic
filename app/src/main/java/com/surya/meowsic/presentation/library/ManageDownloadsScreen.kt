package com.surya.meowsic.presentation.library

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import com.surya.meowsic.data.download.MeowsicDownloadManager
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import com.surya.meowsic.data.download.DownloadedSong
import com.surya.meowsic.data.download.DownloadStatus
import com.surya.meowsic.domain.Song
import com.surya.meowsic.presentation.search.SearchViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal fun DownloadedSong.asSong() = Song(id, title, artist, localThumbPath.ifBlank { remoteThumbUrl })

@Composable
internal fun ManageDownloadsScreen(player: SearchViewModel, downloads: List<DownloadedSong>, bottom: Dp, onBack: () -> Unit) {
    val active by MeowsicDownloadManager.activeSongs.collectAsState()
    val tracks = remember(downloads) { downloads.map { it.asSong() } }
    var clear by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
        Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to library", tint = Color.White)
            }
            Text("Manage downloads", Modifier.padding(horizontal = 48.dp), color = Color.White, fontSize = 16.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        if (tracks.isEmpty() && active.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(bottom = bottom).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val radius = size.width / 2
                        drawCircle(Brush.radialGradient(listOf(Crimson.copy(.32f), Color.Transparent),
                            center, radius * 1.65f), radius * 1.65f)
                        drawCircle(Color(0xDD19121C), radius)
                        drawCircle(Brush.linearGradient(listOf(Crimson, Color(0xFFFF5E7E), Color(0xFF7C3AED))),
                            radius - 1.5.dp.toPx(), style = Stroke(3.dp.toPx()))
                        val tip = center + Offset(0f, 19.dp.toPx())
                        val stroke = 5.dp.toPx()
                        drawLine(Color.White, center - Offset(0f, 19.dp.toPx()), tip, stroke, StrokeCap.Round)
                        for (x in listOf(-14, 14)) {
                            drawLine(Color.White, tip, tip + Offset(x.dp.toPx(), -14.dp.toPx()), stroke, StrokeCap.Round)
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
                Text("You’re not downloading anything", Modifier.widthIn(max = 260.dp),
                    color = Color.White, fontSize = 20.sp, lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("Download songs to listen offline without Wi-Fi.", Modifier.widthIn(max = 320.dp), color = Color(0xFFB3B3B3), fontSize = 14.sp,
                    lineHeight = 20.sp, textAlign = TextAlign.Center)
            }
        } else LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottom)) {
            item {
                val storage = MeowsicDownloadManager.formatFileSize(downloads.sumOf { it.fileSizeBytes })
                Column(Modifier.fillMaxWidth().background(Color(0xFF1C1C1E), RoundedCornerShape(24.dp)).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${tracks.size} offline songs · $storage", color = Color.White, fontWeight = FontWeight.Bold)
                    if (tracks.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button({ player.playFromPlaylist(tracks) }, colors = ButtonDefaults.buttonColors(LabelRed, Color.White)) { Text("Play All") }
                        OutlinedButton({ clear = true }) { Text("Clear All", color = Color.White) }
                    }
                }
            }
            if (active.isNotEmpty()) {
                item { SectionTitle("Active downloads") }
                items(active.values.toList(), key = { "active:${it.id}" }) { song ->
                    DownloadRow(song, true, {}, { player.cancelDownload(song.id) })
                }
            }
            if (tracks.isNotEmpty()) {
                item { SectionTitle("Downloaded songs") }
                itemsIndexed(tracks, key = { _, song -> song.id }) { index, song ->
                    DownloadRow(song, false, { player.playFromPlaylist(tracks, index) }, { player.deleteDownload(song.id) })
                }
            }
        }
    }
    if (clear) AlertDialog(onDismissRequest = { clear = false },
        title = { Text("Clear all downloads?") }, text = { Text("Remove all offline songs from this device? Active downloads will continue.") },
        confirmButton = { TextButton({ clear = false; tracks.forEach { player.deleteDownload(it.id) } }) { Text("Clear All") } },
        dismissButton = { TextButton({ clear = false }) { Text("Cancel") } })
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(vertical = 16.dp), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun DownloadRow(song: Song, active: Boolean, play: () -> Unit, remove: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(enabled = !active, onClick = play).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(song.thumbnailUrl, null, Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(song.title, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = Secondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (active) {
                val progress by remember(song.id) {
                    MeowsicDownloadManager.downloadStates.map { (it[song.id] as? DownloadStatus.Downloading)?.progress ?: 0f }
                        .distinctUntilChanged()
                }.collectAsState(initial = 0f)
                LinearProgressIndicator({ progress }, Modifier.fillMaxWidth(), color = Crimson)
            }
        }
        if (!active) Icon(Icons.Rounded.DownloadDone, "Downloaded", tint = Crimson)
        IconButton(onClick = remove) {
            Icon(if (active) Icons.Rounded.Close else Icons.Rounded.RemoveCircleOutline,
                if (active) "Cancel ${song.title}" else "Remove ${song.title}", tint = Color.White)
        }
    }
}
