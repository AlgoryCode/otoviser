package com.otoviser.app.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

/** @param serverMessage already in Turkish, written by the backend */
class ApiException(
    val code: String,
    val serverMessage: String?,
    val fieldErrors: List<FieldError> = emptyList(),
) : Exception(serverMessage ?: code)

@Serializable
data class ApiErrorDto(
    val code: String = "UNKNOWN",
    val message: String? = null,
    val errors: List<FieldError> = emptyList(),
)

@Serializable
data class FieldError(val field: String, val message: String)

fun Throwable.userMessage(): String = when (this) {
    is ApiException -> fieldErrors.firstOrNull()?.message ?: serverMessage ?: "Bir hata oluştu, tekrar deneyin"
    else -> "Sunucuya ulaşılamadı. İnternet bağlantınızı kontrol edin."
}

/** Runs a remote call and captures failures, while still letting coroutine cancellation propagate. */
suspend fun <T> safeCall(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (error: Exception) {
    Result.failure(error)
}
