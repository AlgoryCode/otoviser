package com.otoviser.app.feature.account

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.ConfirmDialog
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.IconListRow
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.MenuCardPadding
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SecondaryButton
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.feature.auth.AuthRepository
import com.otoviser.app.feature.auth.DeviceSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime
import com.otoviser.app.core.format.formatted

data class DevicesUiState(
    val sessions: List<DeviceSession>? = null,
    val isWorking: Boolean = false,
    val error: String? = null,
    val info: String? = null,
)

class DevicesViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(DevicesUiState())
    val state: StateFlow<DevicesUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            safeCall { authRepository.sessions() }
                .onSuccess { list -> _state.update { it.copy(sessions = list.sortedByDescending(DeviceSession::current), error = null) } }
                .onFailure { error -> _state.update { it.copy(sessions = it.sessions ?: emptyList(), error = error.userMessage()) } }
        }
    }

    fun signOutOthers() {
        if (_state.value.isWorking) return
        _state.update { it.copy(isWorking = true, error = null, info = null) }
        viewModelScope.launch {
            safeCall { authRepository.signOutOtherDevices() }
                .onSuccess { count ->
                    _state.update {
                        it.copy(isWorking = false, info = if (count == 0) "Başka açık oturum yoktu." else "$count cihazdan çıkış yapıldı.")
                    }
                    load()
                }
                .onFailure { error -> _state.update { it.copy(isWorking = false, error = error.userMessage()) } }
        }
    }
}

/** "Oturum açık cihazlar": where the account is signed in, and "diğer cihazlardan çıkış yap" (AlgoryQR). */
@Composable
fun DevicesScreen(viewModel: DevicesViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.load() }

    AppScreen(title = "Oturum açık cihazlar", onBack = onBack) {
        val sessions = state.sessions
        if (sessions == null) {
            LoadingContent()
            return@AppScreen
        }
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item { SectionLabel("Hesabınızın açık olduğu cihazlar") }
            item {
                AppCard(contentPadding = MenuCardPadding) {
                    sessions.forEachIndexed { index, session ->
                        if (index > 0) com.otoviser.app.core.ui.CardDivider()
                        IconListRow(
                            icon = if (session.deviceType == "DESKTOP") AppIcons.Devices else AppIcons.DeviceMobile,
                            tone = if (session.current) AppColors.Teal else AppColors.Blue,
                            title = session.device ?: "Bilinmeyen cihaz",
                            onClick = null,
                            subtitle = if (session.current) "Bu cihaz" else lastActive(session.lastActiveAt),
                        )
                    }
                }
            }
            item {
                Text(
                    "Tanımadığınız bir cihaz görüyorsanız diğer cihazlardan çıkış yapın ve şifrenizi değiştirin.",
                    color = AppColors.Muted, style = MaterialTheme.typography.bodySmall,
                )
            }
            state.info?.let { info -> item { Text(info, color = AppColors.Teal.content, style = MaterialTheme.typography.bodyMedium) } }
            state.error?.let { error -> item { ErrorText(error) } }
            item {
                SecondaryButton(
                    "Diğer cihazlardan çıkış yap",
                    onClick = { confirm = true },
                    enabled = !state.isWorking && sessions.any { !it.current },
                    tone = AppColors.Red,
                    icon = AppIcons.SignOut,
                )
            }
        }
    }
    if (confirm) {
        ConfirmDialog(
            title = "Diğer cihazlardan çıkılsın mı?",
            message = "Bu telefon dışındaki tüm cihazlarda oturumunuz hemen kapanır.",
            confirmLabel = "Çıkış yap",
            onConfirm = { confirm = false; viewModel.signOutOthers() },
            onDismiss = { confirm = false },
        )
    }
}

/** "2026-11-11T20:34:00Z" → "Son etkinlik 11 Kas 2026 23:34" in the phone's time zone. */
private fun lastActive(iso: String?): String {
    val local = iso?.let { runCatching { kotlin.time.Instant.parse(it) }.getOrNull() }
        ?.toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())
        ?: return "Açık oturum"
    val time = "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
    return "Son etkinlik ${local.date.formatted()} $time"
}
