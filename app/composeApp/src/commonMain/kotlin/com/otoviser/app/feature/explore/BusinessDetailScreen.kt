package com.otoviser.app.feature.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.otoviser.app.feature.report.ReportDialog
import com.otoviser.app.feature.report.ReportTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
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
import com.otoviser.app.core.ui.KeyValueRow
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.slotLabel
import com.otoviser.app.feature.market.BusinessPhoto
import com.otoviser.app.feature.market.BusinessPhotoCache
import com.otoviser.app.feature.market.FavoriteButton
import com.otoviser.app.feature.market.MarketRepository
import com.otoviser.app.feature.market.ReviewDto
import com.otoviser.app.feature.market.Stars
import com.otoviser.app.feature.market.ratingLabel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BusinessDetailUiState(
    val business: BusinessDto? = null,
    val reviews: List<ReviewDto> = emptyList(),
    val reviewSort: com.otoviser.app.feature.market.ReviewSort = com.otoviser.app.feature.market.ReviewSort.NEWEST,
    val campaigns: List<com.otoviser.app.feature.market.CampaignDto> = emptyList(),
    val error: String? = null,
    val tab: BusinessTab = BusinessTab.INFO,
    /** After the first favourite: ask whether to send campaign notifications. */
    val askConsent: Boolean = false,
)

enum class BusinessTab { INFO, CAMPAIGNS, REVIEWS }

class BusinessDetailViewModel(
    private val repository: MarketRepository,
    private val businessId: Long,
    initialTab: BusinessTab = BusinessTab.INFO,
) : ViewModel() {

    private val _state = MutableStateFlow(BusinessDetailUiState(tab = initialTab))
    val state: StateFlow<BusinessDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.business(businessId) }
                .onSuccess { business -> _state.update { it.copy(business = business) } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
        viewModelScope.launch {
            safeCall { repository.reviews(businessId) }.onSuccess { reviews -> _state.update { it.copy(reviews = reviews) } }
        }
        viewModelScope.launch {
            safeCall { repository.businessCampaigns(businessId) }.onSuccess { list -> _state.update { it.copy(campaigns = list) } }
        }
    }

    /** Reloads the reviews in the chosen order (newest, best or worst first). */
    fun sortReviews(sort: com.otoviser.app.feature.market.ReviewSort) {
        _state.update { it.copy(reviewSort = sort) }
        viewModelScope.launch {
            safeCall { repository.reviews(businessId, sort) }.onSuccess { reviews -> _state.update { it.copy(reviews = reviews) } }
        }
    }

    suspend fun reviewPhoto(reviewId: Long, photoId: Long): ByteArray = repository.reviewPhoto(businessId, reviewId, photoId)

    fun toggleFavorite() {
        val business = _state.value.business ?: return
        val target = !business.favorite
        _state.update { it.copy(business = business.copy(favorite = target)) }
        viewModelScope.launch {
            safeCall { repository.setFavorite(businessId, target) }
                .onSuccess {
                    // The customer never answered: ask now, while they just showed interest.
                    if (target) safeCall { repository.campaignConsent() }.onSuccess { c ->
                        if (c.enabled == null) _state.update { it.copy(askConsent = true) }
                    }
                }
                .onFailure { _state.update { it.copy(business = it.business?.copy(favorite = !target)) } }
        }
    }

    fun selectTab(tab: BusinessTab) = _state.update { it.copy(tab = tab) }

    /** `null` = closed without answering; asked again after a later favourite. */
    fun answerConsent(enabled: Boolean?) {
        _state.update { it.copy(askConsent = false) }
        if (enabled != null) viewModelScope.launch { safeCall { repository.setCampaignConsent(enabled) } }
    }
}

@Composable
fun BusinessDetailScreen(
    /** The owner looking at their own listing: no favourite, report or booking buttons. */
    preview: Boolean = false,
    viewModel: BusinessDetailViewModel,
    photos: BusinessPhotoCache,
    inbox: com.otoviser.app.feature.market.InboxRepository,
    onBack: () -> Unit,
    onBook: (Long) -> Unit,
    /** "Soru sor" opens this thread; `null` hides the button (business accounts). */
    onAsk: ((com.otoviser.app.feature.market.InquiryDto) -> Unit)? = null,
    onBookCampaign: (Long) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var reporting by remember { mutableStateOf<ReportTarget?>(null) }
    var thanks by remember { mutableStateOf<String?>(null) }
    val uriHandler = LocalUriHandler.current
    val business = state.business

    AppScreen(
        title = if (preview) "Müşteri görünümü" else business?.name ?: "İşletme",
        onBack = onBack,
        actions = {
            if (!preview) business?.let {
                IconButton(onClick = { reporting = ReportTarget(businessId = it.id, name = it.name) }) {
                    Icon(AppIcons.Report, contentDescription = "İşletmeyi bildir", tint = AppColors.Muted, modifier = Modifier.size(22.dp))
                }
                FavoriteButton(it.favorite, viewModel::toggleFavorite)
            }
        },
    ) {
        when {
            state.error != null -> ErrorText(state.error, Modifier.padding(20.dp))
            business == null -> LoadingContent()
            else -> LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
                item {
                    AppCard(contentPadding = PaddingValues(0.dp)) {
                        BusinessPhoto(business, photos, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(business.name, style = MaterialTheme.typography.titleLarge)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                business.ratingAverage?.let { average ->
                                    Stars(kotlin.math.round(average).toInt(), size = 16.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(average.ratingLabel(), style = MaterialTheme.typography.labelLarge)
                                    Text(" · ${business.ratingCount} değerlendirme", color = AppColors.Muted,
                                        style = MaterialTheme.typography.bodyMedium)
                                } ?: Text("Henüz değerlendirme yok", color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (business.verified) VerifiedChip()
                                StatusChip(if (business.openNow) "Şu an açık" else "Şu an kapalı",
                                    if (business.openNow) AppColors.Green else null)
                                business.nextFreeSlot?.let { slot ->
                                    StatusChip("${slot.slotLabel()} müsait", AppColors.Violet)
                                }
                            }
                            business.description?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }

                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                    ) {
                        com.otoviser.app.core.ui.ChoiceChip("Bilgiler", state.tab == BusinessTab.INFO, onClick = { viewModel.selectTab(BusinessTab.INFO) })
                        com.otoviser.app.core.ui.ChoiceChip(
                            if (state.campaigns.isEmpty()) "Kampanyalar" else "Kampanyalar (${state.campaigns.size})",
                            state.tab == BusinessTab.CAMPAIGNS, onClick = { viewModel.selectTab(BusinessTab.CAMPAIGNS) })
                        com.otoviser.app.core.ui.ChoiceChip(
                            if (state.reviews.isEmpty()) "Değerlendirmeler" else "Değerlendirmeler (${state.reviews.size})",
                            state.tab == BusinessTab.REVIEWS, onClick = { viewModel.selectTab(BusinessTab.REVIEWS) })
                    }
                }
                when (state.tab) {
                    BusinessTab.INFO -> {
                        item { SectionLabel("Hizmetler ve fiyatlar") }
                        item {
                            AppCard {
                                business.categories.forEachIndexed { index, category ->
                                    if (index > 0) CardDivider()
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                                        IconTile(category.icon, category.tone, size = 36.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Text(category.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                        Text(
                                            business.priceFor(category)?.label ?: "Fiyat sorunuz",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (business.priceFor(category) != null) AppColors.Ink else AppColors.Muted,
                                        )
                                    }
                                }
                            }
                        }

                        item { SectionLabel("Çalışma saatleri") }
                        item {
                            AppCard {
                                KeyValueRow("Açık", business.hoursLabel)
                                business.closedDaysLabel?.let { KeyValueRow("Kapalı", it) }
                            }
                        }

                        item { SectionLabel("İletişim") }
                        item {
                            AppCard {
                                IconListRow(AppIcons.Location, AppColors.Teal, business.address,
                                    onClick = { uriHandler.openUri(business.mapsUrl) },
                                    subtitle = listOfNotNull(business.location, business.distanceLabel, "Yol tarifi için dokunun").joinToString(" · "))
                                CardDivider()
                                IconListRow(
                                    AppIcons.Phone, AppColors.Green, business.phone,
                                    onClick = { uriHandler.openUri("tel:${business.phone}") },
                                    subtitle = "Aramak için dokunun",
                                )
                            }
                        }

                        if (!preview) item { PrimaryButton("Randevu talebi oluştur", onClick = { onBook(business.id) }) }
                        if (!preview && onAsk != null) {
                            item {
                                val scope = androidx.compose.runtime.rememberCoroutineScope()
                                var opening by remember { mutableStateOf(false) }
                                com.otoviser.app.core.ui.SecondaryButton(
                                    text = if (opening) "Açılıyor…" else "Soru sor",
                                    onClick = {
                                        if (!opening) {
                                            opening = true
                                            scope.launch {
                                                safeCall { inbox.openInquiry(business.id) }.onSuccess(onAsk)
                                                opening = false
                                            }
                                        }
                                    },
                                    icon = AppIcons.Messages,
                                    tone = AppColors.Blue,
                                )
                            }
                            item {
                                Text("Randevu almadan önce fiyat, parça ya da süreyi işletmeye sorabilirsiniz.",
                                    color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    BusinessTab.CAMPAIGNS -> {
                        if (state.campaigns.isEmpty()) {
                            item {
                                Text("Şu an süren kampanya yok. İşletmeyi favorilerinize eklerseniz yeni kampanyalarını bildirim olarak alabilirsiniz.",
                                    color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                            }
                        } else {
                            items(state.campaigns, key = { "c${it.id}" }) { campaign ->
                                com.otoviser.app.feature.campaigns.CampaignCard(campaign, photos = photos, onClick = null, showBusiness = false,
                                    onBook = { onBookCampaign(campaign.id) }.takeIf { !preview })
                            }
                        }
                    }
                    BusinessTab.REVIEWS -> {
                        if (state.reviews.isEmpty()) {
                            item {
                                Text("İlk değerlendirme, randevusu tamamlanan müşterilerden gelecek.", color = AppColors.Muted,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        } else {
                            item {
                                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(com.otoviser.app.feature.market.ReviewSort.entries.size) { i ->
                                        val sort = com.otoviser.app.feature.market.ReviewSort.entries[i]
                                        com.otoviser.app.core.ui.ChoiceChip(sort.label, selected = state.reviewSort == sort,
                                            onClick = { viewModel.sortReviews(sort) })
                                    }
                                }
                            }
                            items(state.reviews, key = { it.id }) { review ->
                                ReviewCard(review, loadPhoto = { photoId -> viewModel.reviewPhoto(review.id, photoId) }, onReport = {
                                    reporting = ReportTarget(reviewId = review.id, name = "${review.customerName} · ${review.rating} yıldız")
                                })
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }

    reporting?.let { target ->
        ReportDialog(target, inbox, onDismiss = { reporting = null }, onSent = { message ->
            reporting = null
            thanks = message
        })
    }
    if (state.askConsent) {
        com.otoviser.app.feature.campaigns.CampaignConsentDialog(
            onAnswer = viewModel::answerConsent,
            onDismiss = { viewModel.answerConsent(null) },
        )
    }
    thanks?.let { message ->
        AlertDialog(
            onDismissRequest = { thanks = null },
            containerColor = AppColors.Surface,
            title = { Text("Teşekkürler", style = MaterialTheme.typography.titleLarge) },
            text = { Text(message, color = AppColors.Muted) },
            confirmButton = { TextButton(onClick = { thanks = null }) { Text("Tamam", color = AppColors.AccentText) } },
        )
    }
}

/** "Onaylı işletme": the tax certificate was checked by OtoViser. */
@Composable
private fun VerifiedChip() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.background(AppColors.Blue.container, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Icon(AppIcons.VerifiedFill, contentDescription = null, tint = AppColors.Blue.content, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text("Onaylı işletme", color = AppColors.Blue.content, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ReviewCard(review: ReviewDto, loadPhoto: suspend (Long) -> ByteArray, onReport: () -> Unit) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(review.customerName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Stars(review.rating, size = 14.dp)
            IconButton(onClick = onReport, modifier = Modifier.size(32.dp)) {
                Icon(AppIcons.Report, contentDescription = "Değerlendirmeyi bildir", tint = AppColors.Muted, modifier = Modifier.size(16.dp))
            }
        }
        Text(review.category.label, color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
        review.comment?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        if (review.photoIds.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            com.otoviser.app.feature.market.RemotePhotoRow(review.photoIds, load = loadPhoto)
        }
        review.reply?.let {
            Spacer(Modifier.height(8.dp))
            com.otoviser.app.feature.provider.ReplyBox(it)
        }
    }
}

