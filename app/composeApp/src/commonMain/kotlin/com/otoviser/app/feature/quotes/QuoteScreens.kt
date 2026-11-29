package com.otoviser.app.feature.quotes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.formatInstantDay
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.ConfirmDialog
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.HeaderIconButton
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.KeyValueRow
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.PlateLabel
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SecondaryButton
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.market.BusinessPhoto
import com.otoviser.app.feature.market.BusinessPhotoCache
import com.otoviser.app.feature.market.MarketRepository
import com.otoviser.app.feature.market.OfferDto
import com.otoviser.app.feature.market.OfferStatus
import com.otoviser.app.feature.market.QuoteDto
import com.otoviser.app.feature.market.QuoteStatus
import com.otoviser.app.feature.market.RemotePhotoRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/* ------------------------------------------------------------------ Shared card */

/** One quote request in a list; the customer sees the offer count, a business its own offer. */
@Composable
fun QuoteCard(quote: QuoteDto, forProvider: Boolean, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(quote.category.icon, quote.category.tone, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(quote.category.label, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOfNotNull(quote.plate, quote.customerName.takeIf { forProvider }, quote.city).joinToString(" · "),
                    color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                )
                Text(quote.description, maxLines = 2, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.padding(top = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                forProvider && quote.myOffer != null -> StatusChip("Teklifiniz: ${quote.myOffer.priceLabel}", quote.myOffer.status.tone)
                forProvider -> StatusChip("Teklif verilmedi", AppColors.Amber)
                quote.status == QuoteStatus.OPEN -> StatusChip(
                    if (quote.offerCount == 0) "Teklif bekleniyor" else "${quote.offerCount} teklif",
                    if (quote.offerCount == 0) AppColors.Amber else AppColors.Violet,
                )
                else -> StatusChip(quote.status.label, quote.status.tone)
            }
            Spacer(Modifier.weight(1f))
            Text(formatInstantDay(quote.createdAt), color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun QuoteSummary(quote: QuoteDto, loadPhoto: suspend (Long) -> ByteArray) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(quote.category.icon, quote.category.tone, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(quote.category.label, style = MaterialTheme.typography.titleMedium)
                Text("${quote.city} · ${formatInstantDay(quote.createdAt)}", color = AppColors.Muted,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.padding(top = 10.dp))
        PlateLabel(quote.plate)
        quote.vehicle?.let { KeyValueRow("Araç", it) }
        quote.customerName?.let { KeyValueRow("Müşteri", it) }
        Spacer(Modifier.padding(top = 6.dp))
        Text(quote.description, style = MaterialTheme.typography.bodyMedium)
        if (quote.photoIds.isNotEmpty()) {
            Spacer(Modifier.padding(top = 10.dp))
            RemotePhotoRow(quote.photoIds, loadPhoto)
        }
    }
}

/* ------------------------------------------------------------------ Customer list */

data class QuotesUiState(val quotes: List<QuoteDto>? = null, val error: String? = null)

class QuotesViewModel(private val load: suspend () -> List<QuoteDto>) : ViewModel() {
    private val _state = MutableStateFlow(QuotesUiState())
    val state: StateFlow<QuotesUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            safeCall { load() }
                .onSuccess { _state.value = QuotesUiState(quotes = it) }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }
}

@Composable
fun QuotesScreen(viewModel: QuotesViewModel, forProvider: Boolean, onBack: () -> Unit, onOpen: (Long) -> Unit, onNew: (() -> Unit)? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    AppScreen(
        title = if (forProvider) "Teklif istekleri" else "Teklif isteklerim",
        onBack = onBack,
        actions = { onNew?.let { HeaderIconButton(AppIcons.Add, "Teklif iste", it) } },
    ) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            val quotes = state.quotes
            when {
                state.error != null -> item { ErrorText(state.error) }
                quotes == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                quotes.isEmpty() -> item {
                    if (forProvider) {
                        EmptyState("Açık istek yok", "Şehrinizde verdiğiniz hizmetler için teklif isteyen araç sahipleri burada görünür.",
                            icon = AppIcons.Receipt)
                    } else {
                        EmptyState("Henüz teklif istemediniz", "Sorunu anlatın, işletmeler size fiyat teklifi göndersin.",
                            icon = AppIcons.Receipt)
                    }
                }
                else -> items(quotes, key = { it.id }) { quote -> QuoteCard(quote, forProvider, onClick = { onOpen(quote.id) }) }
            }
            if (!forProvider && onNew != null && quotes?.isNotEmpty() == true) {
                item { PrimaryButton("Yeni teklif iste", onClick = onNew) }
            }
        }
    }
}

/* ------------------------------------------------------------------ Customer detail */

data class QuoteDetailUiState(val quote: QuoteDto? = null, val isWorking: Boolean = false, val error: String? = null)

class QuoteDetailViewModel(private val repository: MarketRepository, private val id: Long) : ViewModel() {
    private val _state = MutableStateFlow(QuoteDetailUiState())
    val state: StateFlow<QuoteDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.quote(id) }
                .onSuccess { q -> _state.update { it.copy(quote = q) } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }

    fun accept(offer: OfferDto) = run { repository.acceptOffer(id, offer.id) }
    fun cancel() = run { repository.cancelQuote(id) }

    private fun run(call: suspend () -> QuoteDto) {
        if (_state.value.isWorking) return
        _state.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            safeCall { call() }
                .onSuccess { q -> _state.update { it.copy(quote = q, isWorking = false) } }
                .onFailure { e -> _state.update { it.copy(isWorking = false, error = e.userMessage()) } }
        }
    }
}

@Composable
fun QuoteDetailScreen(
    viewModel: QuoteDetailViewModel,
    photos: BusinessPhotoCache,
    loadPhoto: suspend (quoteId: Long, photoId: Long) -> ByteArray,
    onBack: () -> Unit,
    onBook: (QuoteDto, OfferDto) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var accepting by remember { mutableStateOf<OfferDto?>(null) }
    var cancelling by remember { mutableStateOf(false) }
    val quote = state.quote

    AppScreen(title = "Teklif isteği", onBack = onBack) {
        when {
            quote == null && state.error != null -> ErrorText(state.error, Modifier.padding(20.dp))
            quote == null -> LoadingContent()
            else -> LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
                item { QuoteSummary(quote) { loadPhoto(quote.id, it) } }
                quote.acceptedOffer?.let { offer ->
                    item {
                        AppCard {
                            Text("Seçtiğiniz teklif", color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                            Text("${offer.businessName} · ${offer.priceLabel}", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.padding(top = 10.dp))
                            PrimaryButton("Randevu al", onClick = { onBook(quote, offer) })
                        }
                    }
                }
                item {
                    SectionLabel(if (quote.offers.isEmpty()) "Teklifler" else "Teklifler (${quote.offers.size})")
                }
                if (quote.offers.isEmpty()) {
                    item {
                        Text(
                            if (quote.status == QuoteStatus.OPEN) "İşletmeler isteğinizi inceliyor. Teklif geldiğinde bildirim alırsınız."
                            else "Bu isteğe teklif gelmedi.",
                            color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    items(quote.offers, key = { it.id }) { offer ->
                        OfferCard(offer, photos, canAccept = quote.status == QuoteStatus.OPEN && !state.isWorking,
                            onAccept = { accepting = offer })
                    }
                }
                item { ErrorText(state.error) }
                if (quote.status == QuoteStatus.OPEN) {
                    item {
                        SecondaryButton("İsteği iptal et", onClick = { cancelling = true }, tone = AppColors.Red, icon = AppIcons.Close,
                            enabled = !state.isWorking)
                    }
                }
            }
        }
    }
    accepting?.let { offer ->
        ConfirmDialog(
            "Teklif kabul edilsin mi?",
            "${offer.businessName} · ${offer.priceLabel}. Diğer teklifler kapanır, ardından randevu saatini seçersiniz.",
            "Kabul et",
            onConfirm = { accepting = null; viewModel.accept(offer) },
            onDismiss = { accepting = null },
        )
    }
    if (cancelling) {
        ConfirmDialog("İstek iptal edilsin mi?", "İşletmeler artık teklif gönderemez.", "İptal et",
            onConfirm = { cancelling = false; viewModel.cancel() }, onDismiss = { cancelling = false })
    }
}

@Composable
private fun OfferCard(offer: OfferDto, photos: BusinessPhotoCache, canAccept: Boolean, onAccept: () -> Unit) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BusinessPhoto(offer.businessId, offer.businessPhotoVersion, null, photos,
                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)), iconSize = 22.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(offer.businessName, style = MaterialTheme.typography.titleMedium)
                Text(offer.businessLocation, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
            }
            Text(offer.priceLabel, style = MaterialTheme.typography.titleMedium, color = AppColors.AccentText)
        }
        offer.note?.let {
            Spacer(Modifier.padding(top = 8.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.padding(top = 10.dp))
        if (offer.status == OfferStatus.PENDING && canAccept) {
            PrimaryButton("Bu teklifi seç", onClick = onAccept)
        } else if (offer.status != OfferStatus.PENDING) {
            StatusChip(offer.status.label, offer.status.tone)
        }
    }
}
