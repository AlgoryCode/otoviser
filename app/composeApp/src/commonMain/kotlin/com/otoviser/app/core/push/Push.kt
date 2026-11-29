package com.otoviser.app.core.push

import com.otoviser.app.core.network.jsonBody
import com.otoviser.app.core.network.safeCall
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.put
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/** The phone's push address; each platform supplies its own. */
interface PushTokens {
    /** `ANDROID` or `IOS`, as the backend expects. */
    val platform: String

    /** `null` when push is not available on this device or build. */
    suspend fun current(): String?
}

/** Used where push is not wired up yet (iOS until an APNs key is added). */
object NoPushTokens : PushTokens {
    override val platform = "NONE"
    override suspend fun current(): String? = null
}

@Serializable
private data class DeviceBody(val token: String, val platform: String)

/** Tells the backend which phone to push to; failures are ignored, the in-app list still has everything. */
class PushRegistrar(private val client: HttpClient, private val tokens: PushTokens) {

    suspend fun register(token: String? = null) {
        val value = token ?: tokens.current() ?: return
        safeCall { client.put("$PATH/devices") { jsonBody(DeviceBody(value, tokens.platform)) } }
    }

    /** Before sign-out, so this phone stops getting the account's notifications. */
    suspend fun unregister() {
        val value = tokens.current() ?: return
        safeCall { client.post("$PATH/devices/remove") { jsonBody(DeviceBody(value, tokens.platform)) } }
    }

    private companion object {
        const val PATH = "api/v1/inbox"
    }
}

/** A booking or campaign a tapped notification asked to open; the navigation host consumes it. */
object PushRoutes {
    private val pending = MutableStateFlow<Long?>(null)
    val bookingToOpen: StateFlow<Long?> = pending.asStateFlow()
    private val pendingCampaign = MutableStateFlow<Long?>(null)
    val campaignToOpen: StateFlow<Long?> = pendingCampaign.asStateFlow()

    fun open(bookingId: Long) {
        pending.value = bookingId
    }

    fun openCampaign(campaignId: Long) {
        pendingCampaign.value = campaignId
    }

    private val pendingTag = MutableStateFlow<Long?>(null)
    /** A QR scanner's conversation (Araç QR'ı). */
    val tagToOpen: StateFlow<Long?> = pendingTag.asStateFlow()

    fun openTag(tagMessageId: Long) {
        pendingTag.value = tagMessageId
    }

    fun consumed() {
        pending.value = null
        pendingCampaign.value = null
        pendingTag.value = null
    }
}
