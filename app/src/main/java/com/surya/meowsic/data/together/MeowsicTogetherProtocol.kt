package com.surya.meowsic.data.together

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Meowsic Play Together / Listen Together Protocol:
 * High-performance pure-Kotlin Protobuf v3 wire codec matching open metroserver wire format.
 * Zero external dependencies.
 */

// ---------------------------------------------------------------------------
// Wire Models
// ---------------------------------------------------------------------------

data class ProtoEnvelope(
    val type: String,
    val payload: ByteArray,
    val compressed: Boolean = false,
    val requestId: Long = 0L
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as ProtoEnvelope
        if (type != other.type) return false
        if (!payload.contentEquals(other.payload)) return false
        if (compressed != other.compressed) return false
        if (requestId != other.requestId) return false
        return true
    }

    override fun hashCode(): Int {
        var result = type.hashCode()
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + compressed.hashCode()
        result = 31 * result + requestId.hashCode()
        return result
    }
}

data class TrackInfo(
    val id: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val duration: Long = 0L,
    val thumbnail: String = "",
    val suggestedBy: String = ""
)

data class UserInfo(
    val userId: String = "",
    val username: String = "",
    val isHost: Boolean = false,
    val isConnected: Boolean = true
)

data class RoomState(
    val roomCode: String = "",
    val hostId: String = "",
    val users: List<UserInfo> = emptyList(),
    val currentTrack: TrackInfo? = null,
    val isPlaying: Boolean = false,
    val position: Long = 0L,
    val lastUpdate: Long = 0L,
    val volume: Float = 1.0f,
    val queue: List<TrackInfo> = emptyList(),
    val revision: Long = 0L
)

// Payloads: Client -> Server
data class ClientCapabilitiesPayload(
    val supportsProtobuf: Boolean = true,
    val supportsCompression: Boolean = true,
    val clientVersion: String = "Meowsic/1.0",
    val features: List<String> = listOf("drift_report", "request_id", "suggestion_ack")
)

data class CreateRoomPayload(val username: String)
data class JoinRoomPayload(val roomCode: String, val username: String)
data class PlaybackActionPayload(
    val action: String = "",
    val trackId: String = "",
    val position: Long = 0L,
    val trackInfo: TrackInfo? = null,
    val insertNext: Boolean = false,
    val queue: List<TrackInfo> = emptyList(),
    val queueTitle: String = "",
    val volume: Float = 1.0f,
    val serverTime: Long = 0L,
    val revision: Long = 0L,
    val capturedAtServerTime: Long = 0L,
    val replaceQueue: Boolean = false,
    val originUserId: String = "",
    val hostSequence: Long = 0L
)

data class BufferReadyPayload(val trackId: String = "", val trackRevision: Long = 0L)
data class BufferWaitPayload(val trackId: String = "", val waitingFor: List<String> = emptyList())
data class BufferCompletePayload(val trackId: String = "")

// Participant Control & Song Suggestions Payloads
data class SuggestTrackPayload(val track: TrackInfo = TrackInfo())
data class ApproveSuggestionPayload(val suggestionId: String = "")
data class RejectSuggestionPayload(val suggestionId: String = "", val reason: String = "")
data class TransferHostPayload(val newHostId: String = "")

data class SuggestionReceivedPayload(
    val suggestionId: String = "",
    val fromUserId: String = "",
    val fromUsername: String = "",
    val trackInfo: TrackInfo? = null
)

data class SuggestionSubmittedPayload(
    val suggestionId: String = "",
    val trackInfo: TrackInfo? = null
)

data class SuggestionApprovedPayload(
    val suggestionId: String = "",
    val trackInfo: TrackInfo? = null
)

data class SuggestionRejectedPayload(
    val suggestionId: String = "",
    val reason: String = ""
)

// Payloads: Server -> Client
data class RoomCreatedPayload(val roomCode: String = "", val userId: String = "", val sessionToken: String = "")
data class JoinRequestPayload(val userId: String = "", val username: String = "")
data class JoinApprovedPayload(val roomCode: String = "", val userId: String = "", val sessionToken: String = "", val roomState: RoomState? = null)
data class JoinRejectedPayload(val reason: String = "")
data class UserJoinedPayload(val userId: String = "", val username: String = "")
data class UserLeftPayload(val userId: String = "", val username: String = "")
data class SyncStatePayload(
    val currentTrack: TrackInfo? = null,
    val isPlaying: Boolean = false,
    val position: Long = 0L,
    val lastUpdate: Long = 0L,
    val queue: List<TrackInfo> = emptyList(),
    val volume: Float = 1.0f,
    val revision: Long = 0L
)
data class PongPayload(val clientTime: Long = 0L, val serverTime: Long = 0L)
data class HostChangedPayload(val newHostId: String = "", val newHostName: String = "")
data class KickedPayload(val reason: String = "")
data class ErrorPayload(val code: Int = 0, val message: String = "")

// ---------------------------------------------------------------------------
// Observable UI State
// ---------------------------------------------------------------------------

sealed interface TogetherConnectionState {
    data object Disconnected : TogetherConnectionState
    data object Connecting : TogetherConnectionState
    data class Connected(val latencyMs: Long = 0L) : TogetherConnectionState
    data class Error(val message: String) : TogetherConnectionState
}

data class TogetherUiState(
    val connectionState: TogetherConnectionState = TogetherConnectionState.Disconnected,
    val inRoom: Boolean = false,
    val isHost: Boolean = false,
    val roomCode: String = "",
    val myUserId: String = "",
    val myDisplayName: String = "",
    val users: List<UserInfo> = emptyList(),
    val pendingJoinRequests: List<JoinRequestPayload> = emptyList(),
    val pendingSuggestions: List<SuggestionReceivedPayload> = emptyList(),
    val currentTrack: TrackInfo? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val statusMessage: String? = null,
    val latencyMs: Long = 0L,
    val customServerUrl: String = "",
    val autoApproveJoins: Boolean = true,
    val allowParticipantControl: Boolean = false,
    val followHostVolume: Boolean = true,
    val blockedUsers: Set<String> = emptySet(),
    val bufferingUsers: List<String> = emptyList(),
    val serverClockOffsetMs: Long = 0L
)

// ---------------------------------------------------------------------------
// Pure-Kotlin Protobuf Wire Codec
// ---------------------------------------------------------------------------

object MeowsicTogetherCodec {

    private const val WIRE_VARINT = 0
    private const val WIRE_FIXED64 = 1
    private const val WIRE_LENGTH_DELIMITED = 2
    private const val WIRE_FIXED32 = 5

    fun decompressGzip(data: ByteArray): ByteArray {
        if (data.isEmpty()) return data
        return try {
            ByteArrayInputStream(data).use { bais ->
                GZIPInputStream(bais).use { gzis ->
                    gzis.readBytes()
                }
            }
        } catch (_: Exception) {
            data
        }
    }

    class ProtoWriter {
        private val stream = ByteArrayOutputStream()

        private fun writeVarint(value: Long) {
            var v = value
            while ((v and 0x7FL.inv()) != 0L) {
                stream.write(((v and 0x7FL) or 0x80L).toInt())
                v = v ushr 7
            }
            stream.write((v and 0x7FL).toInt())
        }

        fun writeTag(fieldNumber: Int, wireType: Int) {
            writeVarint(((fieldNumber shl 3) or wireType).toLong())
        }

        fun writeInt32(fieldNumber: Int, value: Int) {
            if (value != 0) {
                writeTag(fieldNumber, WIRE_VARINT)
                writeVarint(value.toLong())
            }
        }

        fun writeInt64(fieldNumber: Int, value: Long) {
            if (value != 0L) {
                writeTag(fieldNumber, WIRE_VARINT)
                writeVarint(value)
            }
        }

        fun writeBool(fieldNumber: Int, value: Boolean) {
            if (value) {
                writeTag(fieldNumber, WIRE_VARINT)
                writeVarint(1L)
            }
        }

        fun writeFloat(fieldNumber: Int, value: Float) {
            if (value != 0.0f) {
                writeTag(fieldNumber, WIRE_FIXED32)
                val bits = java.lang.Float.floatToIntBits(value)
                stream.write(bits and 0xFF)
                stream.write((bits shr 8) and 0xFF)
                stream.write((bits shr 16) and 0xFF)
                stream.write((bits shr 24) and 0xFF)
            }
        }

        fun writeString(fieldNumber: Int, value: String) {
            if (value.isNotEmpty()) {
                val bytes = value.toByteArray(StandardCharsets.UTF_8)
                writeTag(fieldNumber, WIRE_LENGTH_DELIMITED)
                writeVarint(bytes.size.toLong())
                stream.write(bytes)
            }
        }

        fun writeBytes(fieldNumber: Int, value: ByteArray) {
            if (value.isNotEmpty()) {
                writeTag(fieldNumber, WIRE_LENGTH_DELIMITED)
                writeVarint(value.size.toLong())
                stream.write(value)
            }
        }

        fun toByteArray(): ByteArray = stream.toByteArray()
    }

    data class ProtoTag(val fieldNumber: Int, val wireType: Int)

    class ProtoReader(private val bytes: ByteArray) {
        var pos = 0
            private set

        fun hasNext(): Boolean = pos < bytes.size

        fun readTag(): ProtoTag? {
            if (!hasNext()) return null
            val tag = readVarint()
            val fieldNumber = (tag ushr 3).toInt()
            val wireType = (tag and 0x07L).toInt()
            if (fieldNumber == 0 && wireType == 0) return null
            return ProtoTag(fieldNumber, wireType)
        }

        fun readVarint(): Long {
            var result = 0L
            var shift = 0
            while (pos < bytes.size && shift < 64) {
                val b = bytes[pos++].toInt() and 0xFF
                result = result or ((b and 0x7F).toLong() shl shift)
                if ((b and 0x80) == 0) {
                    return result
                }
                shift += 7
            }
            return result
        }

        fun readInt32(): Int = readVarint().toInt()
        fun readInt64(): Long = readVarint()
        fun readBool(): Boolean = readVarint() != 0L

        fun readFloat(): Float {
            if (pos + 4 > bytes.size) return 0f
            val bits = (bytes[pos].toInt() and 0xFF) or
                    ((bytes[pos + 1].toInt() and 0xFF) shl 8) or
                    ((bytes[pos + 2].toInt() and 0xFF) shl 16) or
                    ((bytes[pos + 3].toInt() and 0xFF) shl 24)
            pos += 4
            return java.lang.Float.intBitsToFloat(bits)
        }

        fun readDouble(): Double {
            if (pos + 8 > bytes.size) return 0.0
            var bits = 0L
            for (i in 0 until 8) {
                bits = bits or ((bytes[pos + i].toLong() and 0xFFL) shl (i * 8))
            }
            pos += 8
            return java.lang.Double.longBitsToDouble(bits)
        }

        fun readFloatValue(wireType: Int): Float {
            return when (wireType) {
                WIRE_FIXED32 -> readFloat()
                WIRE_FIXED64 -> readDouble().toFloat()
                WIRE_VARINT -> readVarint().toFloat()
                else -> {
                    skipField(wireType)
                    1.0f
                }
            }
        }

        fun readBytes(): ByteArray {
            val length = readVarint().toInt()
            if (length <= 0) return ByteArray(0)
            val available = (bytes.size - pos).coerceAtLeast(0)
            val toRead = length.coerceAtMost(available)
            val result = bytes.copyOfRange(pos, pos + toRead)
            pos += toRead
            return result
        }

        fun readString(): String {
            val raw = readBytes()
            return String(raw, StandardCharsets.UTF_8)
        }

        fun skipField(wireType: Int) {
            when (wireType) {
                WIRE_VARINT -> readVarint()
                WIRE_FIXED64 -> pos = (pos + 8).coerceAtMost(bytes.size)
                WIRE_LENGTH_DELIMITED -> {
                    val len = readVarint().toInt()
                    pos = (pos + len).coerceAtMost(bytes.size)
                }
                WIRE_FIXED32 -> pos = (pos + 4).coerceAtMost(bytes.size)
                else -> {}
            }
        }
    }

    // =======================================================================
    // Envelope Encoders & Decoders
    // =======================================================================

    fun encodeEnvelope(
        type: String,
        payload: ByteArray,
        compressed: Boolean = false,
        requestId: Long = 0L
    ): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, type)
        writer.writeBytes(2, payload)
        if (compressed) writer.writeBool(3, true)
        if (requestId != 0L) writer.writeInt64(4, requestId)
        return writer.toByteArray()
    }

    fun decodeEnvelope(bytes: ByteArray): ProtoEnvelope {
        val reader = ProtoReader(bytes)
        var type = ""
        var payload = ByteArray(0)
        var compressed = false
        var requestId = 0L

        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> type = reader.readString()
                2 -> payload = reader.readBytes()
                3 -> compressed = reader.readBool()
                4 -> requestId = reader.readInt64()
                else -> reader.skipField(tag.wireType)
            }
        }
        return ProtoEnvelope(type, payload, compressed, requestId)
    }

    // =======================================================================
    // TrackInfo & UserInfo Encoders & Decoders
    // =======================================================================

    fun encodeTrackInfo(track: TrackInfo): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, track.id)
        writer.writeString(2, track.title)
        writer.writeString(3, track.artist)
        writer.writeString(4, track.album)
        writer.writeInt64(5, track.duration)
        writer.writeString(6, track.thumbnail)
        writer.writeString(7, track.suggestedBy)
        return writer.toByteArray()
    }

    fun decodeTrackInfo(bytes: ByteArray): TrackInfo {
        val reader = ProtoReader(bytes)
        var id = ""
        var title = ""
        var artist = ""
        var album = ""
        var duration = 0L
        var thumbnail = ""
        var suggestedBy = ""

        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> id = reader.readString()
                2 -> title = reader.readString()
                3 -> artist = reader.readString()
                4 -> album = reader.readString()
                5 -> duration = reader.readInt64()
                6 -> thumbnail = reader.readString()
                7 -> suggestedBy = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return TrackInfo(id, title, artist, album, duration, thumbnail, suggestedBy)
    }

    fun decodeUserInfo(bytes: ByteArray): UserInfo {
        val reader = ProtoReader(bytes)
        var userId = ""
        var username = ""
        var isHost = false
        var isConnected = true

        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> userId = reader.readString()
                2 -> username = reader.readString()
                3 -> isHost = reader.readBool()
                4 -> isConnected = reader.readBool()
                else -> reader.skipField(tag.wireType)
            }
        }
        return UserInfo(userId, username, isHost, isConnected)
    }

    // =======================================================================
    // RoomState Decoder
    // =======================================================================

    fun decodeRoomState(bytes: ByteArray): RoomState {
        val reader = ProtoReader(bytes)
        var roomCode = ""
        var hostId = ""
        val users = mutableListOf<UserInfo>()
        var currentTrack: TrackInfo? = null
        var isPlaying = false
        var position = 0L
        var lastUpdate = 0L
        var volume = 1.0f
        val queue = mutableListOf<TrackInfo>()
        var revision = 0L

        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> roomCode = reader.readString()
                2 -> hostId = reader.readString()
                3 -> users.add(decodeUserInfo(reader.readBytes()))
                4 -> currentTrack = decodeTrackInfo(reader.readBytes())
                5 -> isPlaying = reader.readBool()
                6 -> position = reader.readInt64()
                7 -> lastUpdate = reader.readInt64()
                8 -> volume = reader.readFloatValue(tag.wireType)
                9 -> queue.add(decodeTrackInfo(reader.readBytes()))
                10 -> revision = reader.readInt64()
                else -> reader.skipField(tag.wireType)
            }
        }
        return RoomState(
            roomCode = roomCode,
            hostId = hostId,
            users = users,
            currentTrack = currentTrack,
            isPlaying = isPlaying,
            position = position,
            lastUpdate = lastUpdate,
            volume = volume,
            queue = queue,
            revision = revision
        )
    }

    // =======================================================================
    // Outgoing Encoders
    // =======================================================================

    fun encodeClientCapabilities(
        supportsProtobuf: Boolean = true,
        supportsCompression: Boolean = true,
        clientVersion: String = "Meowsic/1.0",
        features: List<String> = listOf("drift_report", "request_id", "suggestion_ack")
    ): ByteArray {
        val writer = ProtoWriter()
        writer.writeBool(1, supportsProtobuf)
        writer.writeBool(2, supportsCompression)
        writer.writeString(3, clientVersion)
        for (feat in features) {
            writer.writeString(4, feat)
        }
        return writer.toByteArray()
    }

    fun encodeCreateRoom(username: String): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, username)
        return writer.toByteArray()
    }

    fun encodeJoinRoom(roomCode: String, username: String): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, roomCode)
        writer.writeString(2, username)
        return writer.toByteArray()
    }

    fun encodeLeaveRoom(): ByteArray = ByteArray(0)

    fun encodeApproveJoin(userId: String): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, userId)
        return writer.toByteArray()
    }

    fun encodeRejectJoin(userId: String, reason: String = "Rejected by host"): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, userId)
        writer.writeString(2, reason)
        return writer.toByteArray()
    }

    fun encodeKickUser(userId: String, reason: String = "Removed by host"): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, userId)
        writer.writeString(2, reason)
        return writer.toByteArray()
    }

    fun encodePlaybackAction(
        action: String,
        trackId: String = "",
        position: Long = 0L,
        trackInfo: TrackInfo? = null,
        insertNext: Boolean = false,
        queue: List<TrackInfo> = emptyList(),
        queueTitle: String = "",
        volume: Float = 1.0f,
        serverTime: Long = 0L,
        revision: Long = 0L,
        capturedAtServerTime: Long = 0L,
        replaceQueue: Boolean = false,
        originUserId: String = "",
        hostSequence: Long = 0L
    ): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, action)
        if (trackId.isNotEmpty()) writer.writeString(2, trackId)
        if (position != 0L) writer.writeInt64(3, position)
        if (trackInfo != null) writer.writeBytes(4, encodeTrackInfo(trackInfo))
        if (insertNext) writer.writeBool(5, true)
        for (qTrack in queue) {
            writer.writeBytes(6, encodeTrackInfo(qTrack))
        }
        if (queueTitle.isNotEmpty()) writer.writeString(7, queueTitle)
        if (volume != 1.0f) writer.writeFloat(8, volume)
        if (serverTime != 0L) writer.writeInt64(9, serverTime)
        if (revision != 0L) writer.writeInt64(10, revision)
        if (capturedAtServerTime != 0L) writer.writeInt64(11, capturedAtServerTime)
        if (replaceQueue) writer.writeBool(12, true)
        if (originUserId.isNotEmpty()) writer.writeString(13, originUserId)
        if (hostSequence != 0L) writer.writeInt64(14, hostSequence)
        return writer.toByteArray()
    }

    fun encodeBufferReady(trackId: String, trackRevision: Long = 0L): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, trackId)
        if (trackRevision != 0L) writer.writeInt64(2, trackRevision)
        return writer.toByteArray()
    }

    fun encodePing(clientTime: Long, sequence: Long = 0L): ByteArray {
        val writer = ProtoWriter()
        writer.writeInt64(1, clientTime)
        writer.writeInt64(2, sequence)
        return writer.toByteArray()
    }

    fun encodeSuggestTrack(track: TrackInfo): ByteArray {
        val writer = ProtoWriter()
        writer.writeBytes(1, encodeTrackInfo(track))
        return writer.toByteArray()
    }

    fun encodeApproveSuggestion(suggestionId: String): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, suggestionId)
        return writer.toByteArray()
    }

    fun encodeRejectSuggestion(suggestionId: String, reason: String = "Rejected by host"): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, suggestionId)
        if (reason.isNotEmpty()) writer.writeString(2, reason)
        return writer.toByteArray()
    }

    fun encodeTransferHost(newHostId: String): ByteArray {
        val writer = ProtoWriter()
        writer.writeString(1, newHostId)
        return writer.toByteArray()
    }

    // =======================================================================
    // Incoming Decoders
    // =======================================================================

    fun decodeRoomCreated(bytes: ByteArray): RoomCreatedPayload {
        val reader = ProtoReader(bytes)
        var roomCode = ""
        var userId = ""
        var sessionToken = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> roomCode = reader.readString()
                2 -> userId = reader.readString()
                3 -> sessionToken = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return RoomCreatedPayload(roomCode, userId, sessionToken)
    }

    fun decodeJoinRequest(bytes: ByteArray): JoinRequestPayload {
        val reader = ProtoReader(bytes)
        var userId = ""
        var username = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> userId = reader.readString()
                2 -> username = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return JoinRequestPayload(userId, username)
    }

    fun decodeJoinApproved(bytes: ByteArray): JoinApprovedPayload {
        val reader = ProtoReader(bytes)
        var roomCode = ""
        var userId = ""
        var sessionToken = ""
        var roomState: RoomState? = null

        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> roomCode = reader.readString()
                2 -> userId = reader.readString()
                3 -> sessionToken = reader.readString()
                4 -> roomState = decodeRoomState(reader.readBytes())
                else -> reader.skipField(tag.wireType)
            }
        }
        return JoinApprovedPayload(roomCode, userId, sessionToken, roomState)
    }

    fun decodeJoinRejected(bytes: ByteArray): JoinRejectedPayload {
        val reader = ProtoReader(bytes)
        var reason = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> reason = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return JoinRejectedPayload(reason)
    }

    fun decodeUserJoined(bytes: ByteArray): UserJoinedPayload {
        val reader = ProtoReader(bytes)
        var userId = ""
        var username = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> userId = reader.readString()
                2 -> username = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return UserJoinedPayload(userId, username)
    }

    fun decodeUserLeft(bytes: ByteArray): UserLeftPayload {
        val reader = ProtoReader(bytes)
        var userId = ""
        var username = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> userId = reader.readString()
                2 -> username = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return UserLeftPayload(userId, username)
    }

    fun decodePlaybackAction(bytes: ByteArray): PlaybackActionPayload {
        val reader = ProtoReader(bytes)
        var action = ""
        var trackId = ""
        var position = 0L
        var trackInfo: TrackInfo? = null
        var insertNext = false
        val queue = mutableListOf<TrackInfo>()
        var queueTitle = ""
        var volume = 1.0f
        var serverTime = 0L
        var revision = 0L
        var capturedAtServerTime = 0L
        var replaceQueue = false
        var originUserId = ""
        var hostSequence = 0L

        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> action = reader.readString()
                2 -> trackId = reader.readString()
                3 -> position = reader.readInt64()
                4 -> trackInfo = decodeTrackInfo(reader.readBytes())
                5 -> insertNext = reader.readBool()
                6 -> queue.add(decodeTrackInfo(reader.readBytes()))
                7 -> queueTitle = reader.readString()
                8 -> volume = reader.readFloatValue(tag.wireType)
                9 -> serverTime = reader.readInt64()
                10 -> revision = reader.readInt64()
                11 -> capturedAtServerTime = reader.readInt64()
                12 -> replaceQueue = reader.readBool()
                13 -> originUserId = reader.readString()
                14 -> hostSequence = reader.readInt64()
                else -> reader.skipField(tag.wireType)
            }
        }
        return PlaybackActionPayload(
            action = action,
            trackId = trackId,
            position = position,
            trackInfo = trackInfo,
            insertNext = insertNext,
            queue = queue,
            queueTitle = queueTitle,
            volume = volume,
            serverTime = serverTime,
            revision = revision,
            capturedAtServerTime = capturedAtServerTime,
            replaceQueue = replaceQueue,
            originUserId = originUserId,
            hostSequence = hostSequence
        )
    }

    fun decodeBufferWait(bytes: ByteArray): BufferWaitPayload {
        val reader = ProtoReader(bytes)
        var trackId = ""
        val waitingFor = mutableListOf<String>()
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> trackId = reader.readString()
                2 -> waitingFor.add(reader.readString())
                else -> reader.skipField(tag.wireType)
            }
        }
        return BufferWaitPayload(trackId, waitingFor)
    }

    fun decodeBufferComplete(bytes: ByteArray): BufferCompletePayload {
        val reader = ProtoReader(bytes)
        var trackId = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> trackId = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return BufferCompletePayload(trackId)
    }

    fun decodeSuggestTrack(bytes: ByteArray): SuggestTrackPayload {
        val reader = ProtoReader(bytes)
        var track = TrackInfo()
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> track = decodeTrackInfo(reader.readBytes())
                else -> reader.skipField(tag.wireType)
            }
        }
        return SuggestTrackPayload(track)
    }

    fun decodeApproveSuggestion(bytes: ByteArray): ApproveSuggestionPayload {
        val reader = ProtoReader(bytes)
        var suggestionId = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> suggestionId = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return ApproveSuggestionPayload(suggestionId)
    }

    fun decodeRejectSuggestion(bytes: ByteArray): RejectSuggestionPayload {
        val reader = ProtoReader(bytes)
        var suggestionId = ""
        var reason = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> suggestionId = reader.readString()
                2 -> reason = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return RejectSuggestionPayload(suggestionId, reason)
    }

    fun decodeTransferHost(bytes: ByteArray): TransferHostPayload {
        val reader = ProtoReader(bytes)
        var newHostId = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> newHostId = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return TransferHostPayload(newHostId)
    }

    fun decodeSuggestionReceived(bytes: ByteArray): SuggestionReceivedPayload {
        val reader = ProtoReader(bytes)
        var suggestionId = ""
        var fromUserId = ""
        var fromUsername = ""
        var trackInfo: TrackInfo? = null
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> suggestionId = reader.readString()
                2 -> fromUserId = reader.readString()
                3 -> fromUsername = reader.readString()
                4 -> trackInfo = decodeTrackInfo(reader.readBytes())
                else -> reader.skipField(tag.wireType)
            }
        }
        return SuggestionReceivedPayload(suggestionId, fromUserId, fromUsername, trackInfo)
    }

    fun decodeSuggestionSubmitted(bytes: ByteArray): SuggestionSubmittedPayload {
        val reader = ProtoReader(bytes)
        var suggestionId = ""
        var trackInfo: TrackInfo? = null
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> suggestionId = reader.readString()
                2 -> trackInfo = decodeTrackInfo(reader.readBytes())
                else -> reader.skipField(tag.wireType)
            }
        }
        return SuggestionSubmittedPayload(suggestionId, trackInfo)
    }

    fun decodeSuggestionApproved(bytes: ByteArray): SuggestionApprovedPayload {
        val reader = ProtoReader(bytes)
        var suggestionId = ""
        var trackInfo: TrackInfo? = null
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> suggestionId = reader.readString()
                2 -> trackInfo = decodeTrackInfo(reader.readBytes())
                else -> reader.skipField(tag.wireType)
            }
        }
        return SuggestionApprovedPayload(suggestionId, trackInfo)
    }

    fun decodeSuggestionRejected(bytes: ByteArray): SuggestionRejectedPayload {
        val reader = ProtoReader(bytes)
        var suggestionId = ""
        var reason = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> suggestionId = reader.readString()
                2 -> reason = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return SuggestionRejectedPayload(suggestionId, reason)
    }

    fun decodeSyncState(bytes: ByteArray): SyncStatePayload {
        val reader = ProtoReader(bytes)
        var currentTrack: TrackInfo? = null
        var isPlaying = false
        var position = 0L
        var lastUpdate = 0L
        val queue = mutableListOf<TrackInfo>()
        var volume = 1.0f
        var revision = 0L

        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> currentTrack = decodeTrackInfo(reader.readBytes())
                2 -> isPlaying = reader.readBool()
                3 -> position = reader.readInt64()
                4 -> lastUpdate = reader.readInt64()
                5 -> queue.add(decodeTrackInfo(reader.readBytes()))
                6 -> volume = reader.readFloatValue(tag.wireType)
                7 -> revision = reader.readInt64()
                else -> reader.skipField(tag.wireType)
            }
        }
        return SyncStatePayload(currentTrack, isPlaying, position, lastUpdate, queue, volume, revision)
    }

    fun decodePong(bytes: ByteArray): PongPayload {
        val reader = ProtoReader(bytes)
        var clientTime = 0L
        var serverTime = 0L
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> clientTime = reader.readInt64()
                2 -> serverTime = reader.readInt64()
                else -> reader.skipField(tag.wireType)
            }
        }
        return PongPayload(clientTime, serverTime)
    }

    fun decodeHostChanged(bytes: ByteArray): HostChangedPayload {
        val reader = ProtoReader(bytes)
        var newHostId = ""
        var newHostName = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> newHostId = reader.readString()
                2 -> newHostName = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return HostChangedPayload(newHostId, newHostName)
    }

    fun decodeKicked(bytes: ByteArray): KickedPayload {
        val reader = ProtoReader(bytes)
        var reason = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> reason = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return KickedPayload(reason)
    }

    fun decodeError(bytes: ByteArray): ErrorPayload {
        val reader = ProtoReader(bytes)
        var code = 0
        var message = ""
        while (reader.hasNext()) {
            val tag = reader.readTag() ?: break
            when (tag.fieldNumber) {
                1 -> code = reader.readInt32()
                2 -> message = reader.readString()
                else -> reader.skipField(tag.wireType)
            }
        }
        return ErrorPayload(code, message)
    }
}
