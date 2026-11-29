package com.otoviser.app.feature.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.SecondaryButton
import com.otoviser.app.feature.auth.AuthRepository
import com.otoviser.app.feature.auth.CODE_RESEND_SECONDS
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Password change confirmed with a code mailed to the account (AlgoryQR's flow): first a code is requested, then it
 * is entered with the new password twice. Every other device is signed out; this one stays in.
 */
data class ChangePasswordUiState(
    val maskedEmail: String? = null,
    val validityMinutes: Int = 0,
    val code: String = "",
    val new: String = "",
    val confirm: String = "",
    val isSending: Boolean = false,
    val isSaving: Boolean = false,
    val resendIn: Int = 0,
    val error: String? = null,
    val isFinished: Boolean = false,
) {
    val codeSent: Boolean get() = maskedEmail != null
    val canSave: Boolean get() = code.length == 6 && new.length >= 8 && new == confirm
}

class ChangePasswordViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(ChangePasswordUiState())
    val state: StateFlow<ChangePasswordUiState> = _state.asStateFlow()
    private var countdown: Job? = null

    fun onCodeChange(value: String) = _state.update { it.copy(code = value.filter(Char::isDigit).take(6), error = null) }
    fun onNewChange(value: String) = _state.update { it.copy(new = value.take(72), error = null) }
    fun onConfirmChange(value: String) = _state.update { it.copy(confirm = value.take(72), error = null) }

    fun sendCode() {
        val current = _state.value
        if (current.isSending || current.resendIn > 0) return
        _state.update { it.copy(isSending = true, error = null) }
        viewModelScope.launch {
            safeCall { authRepository.requestPasswordCode() }
                .onSuccess { sent ->
                    _state.update { it.copy(isSending = false, maskedEmail = sent.maskedEmail, validityMinutes = sent.validityMinutes) }
                    countdown?.cancel()
                    countdown = viewModelScope.launch {
                        for (left in CODE_RESEND_SECONDS downTo 0) {
                            _state.update { it.copy(resendIn = left) }
                            if (left > 0) delay(1_000)
                        }
                    }
                }
                .onFailure { error -> _state.update { it.copy(isSending = false, error = error.userMessage()) } }
        }
    }

    fun save() {
        val current = _state.value
        if (!current.canSave || current.isSaving) return
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            safeCall { authRepository.confirmPasswordChange(current.code, current.new, current.confirm) }
                .onSuccess { _state.update { it.copy(isSaving = false, isFinished = true) } }
                .onFailure { error -> _state.update { it.copy(isSaving = false, error = error.userMessage()) } }
        }
    }
}

@Composable
fun ChangePasswordScreen(viewModel: ChangePasswordViewModel, onDone: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isFinished) { if (state.isFinished) onDone() }
    val password = KeyboardOptions(keyboardType = KeyboardType.Password)

    AppScreen(title = "Şifre değiştir", onBack = onDone) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            if (!state.codeSent) {
                AppCard {
                    Text(
                        "Güvenliğiniz için e-posta adresinize 6 haneli bir doğrulama kodu göndereceğiz. Şifreniz " +
                            "değişince diğer cihazlardaki oturumlarınız kapanır.",
                        color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                ErrorText(state.error)
                PrimaryButton("Doğrulama kodu gönder", viewModel::sendCode, loading = state.isSending)
            } else {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "${state.maskedEmail} adresine gönderilen kodu girin. Kod ${state.validityMinutes} dakika geçerlidir.",
                            color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                        )
                        AppTextField(state.code, viewModel::onCodeChange, "Doğrulama kodu",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                        AppTextField(state.new, viewModel::onNewChange, "Yeni şifre (en az 8 karakter)",
                            keyboardOptions = password, visualTransformation = PasswordVisualTransformation())
                        AppTextField(state.confirm, viewModel::onConfirmChange, "Yeni şifre (tekrar)",
                            keyboardOptions = password, visualTransformation = PasswordVisualTransformation())
                    }
                }
                if (state.confirm.isNotEmpty() && state.new != state.confirm) ErrorText("Şifreler eşleşmiyor")
                ErrorText(state.error)
                PrimaryButton("Şifreyi değiştir", viewModel::save, enabled = state.canSave, loading = state.isSaving)
                SecondaryButton(
                    if (state.resendIn > 0) "Yeni kod ${state.resendIn} sn sonra" else "Kodu tekrar gönder",
                    viewModel::sendCode,
                    enabled = state.resendIn == 0 && !state.isSending,
                )
            }
        }
    }
}
