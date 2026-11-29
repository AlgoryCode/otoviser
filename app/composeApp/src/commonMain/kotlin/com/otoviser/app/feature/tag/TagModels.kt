package com.otoviser.app.feature.tag

import kotlinx.serialization.Serializable

/** Araç QR'ı: what a scanner can send from the windshield code's page. */
@Serializable
enum class TagMessageType(val label: String) {
    MESSAGE("Mesaj"),
    CALL_REQUEST("Arama isteği"),
    DAMAGE_REPORT("Hasar bildirimi"),
    VOICE_CALL("Sesli arama"),
}

@Serializable
enum class ReplyAuthor { OWNER, VISITOR }

/** A chat entry after the visitor's first message. */
@Serializable
data class TagReplyDto(val id: Long, val author: ReplyAuthor, val content: String, val createdAt: String)

/** One conversation a scanner started; [replies] is the chat that followed. */
@Serializable
data class TagMessageDto(
    val id: Long,
    val type: TagMessageType,
    val vehicleId: Long,
    val vehiclePlate: String,
    val senderName: String? = null,
    val senderPhone: String? = null,
    val content: String? = null,
    val read: Boolean,
    val archived: Boolean = false,
    val senderBlocked: Boolean = false,
    val hasPhoto: Boolean = false,
    val replies: List<TagReplyDto> = emptyList(),
    /** Last time the visitor's QR page showed the chat. */
    val visitorSeenAt: String? = null,
    /** The car's "okundu bilgisi"; off: no blue ticks either way. */
    val readReceipts: Boolean = true,
    val lastActivityAt: String,
    val createdAt: String,
) {
    /** What the list shows under the sender: the latest line of the chat. */
    val preview: String
        get() = replies.lastOrNull()?.let { (if (it.author == ReplyAuthor.OWNER) "Siz: " else "") + it.content }
            ?: content
            ?: when (type) {
                TagMessageType.CALL_REQUEST -> "Sizi aramanızı istiyor"
                TagMessageType.DAMAGE_REPORT -> "Fotoğraflı hasar bildirimi"
                else -> type.label
            }

    val senderLabel: String get() = senderName ?: "QR ziyaretçisi"
}

@Serializable
data class TagMessagePage(val content: List<TagMessageDto>, val page: Int, val last: Boolean)

@Serializable
data class TagUnreadCount(val count: Long)

@Serializable
data class TagArchiveBody(val archived: Boolean)

@Serializable
data class TagReplyBody(val content: String)

@Serializable
data class BlockPhoneBody(val messageId: Long)

/** The owner's view of a car's QR. */
@Serializable
data class TagSettingsDto(
    val vehicleId: Long,
    val plate: String,
    val description: String? = null,
    val qrLink: String,
    val acceptsCalls: Boolean,
    val showPlate: Boolean,
    val showVehicleInfo: Boolean,
    val showOwnerPhone: Boolean,
    val ownerNote: String? = null,
    val readReceipts: Boolean = true,
    val scanCount: Long,
    val lastScannedAt: String? = null,
    val paused: Boolean,
    val pausedUntil: String? = null,
    /** Not paused right now (a timed pause may have run out). */
    val available: Boolean,
    val unreadMessages: Long = 0,
)

@Serializable
data class TagSettingsBody(
    val acceptsCalls: Boolean,
    val showPlate: Boolean,
    val showVehicleInfo: Boolean,
    val showOwnerPhone: Boolean,
    val ownerNote: String?,
    val readReceipts: Boolean? = null,
)

@Serializable
data class AvailabilityBody(val paused: Boolean, val pausedUntil: String? = null)

@Serializable
data class ScanEventDto(val scannedAt: String, val contacted: Boolean)

/** Printable sticker sizes and colours, as the backend's PDF label offers them. */
enum class LabelSize(val label: String) { LARGE("Büyük · A4'te 4 adet"), SMALL("Küçük · A4'te 9 adet") }

enum class LabelTheme(val label: String) { LIGHT("Açık"), DARK("Koyu") }

@Serializable
enum class LiveEventType { MESSAGE_CREATED, CONVERSATION_UPDATED, REPLY, SEEN, TYPING }

/** Envelope of everything the backend pushes over the owner's socket. */
@Serializable
data class LiveEvent(
    val type: LiveEventType,
    val messageId: Long? = null,
    val message: TagMessageDto? = null,
    val reply: TagReplyDto? = null,
)

@Serializable
data class ClientFrame(val type: LiveEventType, val messageId: Long)

/** Inbox query; `null` fields are not filtered on. */
data class TagInboxFilter(
    val unreadOnly: Boolean = false,
    val archived: Boolean = false,
    val vehicleId: Long? = null,
)
