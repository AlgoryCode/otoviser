package com.otoviser.app.feature.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.photo.rememberPhotoPicker
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.CardDivider
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.IconListRow
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SecondaryButton
import com.otoviser.app.core.ui.SelectField
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.BusinessPhoto
import com.otoviser.app.feature.market.BusinessPhotoCache
import com.otoviser.app.core.format.Cities
import com.otoviser.app.feature.market.trShort
import com.otoviser.app.feature.market.ProviderRepository
import com.otoviser.app.feature.market.ServiceCategory
import com.otoviser.app.feature.market.VerificationStatus
import com.otoviser.app.feature.market.hhmm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime

data class BusinessProfileUiState(
    val business: BusinessDto? = null,
    val isUploading: Boolean = false,
    val isUploadingDocument: Boolean = false,
    val isSubmittingTax: Boolean = false,
    /** Shown inside the badge card, next to the tax number field. */
    val taxError: String? = null,
    val isLocating: Boolean = false,
    val form: BusinessForm? = null,
    val saved: BusinessForm? = null,
    val isSaving: Boolean = false,
    /** Grows with every successful save; a section screen closes when it changes. */
    val saves: Int = 0,
    /** Active technicians: with any, the hourly capacity follows their number. */
    val staff: List<com.otoviser.app.feature.market.StaffDto> = emptyList(),
    /** Counts for the "Yönetim" rows; `null` until loaded. */
    val tools: ManageCounts? = null,
    val message: String? = null,
    val error: String? = null,
) {
    val canSave: Boolean get() = form != null && form.isValid && form != saved && !isSaving
}

class BusinessProfileViewModel(private val repository: ProviderRepository) : ViewModel() {

    private val _state = MutableStateFlow(BusinessProfileUiState())
    val state: StateFlow<BusinessProfileUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    /** What waits in each business tool, for the "Yönetim" rows on the home screen. */
    fun loadTools() {
        viewModelScope.launch {
            val today = com.otoviser.app.core.format.today()
            val customers = safeCall { repository.customers(null) }.getOrNull()?.size
            val quotes = safeCall { repository.quotes() }.getOrNull()
                ?.count { it.status == com.otoviser.app.feature.market.QuoteStatus.OPEN && it.myOffer == null }
            val campaigns = safeCall { repository.campaigns() }.getOrNull()?.count { it.startsOn <= today && it.endsOn >= today }
            val reviews = safeCall { repository.reviews() }.getOrNull()
            _state.update {
                it.copy(tools = ManageCounts(customers, quotes, campaigns, reviews?.size, reviews?.count { r -> r.reply == null }))
            }
        }
    }

    /** Loads the listing (and the technicians); the home screen calls it again when a section screen closes. */
    fun refresh() {
        viewModelScope.launch {
            safeCall { repository.business() }
                .onSuccess { business ->
                    BusinessForm.from(business).let { form -> _state.update { it.copy(business = business, form = form, saved = form) } }
                }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
        viewModelScope.launch {
            safeCall { repository.staff() }.onSuccess { list -> _state.update { it.copy(staff = list.filter { s -> s.active }) } }
        }
    }

    fun uploadPhoto(jpeg: ByteArray) = changePhoto { repository.uploadPhoto(jpeg) }

    fun removePhoto() = changePhoto { repository.removePhoto() }

    fun onPhotoError(message: String) = _state.update { it.copy(error = message) }

    fun startLocating() = _state.update { it.copy(isLocating = true, error = null, message = null) }

    /** The phone's position becomes the listing's pin; the owner does this while at the shop. */
    fun onPosition(point: com.otoviser.app.core.location.GeoPoint?, error: String?) {
        if (point == null) {
            _state.update { it.copy(isLocating = false, error = error) }
            return
        }
        viewModelScope.launch {
            safeCall { repository.setLocation(point.latitude, point.longitude) }
                .onSuccess { business -> _state.update { it.copy(business = business, isLocating = false, message = "Konumunuz haritaya işlendi") } }
                .onFailure { e -> _state.update { it.copy(isLocating = false, error = e.userMessage()) } }
        }
    }

    fun removeLocation() {
        viewModelScope.launch {
            safeCall { repository.removeLocation() }
                .onSuccess { business -> _state.update { it.copy(business = business, message = "Konum kaldırıldı") } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }

    /** "Vergi numarasıyla başvur": the server checks the check digits, OtoViser reviews the rest. */
    fun applyWithTaxNumber(taxNumber: String, taxOffice: String) {
        if (_state.value.isSubmittingTax) return
        _state.update { it.copy(isSubmittingTax = true, taxError = null, message = null) }
        viewModelScope.launch {
            safeCall { repository.applyWithTaxNumber(taxNumber.filter(Char::isDigit), taxOffice.trim()) }
                .onSuccess { business ->
                    _state.update { it.copy(business = business, isSubmittingTax = false, message = "Başvurunuz incelemeye gönderildi") }
                }
                .onFailure { error -> _state.update { it.copy(isSubmittingTax = false, taxError = error.userMessage()) } }
        }
    }

    /** Sends a photo of the tax certificate; OtoViser reviews it and the badge appears once approved. */
    fun uploadDocument(jpeg: ByteArray) {
        if (_state.value.isUploadingDocument) return
        _state.update { it.copy(isUploadingDocument = true, error = null, message = null) }
        viewModelScope.launch {
            safeCall { repository.uploadDocument(jpeg) }
                .onSuccess { business ->
                    _state.update { it.copy(business = business, isUploadingDocument = false, message = "Vergi levhanız incelemeye gönderildi") }
                }
                .onFailure { error -> _state.update { it.copy(isUploadingDocument = false, error = error.userMessage()) } }
        }
    }

    private fun changePhoto(call: suspend () -> BusinessDto) {
        if (_state.value.isUploading) return
        _state.update { it.copy(isUploading = true, error = null, message = null) }
        viewModelScope.launch {
            safeCall { call() }
                .onSuccess { business -> _state.update { it.copy(business = business, isUploading = false) } }
                .onFailure { error -> _state.update { it.copy(isUploading = false, error = error.userMessage()) } }
        }
    }

    fun onChange(form: BusinessForm) = _state.update { it.copy(form = form, message = null, error = null) }

    fun save() {
        val form = _state.value.form ?: return
        if (!_state.value.canSave) return
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            safeCall { repository.updateBusiness(form.toBody(includeCapacity = true)) }
                .onSuccess { business ->
                    val saved = BusinessForm.from(business)
                    _state.update {
                        it.copy(business = business, form = saved, saved = saved, isSaving = false, saves = it.saves + 1,
                            message = "Değişiklikler kaydedildi")
                    }
                }
                .onFailure { error -> _state.update { it.copy(isSaving = false, error = error.userMessage()) } }
        }
    }
}


/** The parts of the profile, each edited on its own screen. */
/** `null` = could not be loaded; the row then shows no summary. */
data class ManageCounts(
    val customers: Int?,
    val openQuotes: Int?,
    val activeCampaigns: Int?,
    val reviews: Int?,
    val unansweredReviews: Int?,
)

/** Business tools reached from "İşletmem". */
class ManageActions(
    val onCustomers: () -> Unit,
    val onQuotes: () -> Unit,
    val onCampaigns: () -> Unit,
    val onReviews: () -> Unit,
)

enum class ProfileSection(val title: String) {
    /** Name, phone, description, address and the map pin: who and where the business is. */
    INFO("İşletme bilgileri"),
    SERVICES("Hizmetler ve fiyatlar"),
    /** Opening hours, days off and how many cars an hour (from the technicians when there are any). */
    SCHEDULE("Çalışma düzeni"),
    BADGE("Onaylı işletme rozeti"),
}

/** One thing that makes the listing complete; [section] opens where it is fixed (`null` = the cover photo). */
private data class ProfileStep(val label: String, val done: Boolean, val section: ProfileSection?)

private fun BusinessDto.steps(): List<ProfileStep> = listOf(
    ProfileStep("kapak fotoğrafı", photoVersion != null, null),
    ProfileStep("açıklama", !description.isNullOrBlank(), ProfileSection.INFO),
    ProfileStep("haritada konum", hasPosition, ProfileSection.INFO),
    ProfileStep("fiyatlar", categories.all { c -> prices.any { it.category == c } }, ProfileSection.SERVICES),
    ProfileStep("onay rozeti", verified || verification == VerificationStatus.PENDING, ProfileSection.BADGE),
)

private val BusinessDto.badgeStatus: VerificationStatus
    get() = verification ?: if (verified) VerificationStatus.VERIFIED else VerificationStatus.NONE

private val VerificationStatus.label: String
    get() = when (this) {
        VerificationStatus.VERIFIED -> "Onaylı"
        VerificationStatus.PENDING -> "İnceleniyor"
        VerificationStatus.REJECTED -> "Onaylanmadı"
        VerificationStatus.NONE -> "Başvurulmadı"
    }

/**
 * "İşletmem": the listing at a glance (cover, name, status), what is still missing, and one row per part with a short
 * summary. A row opens that part's own screen with its own Kaydet.
 */
@Composable
fun BusinessProfileScreen(
    viewModel: BusinessProfileViewModel,
    photos: BusinessPhotoCache,
    onOpenSection: (ProfileSection) -> Unit,
    onPreview: (Long) -> Unit,
    manage: ManageActions,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Back from a section screen: show what was saved there.
    LaunchedEffect(Unit) {
        viewModel.refresh()
        viewModel.loadTools()
    }
    val business = state.business

    AppScreen(title = "İşletmem") {
        if (business == null) {
            if (state.error != null) ErrorText(state.error, Modifier.padding(20.dp)) else LoadingContent()
            return@AppScreen
        }
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item {
                // Who the business is at a glance; the photo and details are edited in "İşletme bilgileri".
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    BusinessPhoto(business, photos,
                        Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).clickable { onOpenSection(ProfileSection.INFO) },
                        iconSize = 26.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(business.name, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        val badge = business.badgeStatus
                        Text(
                            listOfNotNull(
                                if (business.suspendedReason != null) "Yayında değil" else "Yayında",
                                when (badge) {
                                    VerificationStatus.VERIFIED -> "Onaylı işletme"
                                    VerificationStatus.PENDING -> "Rozet inceleniyor"
                                    else -> null
                                },
                            ).joinToString(" · "),
                            color = if (business.suspendedReason != null) AppColors.Danger else AppColors.Muted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text("Müşteri gözüyle gör", color = AppColors.AccentText, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clickable { onPreview(business.id) })
                    }
                }
                business.suspendedReason?.let {
                    Text("OtoViser yayından kaldırdı: $it", color = AppColors.Danger, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }

            val steps = business.steps()
            val done = steps.count { it.done }
            if (done < steps.size) {
                item {
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Profil tamamlama", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text("$done / ${steps.size}", color = AppColors.Muted, style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(AppColors.Line)) {
                            Box(Modifier.fillMaxWidth(done.toFloat() / steps.size).height(6.dp).clip(RoundedCornerShape(50))
                                .background(AppColors.Violet.content))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Eksik olanlar müşterilerin sizi seçmesini zorlaştırır:", color = AppColors.Muted,
                            style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            steps.filterNot { it.done }.forEach { step ->
                                Text(
                                    "+ ${step.label}", color = AppColors.AccentText, style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).background(AppColors.Violet.container)
                                        .clickable { onOpenSection(step.section ?: ProfileSection.INFO) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                AppCard(contentPadding = com.otoviser.app.core.ui.MenuCardPadding) {
                    val missingPrices = business.categories.count { c -> business.prices.none { it.category == c } }
                    val capacity = if (state.staff.isEmpty()) business.slotCapacity else state.staff.size
                    val rows = listOf(
                        Triple(ProfileSection.INFO, AppIcons.Business,
                            business.location + " · " + (if (business.hasPosition) "haritada işaretli" else "haritada işaretli değil")),
                        Triple(ProfileSection.SERVICES, AppIcons.Price,
                            "${business.categories.size} hizmet · " + (if (missingPrices == 0) "fiyatlar tam" else "$missingPrices fiyat eksik")),
                        Triple(ProfileSection.SCHEDULE, AppIcons.Time,
                            business.hoursLabel + (business.closedDaysLabel?.let { " · $it kapalı" } ?: "") + " · saatte $capacity araç"),
                        Triple(ProfileSection.BADGE, AppIcons.Verified, business.badgeStatus.label),
                    )
                    rows.forEachIndexed { index, (section, icon, summary) ->
                        if (index > 0) CardDivider()
                        IconListRow(icon, AppColors.Grey, section.title, onClick = { onOpenSection(section) }, subtitle = summary)
                    }
                }
            }
            item { com.otoviser.app.core.ui.SectionLabel("Yönetim") }
            item {
                val tools = state.tools
                AppCard(contentPadding = com.otoviser.app.core.ui.MenuCardPadding) {
                    IconListRow(AppIcons.Customer, AppColors.Violet, "Müşterilerim", onClick = manage.onCustomers,
                        subtitle = tools?.customers?.let { if (it == 0) "Henüz kayıtlı müşteri yok" else "$it kayıtlı müşteri" })
                    CardDivider()
                    IconListRow(AppIcons.Receipt, AppColors.Violet, "Teklif istekleri", onClick = manage.onQuotes,
                        subtitle = tools?.openQuotes?.let { if (it == 0) "Yanıt bekleyen istek yok" else "$it istek teklifinizi bekliyor" })
                    CardDivider()
                    IconListRow(AppIcons.Campaign, AppColors.Violet, "Kampanyalarım", onClick = manage.onCampaigns,
                        subtitle = tools?.activeCampaigns?.let { if (it == 0) "Süren kampanya yok" else "$it kampanya sürüyor" })
                    CardDivider()
                    IconListRow(AppIcons.Star, AppColors.Violet, "Değerlendirmeler", onClick = manage.onReviews,
                        subtitle = tools?.let { t ->
                            when {
                                t.reviews == null -> null
                                t.reviews == 0 -> "Henüz yorum yok"
                                (t.unansweredReviews ?: 0) > 0 -> "${t.unansweredReviews} yorum cevabınızı bekliyor"
                                else -> "${t.reviews} yorum · hepsi cevaplandı"
                            }
                        })
                }
            }
            state.error?.let { item { ErrorText(it) } }
        }
    }

}

/** One part of the profile on its own screen; parts with fields have their own Kaydet and close once saved. */
@Composable
fun BusinessSectionScreen(
    viewModel: BusinessProfileViewModel,
    photos: BusinessPhotoCache,
    section: ProfileSection,
    onDone: () -> Unit,
    onOpenStaff: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form = state.form
    val business = state.business
    LaunchedEffect(state.saves) { if (state.saves > 0) onDone() }
    val documentPicker = rememberPhotoPicker(onPicked = viewModel::uploadDocument, onError = viewModel::onPhotoError)
    val coverPicker = rememberPhotoPicker(onPicked = viewModel::uploadPhoto, onError = viewModel::onPhotoError)
    val locator = com.otoviser.app.core.location.rememberLocationRequester(viewModel::onPosition)
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current

    AppScreen(title = section.title, onBack = onDone) {
        if (form == null || business == null) {
            if (state.error != null) ErrorText(state.error, Modifier.padding(20.dp)) else LoadingContent()
            return@AppScreen
        }
        val change = viewModel::onChange
        val hasSave = section != ProfileSection.BADGE
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing, modifier = Modifier.weight(1f)) {
            when (section) {
                ProfileSection.INFO -> {
                    item { SubHeading("Kapak fotoğrafı") }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BusinessPhoto(business, photos, Modifier.fillMaxWidth().aspectRatio(2.2f).clip(RoundedCornerShape(16.dp)))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = coverPicker::pickFromGallery, enabled = !state.isUploading) {
                                    Text(if (state.isUploading) "Yükleniyor…" else "Galeriden seç", color = AppColors.AccentText)
                                }
                                if (coverPicker.canTakePhoto) {
                                    TextButton(onClick = coverPicker::takePhoto, enabled = !state.isUploading) {
                                        Text("Fotoğraf çek", color = AppColors.AccentText)
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                if (business.photoVersion != null) {
                                    TextButton(onClick = viewModel::removePhoto, enabled = !state.isUploading) {
                                        Text("Kaldır", color = AppColors.Danger)
                                    }
                                }
                            }
                        }
                    }
                    item { SubHeading("Kimlik") }
                    item {
                        Column {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                AppTextField(form.name, { change(form.copy(name = it.take(120))) }, "İşletme adı")
                                AppTextField(form.phone, { change(form.copy(phone = phoneInput(it))) }, "İşletme telefonu",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                                AppTextField(form.description, { change(form.copy(description = it.take(1000))) },
                                    "İşletme hakkında", singleLine = false, minLines = 4)
                                Hint("Uzmanlığınızı ve deneyiminizi yazın; işletme sayfanızın en üstünde görünür.")
                            }
                        }
                    }
                    item { SubHeading("Adres") }
                    item {
                        Column {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SelectField("İl", form.city, Cities, { it }, { change(form.copy(city = it)) })
                                AppTextField(form.district, { change(form.copy(district = it.take(60))) }, "İlçe")
                                AppTextField(form.address, { change(form.copy(address = it.take(300))) }, "Açık adres",
                                    singleLine = false, minLines = 2)
                            }
                        }
                    }
                    item { SubHeading("Haritadaki konum") }
                    item {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconTile(AppIcons.Location, if (business.hasPosition) AppColors.Teal else AppColors.Amber, size = 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(if (business.hasPosition) "Haritada işaretli" else "Haritada işaretli değil",
                                        style = MaterialTheme.typography.titleMedium)
                                    Hint(if (business.hasPosition) "Müşteriler uzaklığınızı görür." else
                                        "Dükkândayken işaretleyin; \"Yakınımdakiler\"de çıkarsınız.")
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SecondaryButton(
                                    if (state.isLocating) "Konum alınıyor…" else if (business.hasPosition) "Yeniden işaretle" else "Şu anki konumum",
                                    onClick = { viewModel.startLocating(); locator.request() },
                                    icon = AppIcons.Location, enabled = !state.isLocating, modifier = Modifier.weight(1f),
                                )
                                if (business.hasPosition) {
                                    SecondaryButton("Haritada gör", onClick = { uriHandler.openUri(business.mapsUrl) }, tone = AppColors.Teal,
                                        modifier = Modifier.weight(1f))
                                }
                            }
                            if (business.hasPosition) {
                                TextButton(onClick = viewModel::removeLocation) { Text("Konumu kaldır", color = AppColors.Danger) }
                            }
                            Hint("Konum hemen kaydedilir; Kaydet yalnızca yukarıdaki bilgiler için.")
                        }
                    }
                }
                ProfileSection.SERVICES -> {
                    item { Hint("Verdiğiniz hizmetleri açın; fiyat isteğe bağlı.") }
                    item {
                        AppCard(contentPadding = com.otoviser.app.core.ui.MenuCardPadding) {
                            ServiceCategory.entries.forEachIndexed { index, category ->
                                if (index > 0) CardDivider()
                                val selected = category in form.categories
                                Column(Modifier.padding(vertical = 10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconTile(category.icon, category.tone, size = 36.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Text(category.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                        androidx.compose.material3.Switch(
                                            checked = selected,
                                            onCheckedChange = { on ->
                                                change(form.copy(categories = if (on) form.categories + category else form.categories - category))
                                            },
                                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                                checkedTrackColor = AppColors.Violet.content, checkedThumbColor = AppColors.Surface,
                                                uncheckedTrackColor = AppColors.Line, uncheckedBorderColor = AppColors.Line,
                                                uncheckedThumbColor = AppColors.Surface,
                                            ),
                                        )
                                    }
                                    if (selected) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            AppTextField(form.priceMin[category].orEmpty(),
                                                { change(form.copy(priceMin = form.priceMin + (category to it.filter(Char::isDigit).take(7)))) },
                                                "En düşük", suffix = "₺", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.weight(1f))
                                            AppTextField(form.priceMax[category].orEmpty(),
                                                { change(form.copy(priceMax = form.priceMax + (category to it.filter(Char::isDigit).take(7)))) },
                                                "En yüksek", suffix = "₺", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (form.categories.isEmpty()) item { Text("En az bir hizmet seçin.", color = AppColors.Danger) }
                }
                ProfileSection.SCHEDULE -> {
                    item { SubHeading("Saatler") }
                    item {
                    Column {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SelectField("Açılış", form.openingTime, HourChoices, { it.hhmm() },
                                    { it?.let { t -> change(form.copy(openingTime = t)) } }, modifier = Modifier.weight(1f))
                                SelectField("Kapanış", form.closingTime, HourChoices, { it.hhmm() },
                                    { it?.let { t -> change(form.copy(closingTime = t)) } }, modifier = Modifier.weight(1f))
                            }
                            Text("Kapalı günler", style = MaterialTheme.typography.titleMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DayOfWeek.entries.forEach { day ->
                                    ChoiceChip(day.trShort(), selected = day in form.closedDays, onClick = {
                                        change(form.copy(closedDays = if (day in form.closedDays) form.closedDays - day else form.closedDays + day))
                                    })
                                }
                            }
                            if (!form.hoursValid) {
                                Text("Açılış kapanıştan önce olmalı ve en az bir gün açık kalmalı.", color = AppColors.Danger,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(AppColors.Subtle).padding(12.dp)) {
                                val closed = form.closedDays.sortedBy { it.ordinal }.joinToString(", ") { it.trShort() }
                                Text("Müşteriler şöyle görür: ${form.openingTime.hhmm()}–${form.closingTime.hhmm()}" +
                                    (if (closed.isNotEmpty()) " · $closed kapalı" else ""), color = AppColors.Muted,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Hint("Randevular bu saatler içinde 30 dakikalık dilimlere verilir.")
                        }
                    }
                }
                    item { SubHeading("Kapasite") }
                    item {
                    Column {
                        if (state.staff.isNotEmpty()) {
                            Text("Saatte ${state.staff.size} araç", style = MaterialTheme.typography.titleMedium)
                            Hint("${state.staff.size} aktif ustanız var; her usta bir saatte bir araç alır. Kapasite ustalara göre hesaplanır.")
                        } else {
                            Text("Aynı saate alınabilecek araç", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (1..5).forEach { count ->
                                    ChoiceChip(count.toString(), selected = form.slotCapacity == count,
                                        onClick = { change(form.copy(slotCapacity = count)) })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Hint("Usta eklerseniz kapasite usta sayısına göre hesaplanır ve randevular ustalara atanabilir.")
                        }
                        Spacer(Modifier.height(4.dp))
                        CardDivider()
                        IconListRow(AppIcons.Staff, AppColors.Teal, "Ustaları yönet", onClick = onOpenStaff)
                    }
                }
                }
                ProfileSection.BADGE -> item {
                    VerificationCard(
                        business = business,
                        uploading = state.isUploadingDocument,
                        submittingTax = state.isSubmittingTax,
                        taxError = state.taxError,
                        onGallery = documentPicker::pickFromGallery,
                        onCamera = documentPicker::takePhoto.takeIf { documentPicker.canTakePhoto },
                        onTaxNumber = viewModel::applyWithTaxNumber,
                    )
                }
            }
            if (section == ProfileSection.BADGE || section == ProfileSection.INFO) {
                state.message?.let { item { Text(it, color = AppColors.Green.content, style = MaterialTheme.typography.bodyMedium) } }
            }
            state.error?.let { item { ErrorText(it) } }
        }
        if (hasSave) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                PrimaryButton("Kaydet", onClick = viewModel::save, enabled = state.canSave, loading = state.isSaving)
            }
        }
    }
}

@Composable
private fun SubHeading(text: String) {
    com.otoviser.app.core.ui.SectionLabel(text)
}

@Composable
private fun Hint(text: String) {
    Text(text, color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
}

/** Opening and closing choices, every half hour from 06:00 to 23:30. */
private val HourChoices: List<LocalTime> = (12..47).map { LocalTime(it / 2, (it % 2) * 30) }

private enum class BadgeMethod { TAX_NUMBER, DOCUMENT }

/**
 * The "Onaylı işletme" application: the owner first picks how to apply (tax number or tax certificate), then fills
 * that in. While under review or once verified the card only says so.
 */
@Composable
private fun VerificationCard(
    business: BusinessDto,
    uploading: Boolean,
    submittingTax: Boolean,
    taxError: String?,
    onGallery: () -> Unit,
    onCamera: (() -> Unit)?,
    onTaxNumber: (String, String) -> Unit,
) {
    val status = business.verification ?: if (business.verified) VerificationStatus.VERIFIED else VerificationStatus.NONE
    var method by remember(status) { mutableStateOf<BadgeMethod?>(null) }
    var taxNumber by remember { mutableStateOf(business.taxNumber.orEmpty()) }
    var taxOffice by remember { mutableStateOf(business.taxOffice.orEmpty()) }
    val sent = listOfNotNull(
        business.taxNumber?.let { "Vergi no: ${it.take(2)}••••${it.takeLast(3)}" + (business.taxOffice?.let { o -> " · $o VD" } ?: "") },
        "Vergi levhası".takeIf { business.hasDocument },
    )
    val (title, text, tone) = when (status) {
        VerificationStatus.VERIFIED -> Triple("Onaylı işletme", "Rozetiniz Keşfet kartında ve işletme sayfanızda görünüyor.", AppColors.Blue)
        VerificationStatus.PENDING -> Triple("İnceleniyor",
            "Başvurunuz OtoViser ekibinde; sonuç bildirim olarak gelecek." + (sent.takeIf { it.isNotEmpty() }?.joinToString(prefix = "\nGönderilen: ", separator = ", ") ?: ""),
            AppColors.Amber)
        VerificationStatus.REJECTED -> Triple("Onaylanmadı",
            (business.verificationNote?.let { "Neden: $it." } ?: "Başvurunuz onaylanmadı.") + " Bilgileri düzeltip yeniden başvurun.", AppColors.Red)
        VerificationStatus.NONE -> Triple("Rozet alın",
            "Vergi bilgilerinizle başvurun; onaylanınca adınızın yanında \"Onaylı işletme\" rozeti çıkar.", AppColors.Violet)
    }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(if (status == VerificationStatus.VERIFIED) AppIcons.VerifiedFill else AppIcons.Verified, tone, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (status != VerificationStatus.NONE && status != VerificationStatus.REJECTED) return@AppCard
        Spacer(Modifier.height(12.dp))
        when (method) {
            null -> {
                CardDivider()
                IconListRow(AppIcons.Receipt, AppColors.Violet, "Vergi numarasıyla başvur", onClick = { method = BadgeMethod.TAX_NUMBER },
                    subtitle = "VKN ya da şahıs şirketiyseniz TC kimlik numarası")
                CardDivider()
                IconListRow(AppIcons.Photo, AppColors.Teal, "Vergi levhası yükle", onClick = { method = BadgeMethod.DOCUMENT },
                    subtitle = "Fotoğrafını çekin ya da galeriden seçin")
            }
            BadgeMethod.TAX_NUMBER -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(taxNumber, { taxNumber = it.filter(Char::isDigit).take(11) }, "VKN ya da TC kimlik no",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                AppTextField(taxOffice, { taxOffice = it.take(80) }, "Vergi dairesi")
                taxError?.let { Text(it, color = AppColors.Danger, style = MaterialTheme.typography.bodySmall) }
                PrimaryButton(
                    if (submittingTax) "Gönderiliyor…" else "Başvuruyu gönder",
                    onClick = { onTaxNumber(taxNumber, taxOffice) },
                    enabled = (taxNumber.length == 10 || taxNumber.length == 11) && taxOffice.isNotBlank() && !submittingTax,
                )
                TextButton(onClick = { method = null }) { Text("Vazgeç", color = AppColors.Muted) }
            }
            BadgeMethod.DOCUMENT -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Levhanın tamamı ve vergi numarası okunur görünsün.", color = AppColors.Muted,
                    style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(if (uploading) "Yükleniyor…" else "Galeriden seç", onClick = onGallery, icon = AppIcons.Photo,
                        enabled = !uploading, modifier = Modifier.weight(1f))
                    if (onCamera != null) {
                        SecondaryButton("Fotoğraf çek", onClick = onCamera, icon = AppIcons.Camera, enabled = !uploading,
                            tone = AppColors.Teal, modifier = Modifier.weight(1f))
                    }
                }
                TextButton(onClick = { method = null }) { Text("Vazgeç", color = AppColors.Muted) }
            }
        }
    }
}
