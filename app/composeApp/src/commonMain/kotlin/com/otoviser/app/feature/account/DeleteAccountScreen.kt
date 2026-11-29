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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.otoviser.app.core.ui.ConfirmDialog
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.SecondaryButton
import com.otoviser.app.feature.auth.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DeleteAccountUiState(val password: String = "", val isDeleting: Boolean = false, val error: String? = null)

/** On success the session is cleared and the app returns to the welcome screen by itself. */
class DeleteAccountViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(DeleteAccountUiState())
    val state: StateFlow<DeleteAccountUiState> = _state.asStateFlow()

    fun onPasswordChange(value: String) = _state.update { it.copy(password = value.take(72), error = null) }

    fun delete() {
        val current = _state.value
        if (current.password.isEmpty() || current.isDeleting) return
        _state.update { it.copy(isDeleting = true, error = null) }
        viewModelScope.launch {
            safeCall { authRepository.deleteAccount(current.password) }
                .onFailure { error -> _state.update { it.copy(isDeleting = false, error = error.userMessage()) } }
        }
    }
}

@Composable
fun DeleteAccountScreen(viewModel: DeleteAccountViewModel, isProvider: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }

    AppScreen(title = "Hesabımı sil", onBack = onBack) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            AppCard {
                Text("Hesabınız silindiğinde", style = MaterialTheme.typography.titleMedium)
                val lines = buildList {
                    add("Adınız, e-postanız, telefonunuz ve şifreniz silinir; bu hesapla bir daha giriş yapılamaz.")
                    if (isProvider) {
                        add("İşletmeniz aramalardan kaldırılır, kampanyalarınız, kapak fotoğrafınız ve vergi levhanız silinir.")
                        add("Bekleyen ve onaylı randevular iptal edilir, müşterilere bildirim gider.")
                    } else {
                        add("Araçlarınız, favorileriniz ve bildirimleriniz silinir.")
                        add("Bekleyen ve onaylı randevularınız ile açık teklif istekleriniz iptal edilir.")
                    }
                    add(if (isProvider) "Geçmiş randevular müşterilerin geçmişinde işletme adıyla kalır."
                        else "Geçmiş randevular işletmenin kayıtlarında adınız olmadan kalır.")
                    add("Bu işlem geri alınamaz. Aynı e-posta ile daha sonra yeni bir hesap açabilirsiniz.")
                }
                lines.forEach { line ->
                    Text("•  $line", style = MaterialTheme.typography.bodyMedium, color = AppColors.Muted,
                        modifier = Modifier.padding(top = 6.dp))
                }
            }
            AppCard {
                AppTextField(state.password, viewModel::onPasswordChange, "Şifreniz",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation())
            }
            ErrorText(state.error)
            SecondaryButton(
                text = if (state.isDeleting) "Siliniyor…" else "Hesabımı kalıcı olarak sil",
                onClick = { confirm = true },
                enabled = state.password.isNotEmpty() && !state.isDeleting,
                tone = AppColors.Red,
            )
        }
    }

    if (confirm) {
        ConfirmDialog(
            title = "Hesabınız silinsin mi?",
            message = "Bu işlem geri alınamaz.",
            confirmLabel = "Sil",
            onConfirm = {
                confirm = false
                viewModel.delete()
            },
            onDismiss = { confirm = false },
        )
    }
}
