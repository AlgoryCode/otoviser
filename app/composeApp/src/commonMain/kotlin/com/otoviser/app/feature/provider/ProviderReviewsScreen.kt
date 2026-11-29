package com.otoviser.app.feature.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.feature.market.ProviderRepository
import com.otoviser.app.feature.market.ReviewDto
import com.otoviser.app.feature.market.Stars
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProviderReviewsUiState(
    val reviews: List<ReviewDto>? = null,
    val onlyUnanswered: Boolean = false,
    val error: String? = null,
) {
    val shown: List<ReviewDto>? get() = reviews?.filter { !onlyUnanswered || it.reply == null }
}

class ProviderReviewsViewModel(private val repository: ProviderRepository) : ViewModel() {

    private val _state = MutableStateFlow(ProviderReviewsUiState())
    val state: StateFlow<ProviderReviewsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.reviews() }
                .onSuccess { list -> _state.update { it.copy(reviews = list) } }
                .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
        }
    }

    private var businessId: Long? = null

    /** Review photos live under the business's public address, so the id is looked up once. */
    suspend fun reviewPhoto(reviewId: Long, photoId: Long): ByteArray {
        val id = businessId ?: repository.business().id.also { businessId = it }
        return repository.reviewPhoto(id, reviewId, photoId)
    }

    fun setOnlyUnanswered(value: Boolean) = _state.update { it.copy(onlyUnanswered = value) }

    /** Blank text removes the answer. Returns the error text, or `null` on success. */
    suspend fun reply(review: ReviewDto, text: String): String? =
        safeCall { repository.reply(review.id, text.trim().ifEmpty { null }) }
            .map { updated ->
                _state.update { s -> s.copy(reviews = s.reviews?.map { if (it.id == updated.id) updated else it }) }
                null
            }
            .getOrElse { it.userMessage() }
}

@Composable
fun ProviderReviewsScreen(viewModel: ProviderReviewsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ReviewDto?>(null) }

    AppScreen(title = "Değerlendirmeler", onBack = onBack) {
        val shown = state.shown
        when {
            state.error != null -> ErrorText(state.error, Modifier.padding(20.dp))
            shown == null -> LoadingContent()
            else -> LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceChip("Tümü", selected = !state.onlyUnanswered, onClick = { viewModel.setOnlyUnanswered(false) })
                        val open = state.reviews.orEmpty().count { it.reply == null }
                        ChoiceChip("Cevap bekleyen ($open)", selected = state.onlyUnanswered, onClick = { viewModel.setOnlyUnanswered(true) })
                    }
                }
                if (shown.isEmpty()) {
                    item { EmptyState("Değerlendirme yok", "Tamamlanan randevulardan gelen yorumlar burada görünür.", icon = AppIcons.Star) }
                }
                items(shown, key = { it.id }) { review ->
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(review.customerName, style = MaterialTheme.typography.titleMedium)
                                Text("${review.category.label} · ${formatInstantDay(review.createdAt)}", color = AppColors.Muted,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Stars(review.rating, size = 14.dp)
                        }
                        review.comment?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (review.photoIds.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            com.otoviser.app.feature.market.RemotePhotoRow(review.photoIds, load = { photoId -> viewModel.reviewPhoto(review.id, photoId) })
                        }
                        Spacer(Modifier.height(8.dp))
                        if (review.reply != null) {
                            ReplyBox(review.reply)
                            TextButton(onClick = { editing = review }) { Text("Cevabı düzenle", color = AppColors.AccentText) }
                        } else {
                            TextButton(onClick = { editing = review }) { Text("Cevap yaz", color = AppColors.AccentText) }
                        }
                    }
                }
            }
        }
    }

    editing?.let { review ->
        ReplyDialog(review, onDismiss = { editing = null }, onSave = { text ->
            viewModel.reply(review, text).also { if (it == null) editing = null }
        })
    }
}

/** The business's answer under a review; shared with the customer's view of the business page. */
@Composable
fun ReplyBox(reply: String, title: String = "İşletmenin cevabı") {
    Column(
        Modifier.fillMaxWidth().background(AppColors.Subtle, RoundedCornerShape(10.dp)).padding(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = AppColors.AccentText)
        Text(reply, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ReplyDialog(review: ReviewDto, onDismiss: () -> Unit, onSave: suspend (String) -> String?) {
    var text by remember { mutableStateOf(review.reply.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = AppColors.Surface,
        title = { Text("${review.customerName} · ${review.rating} yıldız", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                review.comment?.let { Text("“$it”", color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium) }
                AppTextField(text, { text = it.take(500) }, "Cevabınız (herkes görür)", singleLine = false, minLines = 4)
                if (review.reply != null) Text("Boş bırakıp kaydederseniz cevap kaldırılır.", color = AppColors.Muted,
                    style = MaterialTheme.typography.bodySmall)
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !saving && (text.isNotBlank() || review.reply != null), onClick = {
                saving = true
                scope.launch {
                    error = onSave(text)
                    saving = false
                }
            }) { Text(if (saving) "Kaydediliyor…" else "Kaydet", color = AppColors.AccentText) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Vazgeç", color = AppColors.Ink) } },
    )
}
