package com.otoviser.app.feature.tag

import com.otoviser.app.core.session.SessionManager
import com.otoviser.app.feature.auth.Role
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Keeps the owner's socket open while a customer is signed in: new QR conversations, replies and typing arrive
 * here, and the open chat sends its own typing back. Reconnects with backoff when the link drops. [unread] is the
 * badge on the Mesajlar tab's "Araç QR" switch.
 */
class TagRealtime(
    private val client: HttpClient,
    apiBaseUrl: String,
    private val json: Json,
    sessionManager: SessionManager,
    private val repository: TagRepository,
    private val scope: CoroutineScope,
) {
    private val socketUrl = apiBaseUrl.trimEnd('/').replaceFirst("http", "ws") + "/api/v1/ws/tag"
    private var socket: DefaultClientWebSocketSession? = null

    private val _events = MutableSharedFlow<LiveEvent>(extraBufferCapacity = 32)
    /** Every event as it comes; screens pick what they show. */
    val events: SharedFlow<LiveEvent> = _events.asSharedFlow()

    private val _unread = MutableStateFlow(0L)
    val unread: StateFlow<Long> = _unread.asStateFlow()

    init {
        scope.launch {
            sessionManager.session
                .map { session -> session?.takeIf { it.user.role == Role.CUSTOMER }?.accessToken }
                .distinctUntilChanged()
                .collectLatest { token ->
                    if (token == null) {
                        _unread.value = 0
                    } else {
                        refreshUnread()
                        listen()
                    }
                }
        }
    }

    fun refreshUnread() {
        scope.launch { runCatching { repository.unreadCount() }.onSuccess { _unread.value = it } }
    }

    /** Best effort; a lost typing signal does no harm. */
    suspend fun sendTyping(messageId: Long) {
        runCatching { socket?.send(Frame.Text(json.encodeToString(ClientFrame(LiveEventType.TYPING, messageId)))) }
    }

    private suspend fun listen() {
        var backoffMs = INITIAL_BACKOFF_MS
        while (true) {
            try {
                client.webSocket(socketUrl) {
                    socket = this
                    backoffMs = INITIAL_BACKOFF_MS
                    for (frame in incoming) {
                        if (frame is Frame.Text) dispatch(frame.readText())
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // Offline or the backend restarted; try again below.
            } finally {
                socket = null
            }
            delay(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
        }
    }

    private suspend fun dispatch(text: String) {
        val event = try {
            json.decodeFromString<LiveEvent>(text)
        } catch (_: SerializationException) {
            return
        } catch (_: IllegalArgumentException) {
            return
        }
        _events.emit(event)
        if (event.type == LiveEventType.MESSAGE_CREATED || event.type == LiveEventType.CONVERSATION_UPDATED) refreshUnread()
    }

    private companion object {
        const val INITIAL_BACKOFF_MS = 1_000L
        const val MAX_BACKOFF_MS = 30_000L
    }
}
