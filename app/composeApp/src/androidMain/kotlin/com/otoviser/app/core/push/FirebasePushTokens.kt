package com.otoviser.app.core.push

import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

object FirebasePushTokens : PushTokens {
    override val platform = "ANDROID"

    override suspend fun current(): String? = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
}
