package com.otoviser.app.feature.campaigns

import androidx.compose.foundation.background
import org.jetbrains.compose.resources.decodeToImageBitmap
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.formattedShort
import com.otoviser.app.core.format.today
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ConfirmDialog
import com.otoviser.app.core.ui.DateField
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.HeaderIconButton
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SecondaryButton
import com.otoviser.app.core.ui.SelectField
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.feature.market.CampaignAction
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.market.BusinessPhoto
import com.otoviser.app.feature.market.BusinessPhotoCache
import com.otoviser.app.feature.market.CampaignBody
import com.otoviser.app.feature.market.CampaignDto
import com.otoviser.app.feature.market.ProviderRepository
import com.otoviser.app.feature.market.ServiceCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

val CampaignDto.periodLabel: String get() = "${startsOn.formattedShort()} – ${endsOn.formattedShort()}"

/** Campaign card for the Keşfet carousel ([width] set) and for lists (full width). */
@Composable
fun CampaignCard(
    campaign: CampaignDto,
    photos: BusinessPhotoCache?,
    onClick: (() -> Unit)?,
    width: Dp? = null,
    showBusiness: Boolean = true,
    /** "Randevu al": opens the booking form with this campaign chosen. `null` where the customer cannot act. */
    onBook: (() -> Unit)? = null,
    /** The business's own list: shows the chosen button without acting on it. */
    previewAction: Boolean = false,
    /** A short note in the corner, e.g. "3 gün kaldı · 1,0 km". */
    meta: String? = null,
) {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val action: (() -> Unit)? = when (campaign.action) {
        CampaignAction.BOOK -> onBook
        CampaignAction.CALL -> campaign.businessPhone?.takeIf { onBook != null }?.let { phone -> { uriHandler.openUri("tel:$phone") } }
        CampaignAction.NONE -> null
    }
    val showAction = campaign.action != CampaignAction.NONE && (action != null || previewAction)
    val tone = campaign.category?.tone ?: AppColors.Violet
    AppCard(onClick = onClick, modifier = if (width != null) Modifier.width(width) else Modifier.fillMaxWidth()) {
        // Full-width cards show the image as a banner; narrow ones (the Keşfet strip) in the small tile, so the strip
        // keeps one height.
        val photo = campaign.photoVersion != null && photos != null
        if (photo && width == null) {
            CampaignImage(campaign, photos!!, Modifier.fillMaxWidth().aspectRatio(2f).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.height(12.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (photo && width != null) {
                CampaignImage(campaign, photos!!, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
            } else Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(tone.container),
            ) {
                campaign.discountPercent?.let {
                    Text("%$it", color = tone.content, style = MaterialTheme.typography.titleMedium)
                } ?: androidx.compose.material3.Icon(AppIcons.Campaign, contentDescription = null, tint = tone.content)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(campaign.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(campaign.periodLabel, color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
            meta?.let {
                Spacer(Modifier.width(8.dp))
                StatusChip(it, AppColors.Amber)
            }
        }
        campaign.description?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp))
        }
        val withBusiness = showBusiness && photos != null
        if (withBusiness || campaign.category != null || showAction) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
            if (withBusiness) {
                BusinessPhoto(campaign.businessId, campaign.businessPhotoVersion, campaign.category, photos!!,
                    Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)), iconSize = 12.dp)
                Spacer(Modifier.width(8.dp))
                Text("${campaign.businessName} · ${campaign.businessLocation}", color = AppColors.Muted,
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
            } else {
                Row(Modifier.weight(1f)) { campaign.category?.let { StatusChip(it.label, it.tone) } }
            }
            if (showAction) {
                Spacer(Modifier.width(8.dp))
                Text(
                    campaign.action.label,
                    color = tone.content,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(tone.container)
                        .then(if (action != null) Modifier.clickable(onClick = action) else Modifier)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** The campaign's own image, cropped to fill [modifier]'s box; a pale tile while it loads. */
@Composable
fun CampaignImage(campaign: CampaignDto, cache: BusinessPhotoCache, modifier: Modifier = Modifier) {
    val bitmap = androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, campaign.id, campaign.photoVersion) {
        value = campaign.photoVersion?.let { cache.loadCampaign(campaign.businessId, campaign.id, it) }
    }.value
    Box(modifier.background(AppColors.Line)) {
        bitmap?.let {
            androidx.compose.foundation.Image(it, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.matchParentSize())
        }
    }
}

/* ------------------------------------------------------------------ Provider list */

data class ProviderCampaignsUiState(val campaigns: List<CampaignDto>? = null, val error: String? = null)

class ProviderCampaignsViewModel(private val repository: ProviderRepository) : ViewModel() {
    private val _state = MutableStateFlow(ProviderCampaignsUiState())
    val state: StateFlow<ProviderCampaignsUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            safeCall { repository.campaigns() }
                .onSuccess { _state.value = ProviderCampaignsUiState(campaigns = it) }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }
}

@Composable
fun ProviderCampaignsScreen(
    viewModel: ProviderCampaignsViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    photos: BusinessPhotoCache? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    AppScreen(title = "Kampanyalarım", onBack = onBack, actions = { HeaderIconButton(AppIcons.Add, "Kampanya ekle", onAdd) }) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            val list = state.campaigns
            when {
                state.error != null -> item { ErrorText(state.error) }
                list == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                list.isEmpty() -> item {
                    EmptyState("Kampanya yok", "İndirim ya da duyuru ekleyin; Keşfet'te şehrinizdeki araç sahiplerine gösterilir.",
                        icon = AppIcons.Campaign)
                }
                else -> items(list, key = { it.id }) { campaign ->
                    val ended = campaign.endsOn < today()
                    Column {
                        Column {
                            CampaignCard(campaign, photos = photos, onClick = { onEdit(campaign.id) }, showBusiness = false, previewAction = true)
                            Text(
                                campaign.notifiedCount?.let { if (it == 0) "Bildirim gönderilecek kimse yoktu" else "$it kişiye bildirim gönderildi" }
                                    ?: "Başladığında favorilere ekleyen ve hizmet almış müşterilere bildirilir",
                                color = AppColors.Muted, style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 6.dp, top = 6.dp),
                            )
                        }
                        if (ended) Text("Süresi doldu", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                    }
                }
            }
            item { PrimaryButton("Kampanya ekle", onClick = onAdd) }
        }
    }
}

/* ------------------------------------------------------------------ Provider form */

data class CampaignFormUiState(
    val title: String = "",
    val description: String = "",
    val category: ServiceCategory? = null,
    val discount: String = "",
    val startsOn: LocalDate = today(),
    val endsOn: LocalDate = today().plus(DatePeriod(days = 30)),
    val action: CampaignAction = CampaignAction.BOOK,
    /** The saved image; with [removePhoto] it is dropped on save. */
    val saved: CampaignDto? = null,
    val newPhoto: ByteArray? = null,
    val removePhoto: Boolean = false,
    val categories: List<ServiceCategory> = emptyList(),
    val isEditing: Boolean = false,
    val isSaving: Boolean = false,
    val done: Boolean = false,
    val error: String? = null,
) {
    val canSave: Boolean get() = title.isNotBlank() && endsOn >= startsOn && !isSaving
}

class CampaignFormViewModel(private val repository: ProviderRepository, private var id: Long?) : ViewModel() {
    private val _state = MutableStateFlow(CampaignFormUiState(isEditing = id != null))
    val state: StateFlow<CampaignFormUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.business() }.onSuccess { b -> _state.update { it.copy(categories = b.categories) } }
        }
        if (id != null) {
            viewModelScope.launch {
                safeCall { repository.campaigns().first { it.id == id } }.onSuccess { c ->
                    _state.update {
                        it.copy(title = c.title, description = c.description.orEmpty(), category = c.category,
                            discount = c.discountPercent?.toString().orEmpty(), startsOn = c.startsOn, endsOn = c.endsOn, action = c.action, saved = c)
                    }
                }
            }
        }
    }

    fun onTitle(v: String) = _state.update { it.copy(title = v.take(80), error = null) }
    fun onDescription(v: String) = _state.update { it.copy(description = v.take(500)) }
    fun onCategory(v: ServiceCategory?) = _state.update { it.copy(category = v) }
    fun onDiscount(v: String) = _state.update { it.copy(discount = v.filter(Char::isDigit).take(2), error = null) }
    fun onStart(v: LocalDate) = _state.update { it.copy(startsOn = v, error = null) }
    fun onEnd(v: LocalDate) = _state.update { it.copy(endsOn = v, error = null) }
    fun onAction(v: CampaignAction) = _state.update { it.copy(action = v) }
    fun onPhotoPicked(bytes: ByteArray) = _state.update { it.copy(newPhoto = bytes, removePhoto = false, error = null) }
    fun onRemovePhoto() = _state.update { it.copy(newPhoto = null, removePhoto = true) }
    fun onPhotoError(message: String) = _state.update { it.copy(error = message) }

    fun save() {
        val s = _state.value
        if (!s.canSave) return
        _state.update { it.copy(isSaving = true, error = null) }
        val body = CampaignBody(s.title.trim(), s.description.trim().ifBlank { null }, s.category,
            s.discount.toIntOrNull()?.takeIf { it > 0 }, s.startsOn, s.endsOn, s.action)
        viewModelScope.launch {
            // The campaign first, then its image; a failed image keeps the saved campaign (no duplicate on retry).
            safeCall {
                val campaign = repository.saveCampaign(id, body)
                id = campaign.id
                _state.update { it.copy(saved = campaign, isEditing = true) }
                when {
                    s.newPhoto != null -> repository.uploadCampaignPhoto(campaign.id, s.newPhoto)
                    s.removePhoto && campaign.photoVersion != null -> repository.removeCampaignPhoto(campaign.id)
                    else -> campaign
                }
            }
                .onSuccess { _state.update { it.copy(isSaving = false, done = true) } }
                .onFailure { e -> _state.update { it.copy(isSaving = false, error = e.userMessage()) } }
        }
    }

    fun delete() {
        val campaignId = id ?: return
        viewModelScope.launch {
            safeCall { repository.deleteCampaign(campaignId) }
                .onSuccess { _state.update { it.copy(done = true) } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }
}

@Composable
fun CampaignFormScreen(viewModel: CampaignFormViewModel, onDone: () -> Unit, photos: BusinessPhotoCache? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker = com.otoviser.app.core.photo.rememberPhotoPicker(onPicked = viewModel::onPhotoPicked, onError = viewModel::onPhotoError)
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(state.done) { if (state.done) onDone() }

    AppScreen(title = if (state.isEditing) "Kampanyayı düzenle" else "Kampanya ekle", onBack = onDone) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField(state.title, viewModel::onTitle, "Başlık (ör. Kışa özel bakım)")
                        AppTextField(state.description, viewModel::onDescription, "Açıklama (isteğe bağlı)", singleLine = false,
                            minLines = 3)
                        SelectField("Hizmet", state.category, state.categories, { it.label }, viewModel::onCategory,
                            noneLabel = "Tüm hizmetler")
                        AppTextField(state.discount, viewModel::onDiscount, "İndirim (isteğe bağlı)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = "%")
                        DateField("Başlangıç", state.startsOn, viewModel::onStart)
                        DateField("Bitiş", state.endsOn, viewModel::onEnd)
                        Text("Kampanya en fazla 92 gün sürebilir ve süresi bitince Keşfet'ten kalkar.", color = AppColors.Muted,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { SectionLabel("Görsel (isteğe bağlı)") }
            item {
                AppCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    val saved = state.saved
                    val previewModifier = Modifier.fillMaxWidth().aspectRatio(2f)
                    val picked = state.newPhoto
                    when {
                        picked != null -> {
                            val bitmap = remember(picked) { runCatching { picked.decodeToImageBitmap() }.getOrNull() }
                            Box(previewModifier.background(AppColors.Line)) {
                                bitmap?.let {
                                    androidx.compose.foundation.Image(it, contentDescription = null,
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.matchParentSize())
                                }
                            }
                        }
                        saved?.photoVersion != null && !state.removePhoto && photos != null -> CampaignImage(saved, photos, previewModifier)
                        else -> Box(previewModifier.background(AppColors.Violet.container), contentAlignment = Alignment.Center) {
                            Text("Görsel yok · kart görselsiz de görünür", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(12.dp)) {
                        SecondaryButton("Galeri", onClick = picker::pickFromGallery, icon = AppIcons.Photo, modifier = Modifier.weight(1f))
                        if (picker.canTakePhoto) {
                            SecondaryButton("Çek", onClick = picker::takePhoto, icon = AppIcons.Camera, tone = AppColors.Teal,
                                modifier = Modifier.weight(1f))
                        }
                    }
                    val hasPhoto = picked != null || (saved?.photoVersion != null && !state.removePhoto)
                    if (hasPhoto) {
                        androidx.compose.material3.TextButton(onClick = viewModel::onRemovePhoto, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) {
                            Text("Görseli kaldır", color = AppColors.Danger)
                        }
                    }
                }
            }
            item { SectionLabel("Kampanya butonu") }
            item {
                AppCard {
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CampaignAction.entries.forEach { a ->
                            com.otoviser.app.core.ui.ChoiceChip(a.formLabel, state.action == a, onClick = { viewModel.onAction(a) })
                        }
                    }
                    Text(
                        when (state.action) {
                            CampaignAction.BOOK -> "Müşteri randevu formuna bu kampanya seçili olarak gider; Raporlar'da kampanyayla gelen randevuları görürsünüz."
                            CampaignAction.CALL -> "Müşteri dokununca işletmenizin telefonu aranır."
                            CampaignAction.NONE -> "Sadece duyuru; kartta buton görünmez."
                        },
                        color = AppColors.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
            item { ErrorText(state.error) }
            item { PrimaryButton("Kaydet", onClick = viewModel::save, enabled = state.canSave, loading = state.isSaving) }
            if (state.isEditing) {
                item { SecondaryButton("Kampanyayı sil", onClick = { confirmDelete = true }, tone = AppColors.Red, icon = AppIcons.Delete) }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog("Kampanya silinsin mi?", "Keşfet'ten hemen kaldırılır.", "Sil",
            onConfirm = { confirmDelete = false; viewModel.delete() }, onDismiss = { confirmDelete = false })
    }
}
