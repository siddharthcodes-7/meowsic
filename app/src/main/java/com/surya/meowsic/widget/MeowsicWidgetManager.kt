package com.surya.meowsic.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import android.util.TypedValue
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.download.MeowsicDownloadManager
import android.widget.RemoteViews
import com.surya.meowsic.R
import com.surya.meowsic.data.cache.MeowsicCacheManager
import com.surya.meowsic.data.local.database.MeowsicDatabase
import com.surya.meowsic.data.repository.LibraryRepository
import com.surya.meowsic.domain.Song
import com.surya.meowsic.service.PlaybackCallbacks
import com.surya.meowsic.widget.MeowsicWidgetActions as Actions
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

object MeowsicWidgetManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val providers = mapOf(
        MeowsicModernFlowWidgetReceiver::class.java to R.layout.widget_meowsic_modern,
        MeowsicCompactSquareWidgetReceiver::class.java to R.layout.widget_meowsic_compact,
        MeowsicShowcaseWidgetReceiver::class.java to R.layout.widget_meowsic_showcase,
        MeowsicQuickMixWidgetReceiver::class.java to R.layout.widget_meowsic_quick,
        MeowsicPlaylistsWidgetReceiver::class.java to R.layout.widget_meowsic_playlists,
        MeowsicAdaptiveQueueWidgetReceiver::class.java to R.layout.widget_meowsic_adaptive,
        MeowsicVinylWidgetReceiver::class.java to R.layout.widget_meowsic_vinyl,
        MeowsicVintageTurntableWidgetReceiver::class.java to R.layout.widget_meowsic_turntable,
        MeowsicInsightsWidgetReceiver::class.java to R.layout.widget_meowsic_insights,
        MeowsicSlimStripWidgetReceiver::class.java to R.layout.widget_meowsic_slim
    )
    private val tileIds = intArrayOf(R.id.tile0, R.id.tile1, R.id.tile2, R.id.tile3, R.id.tile4, R.id.tile5)
    private val coverIds = intArrayOf(R.id.cover0, R.id.cover1, R.id.cover2, R.id.cover3, R.id.cover4, R.id.cover5)
    private val nameIds = intArrayOf(R.id.name0, R.id.name1, R.id.name2, R.id.name3, R.id.name4, R.id.name5)
    private val countIds = intArrayOf(R.id.count0, R.id.count1, R.id.count2, R.id.count3, R.id.count4, R.id.count5)
    private data class Progress(val id: String?, val playing: Boolean, val position: Long, val duration: Long)
    private val progress = MutableStateFlow(Progress(null, false, 0, 0))
    private var observer: Job? = null

    fun playback(id: String?, playing: Boolean, position: Long, duration: Long) {
        progress.value = Progress(id, playing, position, duration)
    }

    suspend fun tracks(context: Context, key: String): List<Song> =
        withContext(Dispatchers.IO) { widgetTracks(context, key) }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Synchronized
    fun refresh(context: Context, done: () -> Unit = {}) {
        observer?.cancel()
        val manager = AppWidgetManager.getInstance(context)
        val installed = providers.mapKeys { ComponentName(context, it.key) }.flatMap { (name, layout) ->
            manager.getAppWidgetIds(name).map { id -> id to layout }
        }
        if (installed.isEmpty()) {
            done()
            return
        }
        val finished = CompletableDeferred<Unit>()
        scope.launch {
            withTimeoutOrNull(8000) { finished.await() }
            done()
        }
        observer = scope.launch {
            try {
                val repo = LibraryRepository(MeowsicDatabase.getInstance(context))
                val saved = MeowsicCacheManager.restoredQueue(context)
                MeowsicDownloadManager.init(context)
                if (!YouTubeAccountManager.accountState.value.isLoggedIn) YouTubeAccountManager.init(context)
                val library = observeWidgetLibrary(context, repo)
                val queues = PlaybackCallbacks.snapshots.map { it.takeIf { q -> q.current != null } ?: saved }
                val playback = queues.flatMapLatest { queue ->
                    val id = queue.current?.id
                    val favourite = if (id == null || queue.podcast) flowOf(false) else repo.isLiked(id)
                    combine(progress, favourite) { p, liked ->
                        val live = id != null && id == p.id
                        MeowsicWidgetState(queue, live && p.playing, liked,
                            if (live) p.duration else 0, if (live) p.position else 0)
                    }
                }.distinctUntilChanged().shareIn(this, SharingStarted.Lazily, replay = 1)
                val collections = library.shareIn(this, SharingStarted.Lazily, replay = 1)
                val remaining = java.util.concurrent.atomic.AtomicInteger(installed.size)
                installed.forEach { (id, layout) ->
                    launch {
                        var previous: Pair<MeowsicWidgetState, WidgetLibrary>? = null
                        combine(playback, collections) { state, data -> state to data }.collectLatest { change ->
                            val (state, data) = change
                            val old = previous
                            try {
                                val partial = old != null && when (layout) {
                                    R.layout.widget_meowsic_insights -> old.second.insights == data.insights
                                    R.layout.widget_meowsic_playlists -> old.second.playlists == data.playlists
                                    R.layout.widget_meowsic_adaptive -> old.first.queue == state.queue
                                    R.layout.widget_meowsic_quick -> old.first.song == state.song && old.second.quick == data.quick
                                    else -> old.first.song == state.song && old.first.queue.podcast == state.queue.podcast
                                }
                                if (partial) {
                                    if (layout != R.layout.widget_meowsic_insights && layout != R.layout.widget_meowsic_playlists) {
                                        updateControls(context, manager, id, layout, old!!.first, state)
                                    }
                                } else {
                                    val views = render(context, manager, id, layout, state, data)
                                    currentCoroutineContext().ensureActive()
                                    manager.updateAppWidget(id, views)
                                    if (Build.VERSION.SDK_INT < 31 && layout == R.layout.widget_meowsic_adaptive) {
                                        @Suppress("DEPRECATION")
                                        manager.notifyAppWidgetViewDataChanged(id, R.id.queue)
                                    }
                                }
                                if (previous == null && remaining.decrementAndGet() == 0) finished.complete(Unit)
                                previous = change
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.w("MeowsicWidget", "Widget update failed", e)
                            }
                        }
                    }
                }
                awaitCancellation()
            } finally {
                finished.complete(Unit)
            }
        }
    }

    private fun RemoteViews.transport(state: MeowsicWidgetState) {
        setImageViewResource(R.id.play_icon, if (state.isPlaying) R.drawable.ic_meowsic_pause else R.drawable.ic_meowsic_play)
        setContentDescription(R.id.play, if (state.isPlaying) "Pause" else "Play")
    }

    private fun RemoteViews.star(state: MeowsicWidgetState) {
        setImageViewResource(R.id.star, if (state.isFavourite) R.drawable.ic_meowsic_star_filled else R.drawable.ic_meowsic_star_outline)
        setContentDescription(R.id.star, if (state.isFavourite) "Remove from favourites" else "Add to favourites")
    }

    private fun RemoteViews.position(state: MeowsicWidgetState) {
        val value = if (state.durationMs > 0) (1000.0 * state.positionMs / state.durationMs).toInt() else 0
        setProgressBar(R.id.progress, 1000, value.coerceIn(0, 1000), false)
    }

    @Suppress("DEPRECATION")
    private fun updateControls(context: Context, manager: AppWidgetManager, id: Int, requested: Int,
                               before: MeowsicWidgetState, state: MeowsicWidgetState) {
        val layout = if (requested == R.layout.widget_meowsic_adaptive &&
            manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) < 180
        ) R.layout.widget_meowsic_adaptive_compact else requested
        val progressBar = layout == R.layout.widget_meowsic_showcase || layout == R.layout.widget_meowsic_modern ||
            layout == R.layout.widget_meowsic_adaptive_compact
        val hasStar = layout != R.layout.widget_meowsic_slim && layout != R.layout.widget_meowsic_quick &&
            layout != R.layout.widget_meowsic_vinyl
        val playChanged = before.isPlaying != state.isPlaying
        val starChanged = hasStar && before.isFavourite != state.isFavourite
        val moved = progressBar && (before.positionMs != state.positionMs || before.durationMs != state.durationMs)
        if (!playChanged && !starChanged && !moved) return
        val patch = RemoteViews(context.packageName, layout)
        if (playChanged) patch.transport(state)
        if (starChanged) patch.star(state)
        if (moved) patch.position(state)
        manager.partiallyUpdateAppWidget(id, patch)
    }

    @Suppress("DEPRECATION")
    private suspend fun render(
        context: Context, manager: AppWidgetManager, id: Int, requested: Int,
        state: MeowsicWidgetState, library: WidgetLibrary
    ): RemoteViews {
        val options = manager.getAppWidgetOptions(id)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val layout = if (requested == R.layout.widget_meowsic_adaptive && height < 180)
            R.layout.widget_meowsic_adaptive_compact else requested
        val views = RemoteViews(context.packageName, layout)
        val open = Actions.open(context, "player")
        val browse = Actions.open(context, "library")
        val song = state.song
        val quick = layout == R.layout.widget_meowsic_quick
        val grid = layout == R.layout.widget_meowsic_playlists
        val vinyl = layout == R.layout.widget_meowsic_vinyl
        val deck = layout == R.layout.widget_meowsic_turntable
        val slim = layout == R.layout.widget_meowsic_slim
        val compact = layout == R.layout.widget_meowsic_compact
        val showcase = layout == R.layout.widget_meowsic_showcase
        val flow = layout == R.layout.widget_meowsic_modern || layout == R.layout.widget_meowsic_adaptive_compact
        val expanded = layout == R.layout.widget_meowsic_adaptive
        views.setOnClickPendingIntent(R.id.widget_card, if (grid) browse else open)
        if (layout == R.layout.widget_meowsic_insights) {
            val stats = library.insights
            val top = stats.top
            views.setViewVisibility(R.id.empty, if (top == null) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.summary, if (top != null) View.VISIBLE else View.GONE)
            if (top != null) {
                val minutes = stats.elapsed / 60000
                val duration = when {
                    minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
                    minutes > 0 -> "${minutes}m"
                    else -> "<1m"
                }
                views.setTextViewText(R.id.minutes, duration)
                views.setTextViewText(R.id.plays, if (stats.plays == 1) "1 track" else "${stats.plays} tracks")
                views.setTextViewText(R.id.best_artist, stats.artist)
                views.setTextViewText(R.id.track, top.title)
                val action = Actions.command(context, Actions.ACTION_PLAY_QUICK_MIX, "top:${top.id}")
                views.setOnClickPendingIntent(R.id.top_play, action)
                views.setOnClickPendingIntent(R.id.art, action)
                views.setContentDescription(R.id.art, "Play ${top.title}")
                val artwork = MeowsicWidgetArtwork.load(context, top.thumbnailUrl, TILE_ART_PX, .18f)
                if (artwork != null) views.setImageViewBitmap(R.id.art, artwork.bitmap)
                else views.setImageViewResource(R.id.art, R.drawable.ic_meowsic_brand_badge)
            }
            return views
        }
        if (Build.VERSION.SDK_INT >= 31 && showcase) {
            views.setViewLayoutHeight(R.id.showcase_panel, maxOf(94f, height * .35f), TypedValue.COMPLEX_UNIT_DIP)
        }
        if (grid || quick) {
            if (grid) {
                views.setOnClickPendingIntent(R.id.library, browse)
                views.setViewVisibility(R.id.pair4, if (height >= 180) View.VISIBLE else View.GONE)
            }
            val tiles = if (grid) library.playlists else library.quick
            val count = if (quick) 5 else if (height >= 180) 6 else 4
            if (quick) {
                views.setViewVisibility(R.id.mixes, if (tiles.isEmpty()) View.GONE else View.VISIBLE)
                val side = if (Build.VERSION.SDK_INT >= 31) quickTileDp(width, height) else 48f
                val header = if (tiles.isEmpty()) height.toFloat() else height - side - 14f
                // Keep the full 48 dp control row when the launcher uses a large font scale.
                val metrics = context.resources.displayMetrics
                val textRoom = (header - 48f).coerceAtLeast(48f)
                fun fitLabel(id: Int, sp: Float) {
                    val scaled = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics)
                    views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_PX,
                        minOf(scaled, sp * metrics.density * textRoom / 40f))
                }
                fitLabel(R.id.track, 16f)
                fitLabel(R.id.artist, 13f)
                if (Build.VERSION.SDK_INT >= 31) {
                    val artSize = (header - 16f).coerceIn(80f, 92f)
                    views.setViewLayoutWidth(R.id.art, artSize, TypedValue.COMPLEX_UNIT_DIP)
                    views.setViewLayoutHeight(R.id.art, artSize, TypedValue.COMPLEX_UNIT_DIP)
                    for (i in 0 until 5) {
                        views.setViewLayoutHeight(tileIds[i], side, TypedValue.COMPLEX_UNIT_DIP)
                        views.setViewLayoutWidth(tileIds[i], side, TypedValue.COMPLEX_UNIT_DIP)
                    }
                }
            }
            val covers = coroutineScope {
                tiles.take(count).map { item ->
                    async { MeowsicWidgetArtwork.load(context, item.artwork, TILE_ART_PX, if (quick) 0f else .15f) }
                }.awaitAll()
            }
            for (i in 0 until count) {
                val item = tiles.getOrNull(i)
                views.setViewVisibility(tileIds[i], if (item != null) View.VISIBLE else if (quick) View.GONE else View.INVISIBLE)
                if (item == null) continue
                val favourite = item.key == "favourites"
                val art = covers[i]
                if (art != null) views.setImageViewBitmap(coverIds[i], art.bitmap)
                else views.setImageViewResource(coverIds[i], if (favourite) R.drawable.ic_meowsic_favourites_cover else R.drawable.ic_meowsic_brand_badge)
                views.setTextViewText(nameIds[i], item.title)
                if (quick) views.setInt(nameIds[i], "setBackgroundColor", art?.accent ?: 0xFFFFA0AE.toInt())
                else views.setTextViewText(countIds[i], item.count?.let { if (it == 1) "1 song" else "$it songs" } ?: "Playlist")
                views.setContentDescription(tileIds[i], if (item.count == 0) "Open ${item.title}" else "Play ${item.title}")
                views.setOnClickPendingIntent(tileIds[i], if (item.count == 0) Actions.open(context, item.key)
                    else Actions.command(context, Actions.ACTION_PLAY_QUICK_MIX, item.key))
            }
            if (grid) return views
        }
        val radius = when {
            vinyl || deck -> -1f
            showcase || compact -> 0f
            quick -> .10f
            else -> .18f
        }
        val artUrl = song?.let { MeowsicDownloadManager.getLocalArtworkUri(it.id)?.toString() ?: it.thumbnailUrl }
        val cover = MeowsicWidgetArtwork.load(context, artUrl, MAIN_ART_PX, radius, quick = quick)
            ?: if (vinyl || deck) MeowsicWidgetArtwork.idleDisc(context) else null
        val tint = cover?.tint ?: if (quick && song == null) 0xFF1A1A20.toInt() else 0xFF141418.toInt()
        with(views) {
            setTextViewText(R.id.track, state.title)
            if (!vinyl) setTextViewText(R.id.artist, state.artist)
            if (!vinyl && !deck) setInt(R.id.surface, "setColorFilter", tint)
            if (cover != null) {
                setImageViewBitmap(R.id.art, cover.bitmap)
                if (flow) setImageViewBitmap(R.id.backdrop, cover.bitmap)
            } else {
                setImageViewResource(R.id.art, R.drawable.ic_meowsic_brand_badge)
                if (flow) setImageViewResource(R.id.backdrop, 0)
            }
            setOnClickPendingIntent(R.id.art, open)
            transport(state)
            if (quick) setInt(R.id.play_icon, "setColorFilter", tint)
            setOnClickPendingIntent(R.id.play, if (song == null) open else Actions.command(context, Actions.ACTION_PLAY_PAUSE))
            if (!compact) setOnClickPendingIntent(R.id.next, if (song == null) open else Actions.command(context, Actions.ACTION_NEXT))
            if (!compact && !slim && !vinyl) setOnClickPendingIntent(R.id.prev, if (song == null) open else Actions.command(context, Actions.ACTION_PREV))
            if (flow || showcase || compact || expanded || deck) {
                setViewVisibility(R.id.star, if (state.queue.podcast) View.INVISIBLE else View.VISIBLE)
                star(state)
                setOnClickPendingIntent(R.id.star, if (song == null) open else Actions.command(context, Actions.ACTION_TOGGLE_FAVOURITE, song.id))
            }
            if (flow || showcase) position(state)
            if (expanded) {
                setPendingIntentTemplate(R.id.queue, Actions.command(context, Actions.ACTION_PLAY_QUEUE_ITEM, id.toString()))
                if (Build.VERSION.SDK_INT >= 31) {
                    val items = RemoteViews.RemoteCollectionItems.Builder()
                    val rows = coroutineScope {
                        state.queue.visibleQueue().map { index ->
                            async { index.toLong() to queueRow(context, state.queue, index) }
                        }.awaitAll()
                    }
                    rows.forEach { (key, view) -> items.addItem(key, view) }
                    setRemoteAdapter(R.id.queue, items.build())
                } else {
                    setRemoteAdapter(R.id.queue, Intent(context, MeowsicQueueWidgetService::class.java)
                        .setData(Uri.parse("meowsic://queue/$id")))
                }
            }
        }
        return views
    }
}
