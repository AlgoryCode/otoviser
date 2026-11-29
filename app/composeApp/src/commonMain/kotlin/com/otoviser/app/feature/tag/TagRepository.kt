package com.otoviser.app.feature.tag

import com.otoviser.app.core.network.jsonBody
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.accept
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.http.ContentType

/** Araç QR'ı API: the owner's QR settings and the messages scanners send. */
class TagRepository(private val client: HttpClient) {

    suspend fun settings(vehicleId: Long): TagSettingsDto = client.get("$VEHICLES/$vehicleId").body()

    suspend fun updateSettings(vehicleId: Long, body: TagSettingsBody): TagSettingsDto =
        client.put("$VEHICLES/$vehicleId") { jsonBody(body) }.body()

    suspend fun setAvailability(vehicleId: Long, body: AvailabilityBody): TagSettingsDto =
        client.put("$VEHICLES/$vehicleId/availability") { jsonBody(body) }.body()

    /** A new code: the printed sticker stops working at once. */
    suspend fun rotate(vehicleId: Long): TagSettingsDto = client.post("$VEHICLES/$vehicleId/qr-code/rotate").body()

    suspend fun labelPdf(vehicleId: Long, size: LabelSize, theme: LabelTheme, showPlate: Boolean): ByteArray =
        client.get("$VEHICLES/$vehicleId/qr-code/label") {
            parameter("size", size.name)
            parameter("theme", theme.name)
            parameter("showPlate", showPlate)
            accept(ContentType.Application.Pdf)
        }.body()

    suspend fun scans(vehicleId: Long): List<ScanEventDto> = client.get("$VEHICLES/$vehicleId/scans").body()

    suspend fun inbox(page: Int, filter: TagInboxFilter): TagMessagePage = client.get(MESSAGES) {
        parameter("page", page)
        parameter("size", PAGE_SIZE)
        parameter("archived", filter.archived)
        parameter("unread", filter.unreadOnly)
        filter.vehicleId?.let { parameter("vehicleId", it) }
    }.body()

    suspend fun get(messageId: Long): TagMessageDto = client.get("$MESSAGES/$messageId").body()

    suspend fun unreadCount(): Long = client.get("$MESSAGES/unread-count").body<TagUnreadCount>().count

    suspend fun markAsRead(messageId: Long): TagMessageDto = client.patch("$MESSAGES/$messageId/read").body()

    suspend fun setArchived(messageId: Long, archived: Boolean): TagMessageDto =
        client.patch("$MESSAGES/$messageId/archive") { jsonBody(TagArchiveBody(archived)) }.body()

    suspend fun delete(messageId: Long) {
        client.delete("$MESSAGES/$messageId")
    }

    suspend fun reply(messageId: Long, content: String): TagMessageDto =
        client.post("$MESSAGES/$messageId/replies") { jsonBody(TagReplyBody(content)) }.body()

    suspend fun photo(messageId: Long): ByteArray = client.get("$MESSAGES/$messageId/photo") {
        accept(ContentType.Image.Any)
    }.body()

    /** Blocks the sender's number; later messages from it are dropped without the sender knowing. */
    suspend fun block(messageId: Long) {
        client.post(BLOCKED) { jsonBody(BlockPhoneBody(messageId)) }
    }

    private companion object {
        const val VEHICLES = "api/v1/tag/vehicles"
        const val MESSAGES = "api/v1/tag/messages"
        const val BLOCKED = "api/v1/tag/blocked-phones"
        const val PAGE_SIZE = 30
    }
}
