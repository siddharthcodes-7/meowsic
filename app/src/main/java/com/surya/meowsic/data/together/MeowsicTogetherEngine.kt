package com.surya.meowsic.data.together

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.surya.meowsic.data.security.SecurityValidators
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * High-level playback sync commands dispatched to SearchViewModel.
 */
sealed interface RemoteSyncCommand {
    data class ChangeTrack(
        val track: TrackInfo,
        val queue: List<TrackInfo> = emptyList(),
        val positionMs: Long = 0L,
        val revision: Long = 0L,
        val shouldPlay: Boolean = true
    ) : RemoteSyncCommand

    data class Play(
        val trackId: String,
        val positionMs: Long,
        val serverTime: Long = 0L
    ) : RemoteSyncCommand

    data class Pause(
        val trackId: String,
        val positionMs: Long
    ) : RemoteSyncCommand

    data class Seek(
        val trackId: String,
        val positionMs: Long
    ) : RemoteSyncCommand

    data class BufferComplete(
        val trackId: String
    ) : RemoteSyncCommand

    data class FullSync(
        val track: TrackInfo?,
        val queue: List<TrackInfo> = emptyList(),
        val isPlaying: Boolean,
        val positionMs: Long,
        val lastUpdateMs: Long,
        val revision: Long
    ) : RemoteSyncCommand

    data class SetVolume(
        val volume: Float
    ) : RemoteSyncCommand

    data class HostPlayParticipantTrack(
        val track: TrackInfo,
        val requestedBy: String = ""
    ) : RemoteSyncCommand

    data class HostExecuteGuestControl(
        val command: String,
        val seekPositionMs: Long = 0L,
        val fromUsername: String = ""
    ) : RemoteSyncCommand
}

/**
 * Singleton Play Together / Listen Together Engine:
 * Auto-connecting, resilient WebSocket client with zero-latency action queueing,
 * live round-trip ping measurement, monotonic sequence numbers, buffer handshake,
 * participant control & song suggestions, host handoff, and synchronized Media3 playback.
 */
object MeowsicTogetherEngine {

    private const val TAG = "MeowsicTogether"
    const val DEFAULT_SERVER_URL = "wss://metroserverx.meowery.eu/ws"
    const val DEFAULT_SERVER_LABEL = "Community Relay · EU"
    private const val PREFS_NAME = "meowsic_together_prefs"
    const val GUEST_CMD_PREFIX = "__meowsic_cmd__:"

    fun isControlCommandTrack(track: TrackInfo?): Boolean {
        if (track == null) return false
        val id = track.id.trim()
        val album = track.album.trim()
        val title = track.title.trim()
        val artist = track.artist.trim()
        return id.startsWith(GUEST_CMD_PREFIX) ||
            album.startsWith(GUEST_CMD_PREFIX) ||
            id.equals("cmd", ignoreCase = true) ||
            (title.equals("cmd", ignoreCase = true) && artist.equals("meowsic", ignoreCase = true))
    }

    fun isControlCommandId(trackId: String?): Boolean {
        if (trackId == null) return false
        val trimmed = trackId.trim()
        return trimmed.startsWith(GUEST_CMD_PREFIX) || trimmed.equals("cmd", ignoreCase = true)
    }

    // SharedPreferences Keys
    private const val KEY_CUSTOM_SERVER = "custom_server"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_AUTO_APPROVE = "auto_approve"
    private const val KEY_PARTICIPANT_CONTROL = "allow_participant_control"
    private const val KEY_FOLLOW_VOLUME = "follow_volume"
    private const val KEY_BLOCKED_USERS = "blocked_users"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var prefs: SharedPreferences? = null

    private val _state = MutableStateFlow(TogetherUiState())
    val state: StateFlow<TogetherUiState> = _state.asStateFlow()

    // Dedicated WebSocket client with zero readTimeout and SSRF-safe DNS
    private val wsClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(SecurityValidators.ssrfSafeDns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private var activeWebSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var sessionToken: String? = null
    private val hostSequence = AtomicLong(0L)
    private val requestIdCounter = AtomicLong(1L)
    private var serverClockOffsetMs = 0L
    private var latestTrackRevision = 0L

    // Pending action queued while connecting (e.g. Create/Join before socket is open)
    private var pendingAction: (() -> Unit)? = null

    // Callbacks for player synchronization in SearchViewModel
    var onRemoteSyncCommand: ((RemoteSyncCommand) -> Unit)? = null
    var onHostInitialSyncRequired: (() -> Unit)? = null

    var onRemotePlaybackAction: ((PlaybackActionPayload) -> Unit)? = null
    var onRemoteSyncState: ((SyncStatePayload) -> Unit)? = null
    var onRemoteJoinApproved: ((JoinApprovedPayload) -> Unit)? = null

    fun initialize(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp

        val rawCustomServer = sp.getString(KEY_CUSTOM_SERVER, "").orEmpty().trim()
        val validCustomServer = if (rawCustomServer.isNotBlank()) {
            SecurityValidators.validatePublicWssUrl(rawCustomServer).orEmpty().also { validated ->
                if (validated.isEmpty()) {
                    sp.edit().remove(KEY_CUSTOM_SERVER).apply()
                }
            }
        } else {
            ""
        }

        val displayName = sp.getString(KEY_DISPLAY_NAME, "").orEmpty()
        val autoApprove = sp.getBoolean(KEY_AUTO_APPROVE, true)
        val participantControl = sp.getBoolean(KEY_PARTICIPANT_CONTROL, false)
        val followVolume = sp.getBoolean(KEY_FOLLOW_VOLUME, true)
        val blocked = sp.getStringSet(KEY_BLOCKED_USERS, emptySet()) ?: emptySet()

        _state.update {
            it.copy(
                customServerUrl = validCustomServer,
                myDisplayName = displayName,
                autoApproveJoins = autoApprove,
                allowParticipantControl = participantControl,
                followHostVolume = followVolume,
                blockedUsers = blocked.toSet()
            )
        }
    }

    /**
     * Called automatically when the Together screen opens.
     * Connects silently if not already connected or connecting.
     */
    fun ensureConnected(context: Context) {
        initialize(context)
        val currentStatus = _state.value.connectionState
        if (currentStatus !is TogetherConnectionState.Connected && currentStatus !is TogetherConnectionState.Connecting) {
            connect()
        }
    }

    fun isHostInRoom(): Boolean = _state.value.inRoom && _state.value.isHost
    fun isGuestInRoom(): Boolean = _state.value.inRoom && !_state.value.isHost
    fun canControlPlayback(): Boolean = isHostInRoom() || (_state.value.inRoom && _state.value.allowParticipantControl)

    // =======================================================================
    // Connection Lifecycle
    // =======================================================================

    fun connect(serverUrl: String? = null) {
        val raw = (serverUrl ?: _state.value.customServerUrl).trim()
        val candidateUrl = if (raw.isBlank()) DEFAULT_SERVER_URL else raw
        val targetUrl = SecurityValidators.validatePublicWssUrl(candidateUrl)

        if (targetUrl == null) {
            val errorMsg = "Invalid server URL (must be a public wss:// address)"
            _state.update {
                it.copy(
                    connectionState = TogetherConnectionState.Error(errorMsg),
                    statusMessage = errorMsg
                )
            }
            return
        }

        disconnectInternal(clearState = false)

        _state.update {
            it.copy(
                connectionState = TogetherConnectionState.Connecting,
                statusMessage = "Connecting to $targetUrl..."
            )
        }

        try {
            val request = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "Meowsic/1.0 (Android)")
                .build()
            activeWebSocket = wsClient.newWebSocket(request, createWebSocketListener(targetUrl))
        } catch (e: Exception) {
            val detail = e.localizedMessage ?: e.javaClass.simpleName
            Log.e(TAG, "Failed to start WebSocket connection to $targetUrl: $detail", e)
            _state.update {
                it.copy(
                    connectionState = TogetherConnectionState.Error(detail),
                    statusMessage = "Connection failed: $detail"
                )
            }
        }
    }

    fun disconnect() {
        pendingAction = null
        disconnectInternal(clearState = true)
        _state.update {
            it.copy(
                connectionState = TogetherConnectionState.Disconnected,
                inRoom = false,
                isHost = false,
                roomCode = "",
                users = emptyList(),
                pendingJoinRequests = emptyList(),
                pendingSuggestions = emptyList(),
                currentTrack = null,
                bufferingUsers = emptyList(),
                statusMessage = "Disconnected"
            )
        }
    }

    private fun disconnectInternal(clearState: Boolean = false) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        try {
            activeWebSocket?.close(1000, "Normal closure")
        } catch (_: Exception) {}
        activeWebSocket = null
        if (clearState) {
            sessionToken = null
            hostSequence.set(0L)
            latestTrackRevision = 0L
        }
    }

    private fun createWebSocketListener(activeUrl: String): WebSocketListener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            Log.d(TAG, "WebSocket connected to $activeUrl")
            _state.update {
                it.copy(
                    connectionState = TogetherConnectionState.Connected(latencyMs = 0L),
                    statusMessage = "Connected"
                )
            }

            // 1. Send client capabilities binary frame
            runCatching {
                val capBytes = MeowsicTogetherCodec.encodeClientCapabilities()
                sendEnvelope("client_capabilities", capBytes)
            }.onFailure { err ->
                Log.e(TAG, "Failed to send initial capabilities", err)
            }

            // 2. Start heartbeat ping loop
            startHeartbeat()

            // 3. Fire any queued action (e.g. user tapped Create/Join while connecting)
            val action = pendingAction
            pendingAction = null
            if (action != null) {
                scope.launch {
                    delay(50L)
                    action()
                }
            }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            val raw = bytes.toByteArray()
            scope.launch {
                handleIncomingBinaryFrame(raw)
            }
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            Log.d(TAG, "Received unexpected text frame from $activeUrl: $text")
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            Log.d(TAG, "WebSocket closing ($activeUrl): $code / $reason")
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.d(TAG, "WebSocket closed ($activeUrl): $code / $reason")
            heartbeatJob?.cancel()
            _state.update {
                it.copy(
                    connectionState = TogetherConnectionState.Disconnected,
                    inRoom = false,
                    isHost = false,
                    users = emptyList(),
                    pendingJoinRequests = emptyList(),
                    pendingSuggestions = emptyList(),
                    bufferingUsers = emptyList(),
                    statusMessage = "Disconnected"
                )
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val httpInfo = response?.let { "HTTP ${it.code} ${it.message}" }
            val detail = listOfNotNull(httpInfo, t.localizedMessage ?: t.javaClass.simpleName).joinToString(" • ")
            Log.e(TAG, "WebSocket failed ($activeUrl): $detail", t)
            heartbeatJob?.cancel()
            _state.update {
                it.copy(
                    connectionState = TogetherConnectionState.Error(detail),
                    inRoom = false,
                    isHost = false,
                    pendingSuggestions = emptyList(),
                    bufferingUsers = emptyList(),
                    statusMessage = detail
                )
            }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            var seq = 1L
            while (isActive) {
                val pingBytes = MeowsicTogetherCodec.encodePing(
                    clientTime = System.currentTimeMillis(),
                    sequence = seq++
                )
                sendEnvelope("ping", pingBytes)
                delay(15_000L)
            }
        }
    }

    // =======================================================================
    // Incoming Message Handler
    // =======================================================================

    private fun handleIncomingBinaryFrame(rawBytes: ByteArray) {
        val envelope = try {
            MeowsicTogetherCodec.decodeEnvelope(rawBytes)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode envelope", e)
            return
        }

        val payload = if (envelope.compressed) {
            MeowsicTogetherCodec.decompressGzip(envelope.payload)
        } else {
            envelope.payload
        }

        when (envelope.type) {
            "server_capabilities" -> {
                Log.d(TAG, "Server capabilities acknowledged")
            }

            "room_created" -> {
                val p = MeowsicTogetherCodec.decodeRoomCreated(payload)
                sessionToken = p.sessionToken
                hostSequence.set(0L)
                _state.update {
                    it.copy(
                        inRoom = true,
                        isHost = true,
                        roomCode = p.roomCode,
                        myUserId = p.userId,
                        users = listOf(
                            UserInfo(
                                userId = p.userId,
                                username = it.myDisplayName.ifBlank { "Host" },
                                isHost = true,
                                isConnected = true
                            )
                        ),
                        pendingSuggestions = emptyList(),
                        bufferingUsers = emptyList(),
                        statusMessage = "Room created: ${p.roomCode}"
                    )
                }
                // Host instant sync: trigger initial song broadcast if host already has track playing
                onHostInitialSyncRequired?.invoke()
            }

            "join_request" -> {
                val p = MeowsicTogetherCodec.decodeJoinRequest(payload)
                val current = _state.value
                if (current.isHost) {
                    if (current.blockedUsers.contains(p.username.trim().lowercase())) {
                        rejectJoin(p.userId, "Blocked by host")
                    } else if (current.autoApproveJoins) {
                        approveJoin(p.userId)
                    } else {
                        _state.update {
                            it.copy(pendingJoinRequests = it.pendingJoinRequests + p)
                        }
                    }
                }
            }

            "join_approved" -> {
                val p = MeowsicTogetherCodec.decodeJoinApproved(payload)
                sessionToken = p.sessionToken
                val roomUsers = p.roomState?.users ?: emptyList()
                val roomState = p.roomState
                if (roomState != null && roomState.revision > latestTrackRevision) {
                    latestTrackRevision = roomState.revision
                }
                val rawCurrentTrack = p.roomState?.currentTrack
                val filteredTrack = if (isControlCommandTrack(rawCurrentTrack) || isControlCommandId(rawCurrentTrack?.id)) null else rawCurrentTrack
                val filteredQueue = p.roomState?.queue?.filterNot { isControlCommandTrack(it) || isControlCommandId(it.id) } ?: emptyList()

                _state.update {
                    it.copy(
                        inRoom = true,
                        isHost = (p.userId == p.roomState?.hostId),
                        roomCode = p.roomCode,
                        myUserId = p.userId,
                        users = roomUsers,
                        currentTrack = filteredTrack,
                        isPlaying = p.roomState?.isPlaying ?: false,
                        positionMs = p.roomState?.position ?: 0L,
                        pendingSuggestions = emptyList(),
                        bufferingUsers = emptyList(),
                        statusMessage = "Joined room ${p.roomCode}"
                    )
                }
                onRemoteJoinApproved?.invoke(p)
                if (roomState != null) {
                    onRemoteSyncCommand?.invoke(
                        RemoteSyncCommand.FullSync(
                            track = filteredTrack,
                            queue = filteredQueue,
                            isPlaying = roomState.isPlaying,
                            positionMs = roomState.position,
                            lastUpdateMs = roomState.lastUpdate,
                            revision = roomState.revision
                        )
                    )
                }
            }

            "join_rejected" -> {
                val p = MeowsicTogetherCodec.decodeJoinRejected(payload)
                _state.update {
                    it.copy(statusMessage = "Join rejected: ${p.reason.ifEmpty { "Host rejected request" }}")
                }
            }

            "user_joined" -> {
                val p = MeowsicTogetherCodec.decodeUserJoined(payload)
                _state.update { state ->
                    val existing = state.users.toMutableList()
                    val idx = existing.indexOfFirst { it.userId == p.userId }
                    if (idx >= 0) {
                        existing[idx] = existing[idx].copy(username = p.username, isConnected = true)
                    } else {
                        existing.add(UserInfo(userId = p.userId, username = p.username, isHost = false, isConnected = true))
                    }
                    state.copy(users = existing)
                }
                if (_state.value.isHost) {
                    onHostInitialSyncRequired?.invoke()
                }
            }

            "user_left" -> {
                val p = MeowsicTogetherCodec.decodeUserLeft(payload)
                _state.update { state ->
                    state.copy(users = state.users.filterNot { it.userId == p.userId })
                }
            }

            "buffer_wait" -> {
                val p = MeowsicTogetherCodec.decodeBufferWait(payload)
                _state.update { it.copy(bufferingUsers = p.waitingFor) }
            }

            "buffer_complete" -> {
                val p = MeowsicTogetherCodec.decodeBufferComplete(payload)
                _state.update { it.copy(bufferingUsers = emptyList()) }
                if (!isControlCommandId(p.trackId)) {
                    onRemoteSyncCommand?.invoke(RemoteSyncCommand.BufferComplete(p.trackId))
                }
            }

            "sync_playback" -> {
                val p = MeowsicTogetherCodec.decodePlaybackAction(payload)
                // Ignore incoming sync_playback if origin_user_id == myUserId (prevents host self-echo)
                if (p.originUserId.isNotEmpty() && p.originUserId == _state.value.myUserId) {
                    return
                }

                // Never process or sync fake control command tracks
                if (isControlCommandId(p.trackId) || isControlCommandTrack(p.trackInfo)) {
                    return
                }

                if (p.revision > latestTrackRevision) {
                    latestTrackRevision = p.revision
                }

                val filteredQueue = p.queue.filterNot { isControlCommandTrack(it) || isControlCommandId(it.id) }

                _state.update {
                    when (p.action) {
                        "play" -> it.copy(isPlaying = true, positionMs = p.position)
                        "pause" -> it.copy(isPlaying = false, positionMs = p.position)
                        "seek" -> it.copy(positionMs = p.position)
                        "change_track" -> it.copy(currentTrack = p.trackInfo ?: it.currentTrack, positionMs = p.position, isPlaying = true)
                        "update_track" -> it.copy(currentTrack = p.trackInfo ?: it.currentTrack)
                        else -> it
                    }
                }

                onRemotePlaybackAction?.invoke(p)

                when (p.action) {
                    "change_track" -> {
                        val track = p.trackInfo
                        if (track != null && track.id.isNotBlank() && !isControlCommandTrack(track) && !isControlCommandId(track.id)) {
                            onRemoteSyncCommand?.invoke(
                                RemoteSyncCommand.ChangeTrack(
                                    track = track,
                                    queue = filteredQueue,
                                    positionMs = p.position,
                                    revision = if (p.revision > 0L) p.revision else p.hostSequence,
                                    shouldPlay = true
                                )
                            )
                        }
                    }
                    "play" -> {
                        if (!isControlCommandId(p.trackId)) {
                            onRemoteSyncCommand?.invoke(
                                RemoteSyncCommand.Play(
                                    trackId = p.trackId,
                                    positionMs = p.position,
                                    serverTime = p.serverTime
                                )
                            )
                        }
                    }
                    "pause" -> {
                        if (!isControlCommandId(p.trackId)) {
                            onRemoteSyncCommand?.invoke(
                                RemoteSyncCommand.Pause(
                                    trackId = p.trackId,
                                    positionMs = p.position
                                )
                            )
                        }
                    }
                    "seek" -> {
                        if (!isControlCommandId(p.trackId)) {
                            onRemoteSyncCommand?.invoke(
                                RemoteSyncCommand.Seek(
                                    trackId = p.trackId,
                                    positionMs = p.position
                                )
                            )
                        }
                    }
                    "set_volume" -> {
                        onRemoteSyncCommand?.invoke(RemoteSyncCommand.SetVolume(p.volume))
                    }
                }
            }

            "sync_state" -> {
                val p = MeowsicTogetherCodec.decodeSyncState(payload)
                if (p.revision > latestTrackRevision) {
                    latestTrackRevision = p.revision
                }
                val filteredTrack = if (isControlCommandTrack(p.currentTrack) || isControlCommandId(p.currentTrack?.id)) null else p.currentTrack
                val filteredQueue = p.queue.filterNot { isControlCommandTrack(it) || isControlCommandId(it.id) }

                _state.update {
                    it.copy(
                        currentTrack = if (isControlCommandTrack(p.currentTrack) || isControlCommandId(p.currentTrack?.id)) it.currentTrack else (p.currentTrack ?: it.currentTrack),
                        isPlaying = p.isPlaying,
                        positionMs = p.position
                    )
                }
                onRemoteSyncState?.invoke(p)
                onRemoteSyncCommand?.invoke(
                    RemoteSyncCommand.FullSync(
                        track = filteredTrack,
                        queue = filteredQueue,
                        isPlaying = p.isPlaying,
                        positionMs = p.position,
                        lastUpdateMs = p.lastUpdate,
                        revision = p.revision
                    )
                )
            }

            "suggestion_received" -> {
                val p = MeowsicTogetherCodec.decodeSuggestionReceived(payload)
                val track = p.trackInfo

                // 1. ALWAYS intercept control commands FIRST — NEVER approve, queue, or play them as a song!
                if (isControlCommandTrack(track) || isControlCommandId(track?.id)) {
                    // Clean up the suggestion slot silently on the server
                    val rejectBytes = MeowsicTogetherCodec.encodeRejectSuggestion(p.suggestionId, "cmd_handled")
                    sendEnvelope("reject_suggestion", rejectBytes)

                    // Execute only if we are the Host, sender isn't blocked, and Participant Music Control is ON
                    val current = _state.value
                    if (isHostInRoom() &&
                        !current.blockedUsers.contains(p.fromUsername.trim().lowercase()) &&
                        current.allowParticipantControl
                    ) {
                        val rawCmd = when {
                            track != null && track.id.startsWith(GUEST_CMD_PREFIX) -> track.id.removePrefix(GUEST_CMD_PREFIX)
                            track != null && track.album.startsWith(GUEST_CMD_PREFIX) -> track.album.removePrefix(GUEST_CMD_PREFIX)
                            else -> ""
                        }
                        when {
                            rawCmd.startsWith("seek:") -> {
                                val posMs = rawCmd.removePrefix("seek:").toLongOrNull() ?: 0L
                                onRemoteSyncCommand?.invoke(
                                    RemoteSyncCommand.HostExecuteGuestControl("seek", posMs, p.fromUsername)
                                )
                            }
                            rawCmd in setOf("play", "pause", "next", "prev") -> {
                                onRemoteSyncCommand?.invoke(
                                    RemoteSyncCommand.HostExecuteGuestControl(rawCmd, 0L, p.fromUsername)
                                )
                            }
                        }
                    }
                    return // CRITICAL: MUST return immediately so it NEVER falls through to playSong!
                }

                val current = _state.value
                if (current.isHost) {
                    if (current.blockedUsers.contains(p.fromUsername.trim().lowercase())) {
                        rejectSuggestion(p.suggestionId, "Blocked by host")
                        return
                    }
                    if (current.allowParticipantControl) {
                        approveSuggestion(p.suggestionId)
                        p.trackInfo?.let { t ->
                            if (!isControlCommandTrack(t) && !isControlCommandId(t.id)) {
                                onRemoteSyncCommand?.invoke(
                                    RemoteSyncCommand.HostPlayParticipantTrack(t, requestedBy = p.fromUsername)
                                )
                            }
                        }
                    } else {
                        _state.update { state ->
                            state.copy(pendingSuggestions = state.pendingSuggestions + p)
                        }
                    }
                }
            }

            "suggestion_submitted" -> {
                val p = MeowsicTogetherCodec.decodeSuggestionSubmitted(payload)
                if (isControlCommandTrack(p.trackInfo) || isControlCommandId(p.trackInfo?.id)) {
                    return
                }
                val title = p.trackInfo?.title.orEmpty().ifEmpty { "Song" }
                _state.update { it.copy(statusMessage = "Suggested \"$title\" to host") }
            }

            "suggestion_approved" -> {
                val p = MeowsicTogetherCodec.decodeSuggestionApproved(payload)
                if (isControlCommandTrack(p.trackInfo) || isControlCommandId(p.trackInfo?.id)) {
                    return
                }
                val title = p.trackInfo?.title.orEmpty().ifEmpty { "Song" }
                _state.update { it.copy(statusMessage = "Host accepted \"$title\"") }
            }

            "suggestion_rejected" -> {
                val p = MeowsicTogetherCodec.decodeSuggestionRejected(payload)
                if (p.reason == "cmd_handled") {
                    return
                }
                val reason = p.reason.ifEmpty { "Host declined request" }
                _state.update { it.copy(statusMessage = "Song suggestion declined: $reason") }
            }

            "host_changed" -> {
                val p = MeowsicTogetherCodec.decodeHostChanged(payload)
                _state.update { state ->
                    val isMe = state.myUserId == p.newHostId
                    val updatedUsers = state.users.map { u ->
                        u.copy(isHost = (u.userId == p.newHostId))
                    }
                    if (isMe) {
                        hostSequence.set(0L)
                    }
                    val hostName = p.newHostName.ifEmpty {
                        state.users.find { it.userId == p.newHostId }?.username ?: "A listener"
                    }
                    state.copy(
                        isHost = isMe,
                        users = updatedUsers,
                        statusMessage = "$hostName is now the host"
                    )
                }
            }

            "pong" -> {
                val p = MeowsicTogetherCodec.decodePong(payload)
                val now = System.currentTimeMillis()
                val rtt = (now - p.clientTime).coerceAtLeast(0L)
                val latency = rtt / 2
                if (p.serverTime > 0L) {
                    serverClockOffsetMs = p.serverTime - (p.clientTime + latency)
                }
                _state.update {
                    it.copy(
                        latencyMs = latency,
                        connectionState = TogetherConnectionState.Connected(latency),
                        serverClockOffsetMs = serverClockOffsetMs
                    )
                }
            }

            "kicked" -> {
                val p = MeowsicTogetherCodec.decodeKicked(payload)
                _state.update {
                    it.copy(
                        inRoom = false,
                        isHost = false,
                        roomCode = "",
                        users = emptyList(),
                        pendingJoinRequests = emptyList(),
                        pendingSuggestions = emptyList(),
                        bufferingUsers = emptyList(),
                        statusMessage = "You were removed from the room: ${p.reason}"
                    )
                }
            }

            "error" -> {
                val p = MeowsicTogetherCodec.decodeError(payload)
                _state.update {
                    it.copy(statusMessage = "Server error (${p.code}): ${p.message}")
                }
            }

            else -> {
                Log.d(TAG, "Unhandled together message: ${envelope.type}")
            }
        }
    }

    // =======================================================================
    // Outgoing Message Dispatcher
    // =======================================================================

    private fun sendEnvelope(type: String, payload: ByteArray) {
        val ws = activeWebSocket
        if (ws == null) {
            Log.w(TAG, "Cannot send envelope $type: WebSocket is null")
            return
        }
        runCatching {
            val envBytes = MeowsicTogetherCodec.encodeEnvelope(
                type = type,
                payload = payload,
                requestId = requestIdCounter.getAndIncrement()
            )
            ws.send(envBytes.toByteString())
        }.onFailure { e ->
            Log.e(TAG, "Error sending envelope $type", e)
        }
    }

    // =======================================================================
    // User Operations
    // =======================================================================

    fun createRoom(displayName: String) {
        val cleanName = displayName.trim().ifEmpty { "Host" }
        updateDisplayName(cleanName)
        hostSequence.set(0L)

        val currentState = _state.value.connectionState
        if (currentState is TogetherConnectionState.Connected) {
            sendEnvelope("create_room", MeowsicTogetherCodec.encodeCreateRoom(cleanName))
        } else {
            pendingAction = {
                sendEnvelope("create_room", MeowsicTogetherCodec.encodeCreateRoom(cleanName))
            }
            if (currentState !is TogetherConnectionState.Connecting) {
                connect()
            }
        }
    }

    fun joinRoom(roomCode: String, displayName: String) {
        val cleanCode = roomCode.trim().uppercase()
        val cleanName = displayName.trim().ifEmpty { "Listener" }
        updateDisplayName(cleanName)
        hostSequence.set(0L)

        val currentState = _state.value.connectionState
        if (currentState is TogetherConnectionState.Connected) {
            sendEnvelope("join_room", MeowsicTogetherCodec.encodeJoinRoom(cleanCode, cleanName))
        } else {
            pendingAction = {
                sendEnvelope("join_room", MeowsicTogetherCodec.encodeJoinRoom(cleanCode, cleanName))
            }
            if (currentState !is TogetherConnectionState.Connecting) {
                connect()
            }
        }
    }

    fun leaveRoom() {
        pendingAction = null
        sendEnvelope("leave_room", MeowsicTogetherCodec.encodeLeaveRoom())
        sessionToken = null
        hostSequence.set(0L)
        latestTrackRevision = 0L
        _state.update {
            it.copy(
                inRoom = false,
                isHost = false,
                roomCode = "",
                users = emptyList(),
                pendingJoinRequests = emptyList(),
                pendingSuggestions = emptyList(),
                currentTrack = null,
                bufferingUsers = emptyList(),
                statusMessage = "Left room"
            )
        }
    }

    fun approveJoin(userId: String) {
        sendEnvelope("approve_join", MeowsicTogetherCodec.encodeApproveJoin(userId))
        _state.update {
            it.copy(pendingJoinRequests = it.pendingJoinRequests.filterNot { req -> req.userId == userId })
        }
    }

    fun rejectJoin(userId: String, reason: String = "Rejected by host") {
        sendEnvelope("reject_join", MeowsicTogetherCodec.encodeRejectJoin(userId, reason))
        _state.update {
            it.copy(pendingJoinRequests = it.pendingJoinRequests.filterNot { req -> req.userId == userId })
        }
    }

    fun kickUser(userId: String, reason: String = "Removed by host") {
        sendEnvelope("kick_user", MeowsicTogetherCodec.encodeKickUser(userId, reason))
        _state.update { state ->
            state.copy(users = state.users.filterNot { it.userId == userId })
        }
    }

    fun blockUser(username: String) {
        val clean = username.trim().lowercase()
        if (clean.isBlank()) return
        val currentBlocked = _state.value.blockedUsers.toMutableSet()
        currentBlocked.add(clean)
        prefs?.edit()?.putStringSet(KEY_BLOCKED_USERS, currentBlocked)?.apply()
        _state.update { it.copy(blockedUsers = currentBlocked) }

        val userToKick = _state.value.users.firstOrNull { it.username.equals(clean, ignoreCase = true) }
        if (userToKick != null) {
            kickUser(userToKick.userId, "Blocked by host")
        }
    }

    fun unblockUser(username: String) {
        val clean = username.trim().lowercase()
        val currentBlocked = _state.value.blockedUsers.toMutableSet()
        currentBlocked.remove(clean)
        prefs?.edit()?.putStringSet(KEY_BLOCKED_USERS, currentBlocked)?.apply()
        _state.update { it.copy(blockedUsers = currentBlocked) }
    }

    fun requestSync() {
        sendEnvelope("request_sync", ByteArray(0))
    }

    // =======================================================================
    // Song Suggestions & Participant Control
    // =======================================================================

    fun suggestTrack(track: TrackInfo) {
        if (!_state.value.inRoom) return
        if (isControlCommandTrack(track) || isControlCommandId(track.id)) return
        val payload = MeowsicTogetherCodec.encodeSuggestTrack(track)
        sendEnvelope("suggest_track", payload)
        _state.update {
            it.copy(statusMessage = "Sent \"${track.title}\" to the room")
        }
    }

    fun sendGuestControlCommand(action: String, positionMs: Long = 0L) {
        if (!isGuestInRoom()) return
        val cmdId = if (action == "seek") "${GUEST_CMD_PREFIX}seek:$positionMs" else "${GUEST_CMD_PREFIX}$action"
        val controlPayload = TrackInfo(
            id = cmdId,
            title = "cmd",
            artist = "meowsic",
            album = cmdId,
            duration = 1000L,
            thumbnail = ""
        )
        sendEnvelope("suggest_track", MeowsicTogetherCodec.encodeSuggestTrack(controlPayload))
    }

    fun approveSuggestion(suggestionId: String) {
        val payload = MeowsicTogetherCodec.encodeApproveSuggestion(suggestionId)
        sendEnvelope("approve_suggestion", payload)
        _state.update { state ->
            state.copy(pendingSuggestions = state.pendingSuggestions.filterNot { it.suggestionId == suggestionId })
        }
    }

    fun rejectSuggestion(suggestionId: String, reason: String = "Rejected by host") {
        val payload = MeowsicTogetherCodec.encodeRejectSuggestion(suggestionId, reason)
        sendEnvelope("reject_suggestion", payload)
        _state.update { state ->
            state.copy(pendingSuggestions = state.pendingSuggestions.filterNot { it.suggestionId == suggestionId })
        }
    }

    fun acceptAndPlaySuggestion(suggestion: SuggestionReceivedPayload) {
        if (isControlCommandTrack(suggestion.trackInfo) || isControlCommandId(suggestion.trackInfo?.id)) {
            return
        }
        approveSuggestion(suggestion.suggestionId)
        suggestion.trackInfo?.let { track ->
            onRemoteSyncCommand?.invoke(
                RemoteSyncCommand.HostPlayParticipantTrack(track, requestedBy = suggestion.fromUsername)
            )
        }
    }

    fun transferHost(newHostUserId: String) {
        if (!isHostInRoom()) return
        val payload = MeowsicTogetherCodec.encodeTransferHost(newHostUserId)
        sendEnvelope("transfer_host", payload)
    }

    // =======================================================================
    // Playback Broadcasts (Host or Authorized Participant)
    // =======================================================================

    fun broadcastPlay(trackId: String = "", positionMs: Long = 0L) {
        if (!canControlPlayback()) return
        if (isControlCommandId(trackId)) return
        val seq = hostSequence.incrementAndGet()
        val payload = MeowsicTogetherCodec.encodePlaybackAction(
            action = "play",
            trackId = trackId,
            position = positionMs,
            hostSequence = seq
        )
        sendEnvelope("playback_action", payload)
    }

    fun broadcastPause(trackId: String = "", positionMs: Long = 0L) {
        if (!canControlPlayback()) return
        if (isControlCommandId(trackId)) return
        val seq = hostSequence.incrementAndGet()
        val payload = MeowsicTogetherCodec.encodePlaybackAction(
            action = "pause",
            trackId = trackId,
            position = positionMs,
            hostSequence = seq
        )
        sendEnvelope("playback_action", payload)
    }

    fun broadcastSeek(trackId: String = "", positionMs: Long = 0L) {
        if (!canControlPlayback()) return
        if (isControlCommandId(trackId)) return
        val seq = hostSequence.incrementAndGet()
        val payload = MeowsicTogetherCodec.encodePlaybackAction(
            action = "seek",
            trackId = trackId,
            position = positionMs,
            hostSequence = seq
        )
        sendEnvelope("playback_action", payload)
    }

    fun broadcastChangeTrack(
        track: TrackInfo,
        queue: List<TrackInfo> = emptyList(),
        positionMs: Long = 0L
    ) {
        if (!canControlPlayback()) return
        if (isControlCommandTrack(track) || isControlCommandId(track.id)) return
        val seq = hostSequence.incrementAndGet()
        val filteredQueue = queue.filterNot { isControlCommandTrack(it) || isControlCommandId(it.id) }
        val payload = MeowsicTogetherCodec.encodePlaybackAction(
            action = "change_track",
            trackId = track.id,
            position = positionMs,
            trackInfo = track,
            queue = filteredQueue.take(50),
            replaceQueue = true,
            hostSequence = seq
        )
        sendEnvelope("playback_action", payload)
    }

    fun broadcastTrackChange(
        track: TrackInfo,
        queue: List<TrackInfo> = emptyList(),
        positionMs: Long = 0L
    ) = broadcastChangeTrack(track, queue, positionMs)

    fun broadcastUpdateTrack(track: TrackInfo) {
        if (!canControlPlayback()) return
        if (isControlCommandTrack(track) || isControlCommandId(track.id)) return
        val seq = hostSequence.incrementAndGet()
        val payload = MeowsicTogetherCodec.encodePlaybackAction(
            action = "update_track",
            trackId = track.id,
            trackInfo = track,
            hostSequence = seq
        )
        sendEnvelope("playback_action", payload)
    }

    fun broadcastSetVolume(volume: Float) {
        if (!canControlPlayback()) return
        val seq = hostSequence.incrementAndGet()
        val payload = MeowsicTogetherCodec.encodePlaybackAction(
            action = "set_volume",
            volume = volume,
            hostSequence = seq
        )
        sendEnvelope("playback_action", payload)
    }

    fun sendBufferReady(trackId: String, trackRevision: Long = latestTrackRevision) {
        val payload = MeowsicTogetherCodec.encodeBufferReady(trackId, trackRevision)
        sendEnvelope("buffer_ready", payload)
    }

    // =======================================================================
    // Preferences Updates
    // =======================================================================

    fun updateDisplayName(name: String) {
        val clean = name.trim()
        // Persist only non-blank names (e.g., when creating/joining a room); never inject a fallback default during editing.
        if (clean.isNotBlank()) {
            prefs?.edit()?.putString(KEY_DISPLAY_NAME, clean)?.apply()
        }
        _state.update { it.copy(myDisplayName = clean) }
    }

    fun updateCustomServerUrl(url: String) {
        val clean = url.trim()
        if (clean.isBlank()) {
            prefs?.edit()?.remove(KEY_CUSTOM_SERVER)?.apply()
            _state.update { it.copy(customServerUrl = "") }
            return
        }
        val validated = SecurityValidators.validatePublicWssUrl(clean)
        if (validated != null) {
            prefs?.edit()?.putString(KEY_CUSTOM_SERVER, validated)?.apply()
            _state.update { it.copy(customServerUrl = validated) }
        } else {
            // Do not persist unvalidated/unsafe URLs; connect() enforces strict wss:// + SSRF validation
            prefs?.edit()?.remove(KEY_CUSTOM_SERVER)?.apply()
            _state.update { it.copy(customServerUrl = clean) }
        }
    }

    fun updateAutoApprove(autoApprove: Boolean) {
        prefs?.edit()?.putBoolean(KEY_AUTO_APPROVE, autoApprove)?.apply()
        _state.update { it.copy(autoApproveJoins = autoApprove) }
    }

    fun updateAllowParticipantControl(allow: Boolean) {
        prefs?.edit()?.putBoolean(KEY_PARTICIPANT_CONTROL, allow)?.apply()
        _state.update { it.copy(allowParticipantControl = allow) }
    }

    fun updateFollowHostVolume(follow: Boolean) {
        prefs?.edit()?.putBoolean(KEY_FOLLOW_VOLUME, follow)?.apply()
        _state.update { it.copy(followHostVolume = follow) }
    }
}
