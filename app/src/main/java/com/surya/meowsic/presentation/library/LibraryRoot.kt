package com.surya.meowsic.presentation.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import com.surya.meowsic.R
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import com.surya.meowsic.data.download.MeowsicDownloadManager
import com.surya.meowsic.presentation.components.MeowsicIcons
import androidx.compose.ui.semantics.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.surya.meowsic.data.auth.YouTubeAccountInfo
import com.surya.meowsic.data.preferences.MeowsicAppearancePrefs
import com.surya.meowsic.presentation.auth.YouTubeLoginDialog
import com.surya.meowsic.presentation.home.SpotifyImportCard

internal val Crimson = Color(0xFFFA243C)
internal val LabelRed = Color(0xFFDC2039)
internal val Secondary = Color(0xFF9E9EA7)
private val Elevated = Color(0xFF1C1C1E)

internal enum class LibraryAction { Open, Next, Download, Rename, Cover, Reset, Delete, Remove, More }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibrarySheet(dismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = dismiss, containerColor = Color(0xFF141416), contentColor = Color.White,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        scrimColor = Color(0xB3000000), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { Box(Modifier.padding(vertical = 11.dp).size(36.dp, 4.dp).background(Color(0xFF77777B), CircleShape)) }
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp), content = content)
    }
}

@Composable
private fun Option(icon: ImageVector, title: String, detail: String? = null, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = click).padding(horizontal = 16.dp, vertical = if (detail == null) 12.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(if (detail == null) 32.dp else 48.dp).background(Color(0xFF303034), CircleShape),
            contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(if (detail == null) 20.dp else 26.dp), tint = Color(0xFFD0D0D4)) }
        Column {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (detail != null) Text(detail, color = Color(0xFFBBBBBF), fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
internal fun LibraryRoot(
    model: LibraryViewModel, account: YouTubeAccountInfo, grid: Boolean, state: LazyListState,
    bottom: Dp, inRoom: Boolean, syncing: Boolean, playingKey: String?,
    onDownloads: () -> Unit, onCreate: () -> Unit,
    onTogether: () -> Unit, onAction: (LibraryItem, LibraryAction, Boolean) -> Unit
) {
    val context = LocalContext.current
    val all by model.items.collectAsState()
    val offline by model.offlineCounts.collectAsState()
    val active by MeowsicDownloadManager.activeSongs.collectAsState()
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(LibrarySort.RECENT) }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var target by remember { mutableStateOf<LibraryItem?>(null) }
    val rows = remember(all, filter, query, sort, offline) { visibleItems(all, filter, query, sort, offline) }
    var lastSelection by remember { mutableStateOf(Triple(filter, query, sort)) }
    LaunchedEffect(filter, query, sort) {
        val selection = Triple(filter, query, sort)
        if (selection != lastSelection) {
            lastSelection = selection
            if (grid) gridState.requestScrollToItem(0) else state.requestScrollToItem(0)
        }
    }
    val scrolled by remember(grid, state, gridState) {
        derivedStateOf { if (grid) gridState.canScrollBackward else state.canScrollBackward }
    }
    fun closeSearch() { query = ""; search = false }
    BackHandler(search && sheet == null) { closeSearch() }
    fun act(item: LibraryItem, action: LibraryAction) {
        sheet = null
        onAction(item, action, filter == "Downloaded")
    }
    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp).heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { sheet = "profile" }, modifier = Modifier.semantics { contentDescription = "Profile" }) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(LabelRed), contentAlignment = Alignment.Center) {
                    Text(account.accountName.take(1).uppercase().ifBlank { "M" }, color = Color.White, fontWeight = FontWeight.Bold)
                    if (account.avatarUrl.isNotBlank()) AsyncImage(account.avatarUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            Text("Your Library", Modifier.weight(1f).padding(start = 8.dp), color = Color.White, fontSize = 24.sp,
                lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.4).sp)
            IconButton(onClick = onDownloads) {
                Box {
                    Icon(painterResource(R.drawable.ic_meowsic_manage_downloads), if (active.isEmpty()) "Manage downloads"
                        else "Manage downloads, ${active.size} active", tint = Color.White)
                    if (active.isNotEmpty()) Box(Modifier.size(8.dp).background(Crimson, CircleShape).align(Alignment.TopEnd))
                }
            }
            IconButton(onClick = { if (search) closeSearch() else search = true }) {
                Icon(if (search) Icons.Rounded.Close else Icons.Rounded.Search, if (search) "Close search" else "Search library", Modifier.size(29.dp), tint = Color.White)
            }
            IconButton(onClick = { sheet = "create" }) {
                Icon(Icons.Rounded.Add, "Create", Modifier.size(34.dp), tint = Color.White)
                if (inRoom) Box(Modifier.padding(start = 20.dp, bottom = 20.dp).size(7.dp).background(Crimson, CircleShape))
            }
        }
        AnimatedVisibility(search) {
            val focus = remember { FocusRequester() }
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
                singleLine = true, label = { Text("Search your library", color = Color.White) },
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = Crimson, cursorColor = Crimson), shape = RoundedCornerShape(16.dp))
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
        LibraryFilters(filter, expanded = false) { filter = it }
        HorizontalDivider(color = Color.White.copy(if (scrolled) .14f else .065f))
        Row(Modifier.fillMaxWidth().padding(start = 19.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.heightIn(min = 48.dp).clickable { sheet = "sort" }, verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_meowsic_sort), "Sort and filter", Modifier.size(18.dp), tint = Color.White)
                Text(sort.label, Modifier.padding(start = 8.dp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { MeowsicAppearancePrefs.setLibraryPlaylistGridMode(context, !grid) }) {
                Icon(if (grid) Icons.AutoMirrored.Rounded.ViewList else Icons.Outlined.GridView,
                    if (grid) "List view" else "Grid view", Modifier.size(20.dp), tint = Color.White)
            }
        }
        if (syncing) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Crimson)
        val padding = PaddingValues(start = 12.dp, end = 12.dp, bottom = bottom)
        if (rows.isEmpty()) {
            Text(if (query.isBlank()) "Nothing saved here yet" else "No matches", Modifier.padding(16.dp), color = Secondary)
        } else if (grid) {
            LazyVerticalGrid(GridCells.Fixed(3), state = gridState, contentPadding = padding,
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                items(rows, key = { it.key }) { item ->
                    LibraryRow(item, grid, playingKey == item.key, filter == "Downloaded",
                        { act(item, LibraryAction.Open) }, { target = item; sheet = "menu" })
                }
            }
        } else {
            LazyColumn(state = state, contentPadding = padding) {
                items(rows, key = { it.key }) { item ->
                    LibraryRow(item, grid, playingKey == item.key, filter == "Downloaded",
                        { act(item, LibraryAction.Open) }, { target = item; sheet = "menu" })
                }
            }
        }
    }
    val dismiss = { sheet = null }
    when (sheet) {
        "profile" -> YouTubeLoginDialog(accountInfo = account, onDismiss = dismiss,
            onLoginSuccess = { dismiss() })
        "sort" -> LibrarySheet(dismiss) {
            Text("Filter", Modifier.padding(horizontal = 16.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            LibraryFilters(filter, expanded = true) { filter = it; dismiss() }
            Text("Sort by", Modifier.padding(16.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            LibrarySort.entries.forEach { choice ->
                Row(Modifier.fillMaxWidth().clickable { sort = choice; dismiss() }.padding(16.dp)) {
                    Text(choice.label, Modifier.weight(1f))
                    if (choice == sort) Icon(Icons.Rounded.Check, "Selected", tint = Crimson)
                }
            }
        }
        "create" -> LibrarySheet(dismiss) {
            Option(Icons.Rounded.MusicNote, "Playlist", "Create a playlist with your favourite songs") { dismiss(); onCreate() }
            Option(Icons.Rounded.Groups, "Listen Together", if (inRoom) "Return to your room" else "Listen and vibe in sync with friends") { dismiss(); onTogether() }
            Option(Icons.Rounded.DownloadForOffline, "Import Spotify Playlist", "Bring your playlists directly into Meowsic") { sheet = "import" }
        }
        "import" -> LibrarySheet(dismiss) { SpotifyImportCard(Modifier.padding(horizontal = 16.dp)) }
        "menu" -> target?.let { item ->
            LibrarySheet(dismiss) {
                Text(item.record.title, Modifier.padding(16.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (!item.favourite) Option(Icons.Rounded.PushPin, if (item.pinned) "Unpin" else "Pin to top") {
                    model.rememberCollection(item.record, pin = !item.pinned)
                    dismiss()
                }
                Option(Icons.AutoMirrored.Rounded.QueueMusic, "Play next") { act(item, LibraryAction.Next) }
                Option(Icons.Rounded.Download, "Download for offline") { act(item, LibraryAction.Download) }
                if (item.local != null) {
                    Option(Icons.Rounded.Edit, "Rename playlist") { act(item, LibraryAction.Rename) }
                    Option(Icons.Rounded.Image, "Change cover") { act(item, LibraryAction.Cover) }
                    if (item.record.artwork.isNotBlank()) Option(Icons.Rounded.Restore, "Restore collage") { act(item, LibraryAction.Reset) }
                    Option(Icons.Rounded.Delete, "Delete playlist") { sheet = "delete" }
                } else if (item.synced != null) {
                    Option(Icons.Rounded.MoreHoriz, "More playlist options") { act(item, LibraryAction.More) }
                } else if (!item.favourite) {
                    Option(Icons.Rounded.RemoveCircleOutline, "Remove from library") { act(item, LibraryAction.Remove) }
                }
            }
        }
        "delete" -> target?.let { item ->
            AlertDialog(onDismissRequest = dismiss, title = { Text("Delete “${item.record.title}”?") },
                text = { Text("This removes the playlist and keeps your downloaded songs.") },
                confirmButton = { TextButton({ act(item, LibraryAction.Delete) }) { Text("Delete") } },
                dismissButton = { TextButton(dismiss) { Text("Cancel") } })
        }
    }
}

private val primaryFilters = listOf("Playlists", "Artists")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryFilters(filter: String?, expanded: Boolean, select: (String?) -> Unit) {
    val choices = when {
        expanded -> primaryFilters + listOf("Albums", "Downloaded")
        filter != null && filter !in primaryFilters -> listOf(filter)
        else -> primaryFilters
    }
    val pill = Color(0xFF292929)
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (filter != null) {
            IconButton(onClick = { select(null) }) {
                Icon(Icons.Rounded.Close, "Clear filter",
                    Modifier.size(32.dp).background(pill, CircleShape).padding(7.dp), tint = Color.White)
            }
        }
        choices.forEach { name ->
            val selected = filter == name
            Box(Modifier.heightIn(min = 48.dp).semantics { this.selected = selected }
                .clickable(role = Role.Button) { select(if (selected) null else name) },
                contentAlignment = Alignment.Center) {
                Text(name, Modifier.background(if (selected) LabelRed else pill, CircleShape)
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                    fontSize = 13.sp, lineHeight = 16.sp, color = Color.White)
            }
        }
    }
}

@Composable
private fun LibraryRow(item: LibraryItem, grid: Boolean, playing: Boolean, offline: Boolean,
                       open: () -> Unit, more: () -> Unit) {
    val cover: @Composable () -> Unit = {
        val shape = if (item.artist) CircleShape else RoundedCornerShape(if (grid) 8.dp else 4.dp)
        Box((if (grid) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.size(64.dp))
            .clip(shape).background(Elevated), contentAlignment = Alignment.Center) {
            when {
                item.favourite -> {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Crimson, Color(0xFF9B1FE8), Color(0xFF3B2667)))))
                    Icon(MeowsicIcons.StarFilled, null, Modifier.size(if (grid) 44.dp else 30.dp), tint = Color.White)
                }
                item.record.artwork.isNotBlank() -> AsyncImage(
                    coil.request.ImageRequest.Builder(LocalContext.current).data(item.record.artwork).crossfade(true).build(),
                    null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else -> PlaylistArtCollage(item.covers, Modifier.fillMaxSize())
            }
        }
    }
    val description: @Composable () -> Unit = {
        Text(item.record.title, fontSize = if (grid) 14.sp else 16.sp, lineHeight = if (grid) 18.sp else 22.sp,
            color = if (playing) Crimson else Color.White, fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = if (grid) 2 else 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (item.pinned) {
                Icon(Icons.Rounded.PushPin, "Pinned", Modifier.size(14.dp).rotate(45f), tint = Crimson)
                Spacer(Modifier.width(4.dp))
            }
            Text(item.subtitle(offline), fontSize = 13.sp, color = Color(0xFFB3B3B3), lineHeight = 19.sp,
                maxLines = if (grid) 2 else 1, overflow = TextOverflow.Ellipsis)
        }
    }
    val options: @Composable () -> Unit = {
        IconButton(onClick = more) {
            Icon(Icons.Rounded.MoreVert, "Options for ${item.record.title}", if (grid) Modifier.size(28.dp)
                .background(Color.Black.copy(.75f), CircleShape).padding(3.dp) else Modifier.size(20.dp), tint = if (grid) Color.White else Secondary)
        }
    }
    val modifier = Modifier.fillMaxWidth().semantics {
        if (playing) stateDescription = "Now playing"
    }.combinedClickable(onClick = open, onLongClick = more, onLongClickLabel = "Show options")
    if (grid) Column(modifier) {
        Box { cover(); Box(Modifier.align(Alignment.TopEnd)) { options() } }
        Spacer(Modifier.height(6.dp))
        description()
    } else Row(modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        cover()
        Column(Modifier.weight(1f).padding(start = 12.dp)) { description() }
        options()
    }
}
