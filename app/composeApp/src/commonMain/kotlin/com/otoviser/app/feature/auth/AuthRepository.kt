package com.otoviser.app.feature.auth

import com.otoviser.app.core.network.ApiException
import com.otoviser.app.core.network.jsonBody
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.session.SessionManager
import com.otoviser.app.feature.market.BusinessBody
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put

class AuthRepository(
    private val client: HttpClient,
    private val sessionManager: SessionManager,
    private val beforeLogout: suspend () -> Unit = {},
) {

    /** Workshop accounts cannot use this app; their session is closed again right away. */
    suspend fun login(email: String, password: String) {
        val response = client.post("$PATH/login") { jsonBody(LoginRequest(email.trim(), password)) }.body<AuthResponse>()
        if (response.user.role == Role.PLATFORM_ADMIN) {
            safeCall { client.post("$PATH/logout") { jsonBody(RefreshTokenRequest(response.refreshToken)) } }
            throw ApiException("ADMIN_ACCOUNT", "Bu hesap yönetim paneline ait; uygulamaya giremez.")
        }
        if (response.user.role == Role.ADMIN || response.user.role == Role.STAFF) {
            safeCall { client.post("$PATH/logout") { jsonBody(RefreshTokenRequest(response.refreshToken)) } }
            throw ApiException("WORKSHOP_ACCOUNT", "Bu hesap atölye hesabıdır; OtoViser'a giremez. OtoViser için yeni bir hesap açın.")
        }
        sessionManager.start(response.toSession())
    }

    suspend fun registerCustomer(fullName: String, email: String, phone: String, password: String) {
        val response = client.post("$PATH/register/customer") {
            jsonBody(CustomerRegisterRequest(fullName.trim(), email.trim(), phone.trim(), password))
        }.body<AuthResponse>()
        sessionManager.start(response.toSession())
    }

    suspend fun registerProvider(fullName: String, email: String, password: String, business: BusinessBody) {
        val response = client.post("$PATH/register/provider") {
            jsonBody(ProviderRegisterRequest(fullName.trim(), email.trim(), password, business))
        }.body<AuthResponse>()
        sessionManager.start(response.toSession())
    }

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        val response = client.put("$PATH/password") {
            jsonBody(ChangePasswordRequest(currentPassword, newPassword))
        }.body<AuthResponse>()
        sessionManager.start(response.toSession())
    }

    /** "Hesabımı sil": the server clears the account; this device's session ends with it. */
    suspend fun deleteAccount(password: String) {
        client.post("$PATH/account/delete") { jsonBody(DeleteAccountRequest(password)) }
        safeCall { beforeLogout() }
        sessionManager.clear()
    }

    // --- E-mail verification (businesses) ---

    /** Signed in but not verified yet: a new code to the account's address. */
    suspend fun requestEmailCode() {
        client.post("$PATH/email-verification/request-code")
    }

    suspend fun confirmEmail(code: String) {
        val status = client.post("$PATH/email-verification/confirm") { jsonBody(VerifyCodeRequest(code.trim())) }
            .body<EmailVerificationStatus>()
        if (status.verified) {
            sessionManager.session.value?.user?.let { sessionManager.updateUser(it.copy(emailVerified = true)) }
        }
    }

    /** From the sign-in screen after a login answered EMAIL_NOT_VERIFIED. */
    suspend fun resendEmailCode(email: String) {
        client.post("$PATH/email-verification/resend") { jsonBody(EmailRequest(email.trim())) }
    }

    suspend fun verifyEmail(email: String, code: String) {
        client.post("$PATH/email-verification/verify") { jsonBody(VerifyByEmailRequest(email.trim(), code.trim())) }
    }

    // --- Password change with an e-mailed code ---

    suspend fun requestPasswordCode(): PasswordChangeCode =
        client.post("$PATH/password-change/request-code").body()

    /** This phone stays signed in; every other device is signed out. */
    suspend fun confirmPasswordChange(code: String, newPassword: String, confirmPassword: String) {
        client.post("$PATH/password-change/confirm") {
            jsonBody(ConfirmPasswordChangeRequest(code.trim(), newPassword, confirmPassword))
        }
    }

    // --- Signed-in devices ---

    suspend fun sessions(): List<DeviceSession> = client.get("$PATH/sessions").body()

    suspend fun signOutOtherDevices(): Int = client.post("$PATH/sessions/revoke-others").body<RevokedSessions>().revoked

    /** Signs out locally even when the server cannot be reached; the refresh token then simply expires. */
    suspend fun logout() {
        safeCall { beforeLogout() }
        sessionManager.refreshToken?.let { token ->
            safeCall { client.post("$PATH/logout") { jsonBody(RefreshTokenRequest(token)) } }
        }
        sessionManager.clear()
    }

    private companion object {
        const val PATH = "api/v1/auth"
    }
}
