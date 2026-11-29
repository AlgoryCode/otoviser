package com.otoviser.app.feature.campaigns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.formatted
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.CardDivider
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.IconListRow
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.Tone
import com.otoviser.app.feature.market.CampaignAction
import com.otoviser.app.feature.market.CampaignDetailDto
import com.otoviser.app.feature.market.MarketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/* ------------------------------------------------------------------ Campaign detail (from a notification) */

data class CampaignDetailUiState(val detail: CampaignDetailDto? = null, val error: String? = null)

class CampaignDetailViewModel(private val repository: MarketRepository, private val campaignId: Long) : ViewModel() {
    private val _state = MutableStateFlow(CampaignDetailUiState())
    val state: StateFlow<CampaignDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.campaign(campaignId) }
                .onSuccess { d -> _state.value = CampaignDetailUiState(detail = d) }
                .onFailure { e -> _state.value = CampaignDetailUiState(error = e.userMessage()) }
        }
    }

    /** "Bu işletmenin kampanya bildirimleri"; flips at once and goes back if the call fails. */
    fun setBusinessNotifications(enabled: Boolean) {
        val detail = _state.value.detail ?: return
        _state.update { it.copy(detail = detail.copy(notifications = enabled), error = null) }
        viewModelScope.launch {
            safeCall { repository.setCampaignNotifications(detail.campaign.businessId, enabled) }
                .onFailure { e -> _state.update { it.copy(detail = detail, error = e.userMessage()) } }
        }
    }

    fun setConsent(enabled: Boolean) {
        val detail = _state.value.detail ?: return
        _state.update { it.copy(detail = detail.copy(consent = enabled), error = null) }
        viewModelScope.launch {
            safeCall { repository.setCampaignConsent(enabled) }
                .onFailure { e -> _state.update { it.copy(detail = detail, error = e.userMessage()) } }
        }
    }
}

@Composable
fun CampaignDetailScreen(
    viewModel: CampaignDetailViewModel,
    photos: com.otoviser.app.feature.market.BusinessPhotoCache?,
    onBack: () -> Unit,
    onOpenBusiness: (Long) -> Unit,
    /** businessId, campaignId */
    onBook: (Long, Long) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val detail = state.detail
    AppScreen(title = "Kampanya", onBack = onBack) {
        when {
            detail == null && state.error != null -> ErrorText(state.error, Modifier.padding(20.dp))
            detail == null -> LoadingContent()
            else -> LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
                val campaign = detail.campaign
                item { CampaignCard(campaign, photos = photos, onClick = null, showBusiness = false) }
                item {
                    AppCard {
                        IconListRow(AppIcons.Business, AppColors.Teal, campaign.businessName, onClick = { onOpenBusiness(campaign.businessId) },
                            subtitle = campaign.businessLocation)
                    }
                }
                if (!detail.running) {
                    item {
                        Text("Bu kampanya ${campaign.endsOn.formatted()} tarihinde sona erdi.", color = AppColors.Muted,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                } else when (campaign.action) {
                    CampaignAction.BOOK -> item { PrimaryButton("Randevu al", onClick = { onBook(campaign.businessId, campaign.id) }) }
                    CampaignAction.CALL -> campaign.businessPhone?.let { phone ->
                        item { PrimaryButton("Hemen ara", onClick = { uriHandler.openUri("tel:$phone") }) }
                    }
                    CampaignAction.NONE -> Unit
                }
                item {
                    AppCard {
                        SwitchRow(
                            AppIcons.Notifications, AppColors.Violet,
                            title = "Bu işletmenin kampanya bildirimleri",
                            subtitle = if (detail.notifications) "Yeni kampanyalarını bildirim olarak alırsınız"
                            else "Bu işletmeden kampanya bildirimi gelmez",
                            checked = detail.notifications,
                            onChange = viewModel::setBusinessNotifications,
                        )
                        if (detail.consent != true) {
                            CardDivider()
                            SwitchRow(
                                AppIcons.Campaign, AppColors.Amber,
                                title = "Kampanya bildirimleri",
                                subtitle = "Şu an kapalı; hiçbir işletmeden kampanya bildirimi gelmez",
                                checked = false,
                                onChange = viewModel::setConsent,
                            )
                        }
                    }
                }
                state.error?.let { item { ErrorText(it) } }
            }
        }
    }
}

/* ------------------------------------------------------------------ Consent */

/** Asked once, after the first favourite: may businesses the customer knows send campaign notifications? */
@Composable
fun CampaignConsentDialog(onAnswer: (Boolean) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        title = { Text("Kampanyalardan haberdar olun", style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                "Favorilerinizdeki ve hizmet aldığınız işletmeler kampanya başlattığında bildirim gönderelim mi? " +
                    "Bir işletmeden haftada en fazla bir bildirim gelir; istediğiniz zaman Hesabım'dan kapatabilirsiniz.",
                color = AppColors.Muted,
            )
        },
        confirmButton = { TextButton(onClick = { onAnswer(true) }) { Text("Evet, bildir", color = AppColors.AccentText) } },
        dismissButton = { TextButton(onClick = { onAnswer(false) }) { Text("Hayır", color = AppColors.Muted) } },
    )
}

/** Hesabım: the general switch. Loads its own state, so the account screen needs no view model. */
@Composable
fun CampaignConsentRow(repository: MarketRepository) {
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { safeCall { repository.campaignConsent() }.onSuccess { enabled = it.enabled == true } }
    SwitchRow(
        AppIcons.Campaign, AppColors.Amber,
        title = "Kampanya bildirimleri",
        subtitle = "Favorilerinizdeki ve hizmet aldığınız işletmelerin kampanyaları",
        checked = enabled == true,
        enabled = enabled != null,
        onChange = { value ->
            val before = enabled
            enabled = value
            scope.launch { safeCall { repository.setCampaignConsent(value) }.onFailure { enabled = before } }
        },
    )
}

@Composable
fun SwitchRow(
    icon: ImageVector,
    tone: Tone,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        IconTile(icon, tone, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let { Text(it, color = AppColors.Muted, style = MaterialTheme.typography.bodySmall) }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = AppColors.Violet.content,
                checkedThumbColor = AppColors.Surface,
                uncheckedTrackColor = AppColors.Line,
                uncheckedBorderColor = AppColors.Line,
                uncheckedThumbColor = AppColors.Surface,
            ),
        )
    }
}
