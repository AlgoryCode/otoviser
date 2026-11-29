package com.otoviser.app.core.session

import com.otoviser.app.feature.auth.Role
import com.otoviser.app.feature.auth.UserDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Session(val accessToken: String, val refreshToken: String, val user: UserDto)

class SessionManager(
    private val storage: SessionStorage,
    private val json: Json,
) {
    private val _session = MutableStateFlow(restore())
    val session: StateFlow<Session?> = _session.asStateFlow()

    /**
     * Why the last session ended without the user signing out ("Oturumunuz kapatıldı…"), shown once on the sign-in
     * screen. Null after a normal sign-out.
     */
    private val _endedMessage = MutableStateFlow<String?>(null)
    val endedMessage: StateFlow<String?> = _endedMessage.asStateFlow()

    val accessToken: String? get() = _session.value?.accessToken
    val refreshToken: String? get() = _session.value?.refreshToken

    fun start(session: Session) {
        _endedMessage.value = null
        storage.write(json.encodeToString(session))
        _session.value = session
    }

    fun updateUser(user: UserDto) {
        _session.value?.let { start(it.copy(user = user)) }
    }

    fun clear() {
        storage.clear()
        _session.value = null
    }

    /** The server ended the session (expired, signed out from another device, password changed…). */
    /** E-mail of the session that ended on its own, so the sign-in form can be pre-filled. */
    var endedEmail: String? = null
        private set

    fun end(message: String) {
        val ended = _session.value ?: return
        endedEmail = ended.user.email
        clear()
        _endedMessage.value = message
    }

    fun consumeEndedMessage() {
        _endedMessage.value = null
    }

    /** A stored workshop session (ADMIN/STAFF) is not an OtoViser session; it is dropped. */
    private fun restore(): Session? = storage.read()?.let { stored ->
        runCatching { json.decodeFromString<Session>(stored) }.getOrNull()
            ?.takeIf { it.user.role == Role.CUSTOMER || it.user.role == Role.PROVIDER }
    }
}
