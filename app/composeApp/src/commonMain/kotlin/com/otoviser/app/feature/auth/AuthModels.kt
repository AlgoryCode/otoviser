package com.otoviser.app.feature.auth

import com.otoviser.app.core.session.Session
import com.otoviser.app.feature.market.BusinessBody
import kotlinx.serialization.Serializable

/** ADMIN and STAFF are workshop accounts (backend's workshop module) and cannot use this app. */
@Serializable
enum class Role(val label: String) {
    ADMIN("Yönetici"),
    STAFF("Personel"),
    CUSTOMER("Araç sahibi"),
    PROVIDER("İşletme"),
    PLATFORM_ADMIN("OtoViser yönetici"),
}

@Serializable
data class UserDto(
    val id: Long,
    val email: String,
    val fullName: String,
    val phone: String? = null,
    val role: Role,
    /** Businesses confirm their e-mail with a code before using the app; everyone else is always verified. */
    val emailVerified: Boolean = true,
) {
    val isProvider: Boolean get() = role == Role.PROVIDER
    val needsEmailVerification: Boolean get() = isProvider && !emailVerified
}

@Serializable
data class AuthResponse(val accessToken: String, val refreshToken: String, val user: UserDto) {
    fun toSession() = Session(accessToken, refreshToken, user)
}

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class CustomerRegisterRequest(val fullName: String, val email: String, val phone: String, val password: String)

@Serializable
data class ProviderRegisterRequest(val fullName: String, val email: String, val password: String, val business: BusinessBody)

@Serializable
data class RefreshTokenRequest(val refreshToken: String)

@Serializable
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

@Serializable
data class DeleteAccountRequest(val password: String)

@Serializable
data class VerifyCodeRequest(val code: String)

@Serializable
data class EmailRequest(val email: String)

@Serializable
data class VerifyByEmailRequest(val email: String, val code: String)

@Serializable
data class EmailVerificationStatus(val verified: Boolean, val email: String? = null)

@Serializable
data class PasswordChangeCode(val maskedEmail: String, val expiresInSeconds: Int, val validityMinutes: Int)

@Serializable
data class ConfirmPasswordChangeRequest(val code: String, val newPassword: String, val confirmPassword: String)

/** One signed-in device; [current] is this phone. */
@Serializable
data class DeviceSession(
    val id: String,
    val device: String? = null,
    val deviceType: String? = null,
    val ipAddress: String? = null,
    val lastActiveAt: String? = null,
    val current: Boolean = false,
)

@Serializable
data class RevokedSessions(val revoked: Int)
