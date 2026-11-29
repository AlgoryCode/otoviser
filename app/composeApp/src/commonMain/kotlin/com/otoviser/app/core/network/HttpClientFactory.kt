package com.otoviser.app.core.network

import com.otoviser.app.core.platform.APP_VERSION
import com.otoviser.app.core.platform.platformDeviceInfo
import com.otoviser.app.core.session.SessionManager
import com.otoviser.app.feature.auth.AuthResponse
import com.otoviser.app.feature.auth.RefreshTokenRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.HttpClientCall
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.Sender
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.plugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.discardRemaining
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

private const val AUTH_PATH = "api/v1/auth/"

/** Endpoints that work without a session; everything else gets the access token. */
private val PUBLIC_AUTH_ENDPOINTS = listOf(
    "login", "register/customer", "register/provider", "refresh", "logout",
    "email-verification/resend", "email-verification/verify",
).map { "$AUTH_PATH$it" }

/**
 * At this point of the pipeline the path may still be relative ("api/v1/…", the base URL is merged later), so the
 * leading slash is ignored. Matching only the absolute form made the refresh call itself wait for the refresh lock
 * its caller held — every request then hung on "Yükleniyor…".
 */
private fun isPublicAuthCall(path: String) = path.trimStart('/') in PUBLIC_AUTH_ENDPOINTS

/** Refusals of the refresh call that mean the session is gone (older servers answer INVALID_REFRESH_TOKEN). */
private val SESSION_OVER_CODES = setOf("INVALID_REFRESH_TOKEN", "AUTHENTICATION_REQUIRED", "VALIDATION_FAILED", "401", "400")

/** Shown when the server ended the session without saying why. */
private const val SESSION_ENDED = "Oturumunuzun süresi doldu, lütfen tekrar giriş yapın"

fun createHttpClient(baseUrl: String, sessionManager: SessionManager, json: Json): HttpClient {
    val client = HttpClient {
        expectSuccess = false

        install(ContentNegotiation) { json(json) }
        // Araç QR'ı live chat; pings keep idle sockets from being dropped by proxies.
        install(io.ktor.client.plugins.websocket.WebSockets) { pingIntervalMillis = 20_000 }

        defaultRequest {
            url(baseUrl.trimEnd('/') + "/")
            header(HttpHeaders.AcceptLanguage, "tr")
            // The backend lists signed-in devices from this ("OtoViser · Pixel 9").
            header(HttpHeaders.UserAgent, "OtoViser/$APP_VERSION ($platformDeviceInfo)")
        }

        HttpResponseValidator {
            validateResponse { response ->
                // 101 is the WebSocket handshake (Araç QR'ı live chat), not an error.
                if (response.status.isSuccess() || response.status == HttpStatusCode.SwitchingProtocols) return@validateResponse
                throw response.toApiException()
            }
        }
    }
    client.installTokenRefresh(sessionManager)
    return client
}

/**
 * Attaches the access token and, when it was refused, swaps the refresh token for a new pair once and retries
 * (AlgoryQR's client rule). Parallel requests share one refresh. When the server refuses the refresh itself the
 * session is over: it is cleared with the server's reason, which the sign-in screen then shows. A refresh that
 * cannot reach the server keeps the session, so being offline never signs anyone out.
 */
private fun HttpClient.installTokenRefresh(sessionManager: SessionManager) {
    val refreshMutex = Mutex()

    plugin(HttpSend).intercept { request ->
        val isAuthCall = isPublicAuthCall(request.url.encodedPath)
        val sentToken = sessionManager.accessToken
        if (!isAuthCall && sentToken != null) {
            request.headers[HttpHeaders.Authorization] = "Bearer $sentToken"
        }
        val call = execute(request)
        if (isAuthCall || sentToken == null || call.response.status != HttpStatusCode.Unauthorized) {
            return@intercept call
        }
        // Release the 401 before waiting for the refresh: an unread response keeps its connection busy, and OkHttp
        // (Android) allows only five per host — with a few parallel 401s the refresh call itself never got a
        // connection and the app hung on "Yükleniyor…" forever.
        call.response.discardRemaining()

        val outcome = refreshMutex.withLock {
            val current = sessionManager.accessToken
            when {
                current == null -> Refresh.Ended
                current != sentToken -> Refresh.Renewed(current) // another request already refreshed
                else -> refreshTokens(sessionManager)
            }
        }
        when (outcome) {
            is Refresh.Renewed -> retry(request, outcome.accessToken, sessionManager)
            Refresh.Offline, Refresh.Ended -> call
        }
    }
}

private suspend fun Sender.retry(request: HttpRequestBuilder, accessToken: String, sessionManager: SessionManager): HttpClientCall {
    request.headers[HttpHeaders.Authorization] = "Bearer $accessToken"
    val retried = execute(request)
    // A fresh token refused again: the account itself lost access (e.g. deactivated).
    if (retried.response.status == HttpStatusCode.Unauthorized && sessionManager.accessToken == accessToken) {
        sessionManager.end(SESSION_ENDED)
    }
    return retried
}

private sealed interface Refresh {
    data class Renewed(val accessToken: String) : Refresh
    data object Offline : Refresh
    data object Ended : Refresh
}

private suspend fun HttpClient.refreshTokens(sessionManager: SessionManager): Refresh {
    val refreshToken = sessionManager.refreshToken ?: run {
        sessionManager.end(SESSION_ENDED)
        return Refresh.Ended
    }
    return try {
        val response = post("${AUTH_PATH}refresh") { jsonBody(RefreshTokenRequest(refreshToken)) }.body<AuthResponse>()
        sessionManager.start(response.toSession())
        Refresh.Renewed(response.accessToken)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (refused: ApiException) {
        // SESSION_EXPIRED / SESSION_REVOKED / SESSION_REUSED: the server explains why in Turkish.
        val sessionOver = refused.code.startsWith("SESSION_") || refused.code in SESSION_OVER_CODES
        if (!sessionOver) return Refresh.Offline
        sessionManager.end(refused.serverMessage ?: SESSION_ENDED)
        Refresh.Ended
    } catch (_: Exception) {
        Refresh.Offline
    }
}

private suspend fun HttpResponse.toApiException(): ApiException {
    val error = runCatching { body<ApiErrorDto>() }.getOrNull()
    return ApiException(
        code = error?.code ?: status.value.toString(),
        serverMessage = error?.message?.takeIf { it.isNotBlank() },
        fieldErrors = error?.errors.orEmpty(),
    )
}
