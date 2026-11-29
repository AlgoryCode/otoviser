package com.otoviser.app.feature.quotes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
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
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SectionLabel
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.market.OfferBody
import com.otoviser.app.feature.market.OfferStatus
import com.otoviser.app.feature.market.ProviderRepository
import com.otoviser.app.feature.market.QuoteDto
import com.otoviser.app.feature.market.QuoteStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProviderQuoteUiState(
    val quote: QuoteDto? = null,
    val min: String = "",
    val max: String = "",
    val note: String = "",
    val isSaving: Boolean = false,
    val message: String? = null,
    val error: String? = null,
) {
    val canSend: Boolean get() = (min.toIntOrNull() ?: 0) > 0 && !isSaving && quote?.status == QuoteStatus.OPEN
}

/** A business reads the request and sends (or revises, while it is open) its price. */
class ProviderQuoteViewModel(private val repository: ProviderRepository, private val id: Long) : ViewModel() {
    private val _state = MutableStateFlow(ProviderQuoteUiState())
    val state: StateFlow<ProviderQuoteUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.quote(id) }
                .onSuccess(::show)
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }

    private fun show(quote: QuoteDto) = _state.update {
        val offer = quote.myOffer
        it.copy(quote = quote, min = offer?.min?.toString() ?: it.min, max = offer?.max?.toString() ?: it.max,
            note = offer?.note ?: it.note)
    }

    fun onMin(value: String) = _state.update { it.copy(min = value.filter(Char::isDigit).take(8), message = null, error = null) }
    fun onMax(value: String) = _state.update { it.copy(max = value.filter(Char::isDigit).take(8), message = null, error = null) }
    fun onNote(value: String) = _state.update { it.copy(note = value.take(500), message = null) }

    fun send() {
        val s = _state.value
        if (!s.canSend) return
        _state.update { it.copy(isSaving = true, error = null, message = null) }
        viewModelScope.launch {
            safeCall { repository.offer(id, OfferBody(s.min.toInt(), s.max.toIntOrNull(), s.note.trim().ifBlank { null })) }
                .onSuccess { q ->
                    show(q)
                    _state.update { it.copy(isSaving = false, message = "Teklifiniz müşteriye iletildi.") }
                }
                .onFailure { e -> _state.update { it.copy(isSaving = false, error = e.userMessage()) } }
        }
    }
}

@Composable
fun ProviderQuoteScreen(viewModel: ProviderQuoteViewModel, loadPhoto: suspend (Long, Long) -> ByteArray, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val quote = state.quote
    AppScreen(title = "Teklif isteği", onBack = onBack) {
        when {
            quote == null && state.error != null -> ErrorText(state.error, Modifier.padding(20.dp))
            quote == null -> LoadingContent()
            else -> LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
                item { QuoteSummary(quote) { loadPhoto(quote.id, it) } }
                item {
                    Text(
                        if (quote.offerCount == 0) "Henüz kimse teklif vermedi." else "Bu isteğe ${quote.offerCount} teklif verildi.",
                        color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                item { SectionLabel(if (quote.myOffer == null) "Teklifiniz" else "Teklifiniz (güncelleyebilirsiniz)") }
                val mine = quote.myOffer
                if (quote.status != QuoteStatus.OPEN || mine?.status == OfferStatus.ACCEPTED) {
                    item {
                        AppCard {
                            when {
                                mine?.status == OfferStatus.ACCEPTED -> {
                                    StatusChip("Teklifiniz kabul edildi", AppColors.Green)
                                    Text("Müşteri randevu talebini ayrıca gönderecek.", color = AppColors.Muted,
                                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                                }
                                mine != null -> StatusChip("Müşteri başka bir teklifi seçti", AppColors.Grey)
                                else -> StatusChip(quote.status.label, quote.status.tone)
                            }
                            mine?.let { Text(it.priceLabel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                        }
                    }
                } else {
                    item {
                        AppCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AppTextField(state.min, viewModel::onMin, "En az", Modifier.weight(1f),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = "₺")
                                    AppTextField(state.max, viewModel::onMax, "En çok (isteğe bağlı)", Modifier.weight(1f),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), suffix = "₺")
                                }
                                AppTextField(state.note, viewModel::onNote, "Not: süre, parça, garanti (isteğe bağlı)",
                                    singleLine = false, minLines = 3)
                            }
                        }
                    }
                    item { ErrorText(state.error) }
                    state.message?.let { item { Text(it, color = AppColors.Green.content) } }
                    item {
                        PrimaryButton(if (mine == null) "Teklif gönder" else "Teklifi güncelle", onClick = viewModel::send,
                            enabled = state.canSend, loading = state.isSaving)
                    }
                }
            }
        }
    }
}
