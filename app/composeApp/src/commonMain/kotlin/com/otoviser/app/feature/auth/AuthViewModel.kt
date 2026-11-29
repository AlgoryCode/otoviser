package com.otoviser.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.feature.provider.BusinessForm
import com.otoviser.app.feature.provider.phoneInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** VERIFY_EMAIL: a business signed in before confirming its e-mail; it enters the mailed code, then signs in. */
enum class AuthMode { WELCOME, LOGIN, CUSTOMER_SIGNUP, PROVIDER_SIGNUP, VERIFY_EMAIL }

/** Seconds before another verification code may be requested (the server enforces the same minute). */
const val CODE_RESEND_SECONDS = 60

data class AuthUiState(
    val mode: AuthMode = AuthMode.WELCOME,
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val password: String = "",
    val business: BusinessForm = BusinessForm(),
    val code: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    /** Positive feedback, e.g. "Yeni kod gönderildi". */
    val info: String? = null,
    /** Why the previous session ended on its own ("Oturumunuz kapatıldı…"), shown above the forms. */
    val notice: String? = null,
    val resendIn: Int = 0,
) {
    private val accountValid: Boolean get() = fullName.isNotBlank() && email.contains('@') && password.length >= 8

    val canSubmit: Boolean
        get() = when (mode) {
            AuthMode.WELCOME -> false
            AuthMode.VERIFY_EMAIL -> code.length == 6
            AuthMode.LOGIN -> email.contains('@') && password.isNotEmpty()
            AuthMode.CUSTOMER_SIGNUP -> accountValid && phone.length >= 10
            AuthMode.PROVIDER_SIGNUP -> accountValid && business.isValid
        }
}

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val sessionManager: com.otoviser.app.core.session.SessionManager? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()
    private var countdown: kotlinx.coroutines.Job? = null

    init {
        sessionManager?.let { manager ->
            viewModelScope.launch {
                manager.endedMessage.collect { message ->
                    if (message != null) {
                        _state.value = AuthUiState(mode = AuthMode.LOGIN, email = manager.endedEmail ?: _state.value.email, notice = message)
                        manager.consumeEndedMessage()
                    }
                }
            }
        }
    }

    fun setMode(mode: AuthMode) = _state.update { it.copy(mode = mode, error = null, info = null, code = "") }
    fun onCodeChange(value: String) = _state.update { it.copy(code = value.filter(Char::isDigit).take(6), error = null) }
    fun dismissNotice() = _state.update { it.copy(notice = null) }
    fun onFullNameChange(value: String) = _state.update { it.copy(fullName = value.take(100), error = null) }
    fun onEmailChange(value: String) = _state.update { it.copy(email = value.trim().take(160), error = null) }
    fun onPhoneChange(value: String) = _state.update { it.copy(phone = phoneInput(value), error = null) }
    fun onPasswordChange(value: String) = _state.update { it.copy(password = value.take(72), error = null) }
    fun onBusinessChange(value: BusinessForm) = _state.update { it.copy(business = value, error = null) }

    fun submit() {
        val current = _state.value
        if (!current.canSubmit || current.isLoading) return
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            safeCall {
                when (current.mode) {
                    AuthMode.LOGIN -> authRepository.login(current.email, current.password)
                    AuthMode.CUSTOMER_SIGNUP ->
                        authRepository.registerCustomer(current.fullName, current.email, current.phone, current.password)
                    AuthMode.PROVIDER_SIGNUP -> authRepository.registerProvider(
                        current.fullName, current.email, current.password, current.business.toBody(includeCapacity = false),
                    )
                    AuthMode.VERIFY_EMAIL -> {
                        authRepository.verifyEmail(current.email, current.code)
                        authRepository.login(current.email, current.password)
                    }
                    AuthMode.WELCOME -> Unit
                }
            }
                // This ViewModel outlives the session (it belongs to the activity), so after sign-out or account
                // deletion the form must start clean instead of spinning and holding the old password.
                .onSuccess { _state.value = AuthUiState() }
                .onFailure { error ->
                    if (error is com.otoviser.app.core.network.ApiException && error.code == "EMAIL_NOT_VERIFIED") {
                        // Signed up but never confirmed: the code from sign-up (or a new one) finishes it here.
                        _state.update {
                            it.copy(mode = AuthMode.VERIFY_EMAIL, isLoading = false, code = "", error = null,
                                info = "${it.email} adresine gönderdiğimiz 6 haneli kodu girin.")
                        }
                    } else {
                        _state.update { it.copy(isLoading = false, error = error.userMessage()) }
                    }
                }
        }
    }

    fun resendCode() {
        val current = _state.value
        if (current.resendIn > 0 || current.isLoading) return
        viewModelScope.launch {
            safeCall { authRepository.resendEmailCode(current.email) }
                .onSuccess {
                    _state.update { it.copy(info = "Yeni kod ${it.email} adresine gönderildi.", error = null) }
                    startCountdown()
                }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage(), info = null) } }
        }
    }

    private fun startCountdown() {
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (left in CODE_RESEND_SECONDS downTo 0) {
                _state.update { it.copy(resendIn = left) }
                if (left > 0) kotlinx.coroutines.delay(1_000)
            }
        }
    }
}

/** A business that signed up but has not entered its e-mail code yet; the app waits here until it does. */
data class EmailVerificationUiState(
    val code: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val resendIn: Int = 0,
)

class EmailVerificationViewModel(private val authRepository: AuthRepository, val email: String) : ViewModel() {

    private val _state = MutableStateFlow(EmailVerificationUiState(info = "$email adresine gönderdiğimiz 6 haneli kodu girin."))
    val state: StateFlow<EmailVerificationUiState> = _state.asStateFlow()
    private var countdown: kotlinx.coroutines.Job? = null

    fun onCodeChange(value: String) = _state.update { it.copy(code = value.filter(Char::isDigit).take(6), error = null) }

    fun confirm() {
        val current = _state.value
        if (current.code.length != 6 || current.isLoading) return
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            // On success the session's user becomes verified and the app opens by itself.
            safeCall { authRepository.confirmEmail(current.code) }
                .onFailure { error -> _state.update { it.copy(isLoading = false, error = error.userMessage()) } }
        }
    }

    fun resend() {
        if (_state.value.resendIn > 0) return
        viewModelScope.launch {
            safeCall { authRepository.requestEmailCode() }
                .onSuccess {
                    _state.update { it.copy(info = "Yeni kod $email adresine gönderildi.", error = null) }
                    countdown?.cancel()
                    countdown = viewModelScope.launch {
                        for (left in CODE_RESEND_SECONDS downTo 0) {
                            _state.update { it.copy(resendIn = left) }
                            if (left > 0) kotlinx.coroutines.delay(1_000)
                        }
                    }
                }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage(), info = null) } }
        }
    }

    fun signOut() {
        viewModelScope.launch { authRepository.logout() }
    }
}
