package com.otoviser.app

import com.otoviser.app.core.network.createHttpClient
import com.otoviser.app.core.platform.defaultApiBaseUrl
import com.otoviser.app.core.push.NoPushTokens
import com.otoviser.app.core.push.PushRegistrar
import com.otoviser.app.core.push.PushTokens
import com.otoviser.app.core.session.SessionManager
import com.otoviser.app.core.session.SessionStorage
import com.otoviser.app.feature.auth.AuthRepository
import com.otoviser.app.feature.market.BusinessPhotoCache
import com.otoviser.app.feature.market.InboxRepository
import com.otoviser.app.feature.market.MarketRepository
import com.otoviser.app.feature.market.ProviderRepository
import kotlinx.serialization.json.Json

/** Application-wide object graph, created once per process by the platform entry point. */
class AppContainer(
    sessionStorage: SessionStorage,
    apiBaseUrl: String = defaultApiBaseUrl,
    pushTokens: PushTokens = NoPushTokens,
) {

    private val json = Json {
        ignoreUnknownKeys = true
        // Unknown enum values (e.g. a notification type added on the server later) fall back to the default.
        coerceInputValues = true
        explicitNulls = false
    }

    val sessionManager = SessionManager(sessionStorage, json)
    private val httpClient = createHttpClient(apiBaseUrl, sessionManager, json)

    val pushRegistrar = PushRegistrar(httpClient, pushTokens)
    val authRepository = AuthRepository(httpClient, sessionManager, beforeLogout = pushRegistrar::unregister)
    val marketRepository = MarketRepository(httpClient)
    val providerRepository = ProviderRepository(httpClient)
    val businessPhotos = BusinessPhotoCache(marketRepository)
    val inboxRepository = InboxRepository(httpClient)
    val tagRepository = com.otoviser.app.feature.tag.TagRepository(httpClient)

    /** Lives as long as the app process; the socket follows the signed-in customer. */
    private val appScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)
    val tagRealtime = com.otoviser.app.feature.tag.TagRealtime(httpClient, apiBaseUrl, json, sessionManager, tagRepository, appScope)
}
