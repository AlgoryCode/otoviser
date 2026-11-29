package com.otoviser.app.feature.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.BusinessPhoto
import com.otoviser.app.feature.market.BusinessPhotoCache
import com.otoviser.app.feature.market.ConversationDto
import com.otoviser.app.feature.market.InboxRepository
import com.otoviser.app.feature.market.hhmm
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

data class ConversationsUiState(
    val conversations: List<ConversationDto>? = null,
    val query: String = "",
    val error: String? = null,
)

/** Refreshes every 10 seconds while the tab is open, so new messages move to the top. */
class ConversationsViewModel(private val repository: InboxRepository) : ViewModel() {
    private val _state = MutableStateFlow(ConversationsUiState())
    val state: StateFlow<ConversationsUiState> = _state.asStateFlow()

    private var searchJob: kotlinx.coroutines.Job? = null

    fun watch() {
        viewModelScope.launch {
            while (true) {
                load()
                delay(10_000)
            }
        }
    }

    /** Searches the other side's name, the plate, the service and every message; waits for a pause in typing. */
    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value.take(60)) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            load()
        }
    }

    private suspend fun load() {
        val query = _state.value.query
        safeCall { repository.conversations(query) }
            .onSuccess { list -> if (_state.value.query == query) _state.update { it.copy(conversations = list, error = null) } }
            .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
    }
}

@Composable
fun ConversationsScreen(
    viewModel: ConversationsViewModel,
    photos: BusinessPhotoCache,
    forProvider: Boolean,
    /** The conversation and the search it was found with. */
    onOpen: (ConversationDto, String) -> Unit,
    bell: @Composable () -> Unit = {},
    /** Customers: the "İşletmeler | Araç QR" switch, and the QR inbox shown in place of the list. */
    topBar: @Composable () -> Unit = {},
    replacement: (@Composable () -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.watch() }

    AppScreen(title = "Mesajlar", actions = { bell() }) {
        topBar()
        if (replacement != null) {
            replacement()
            return@AppScreen
        }
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            val list = state.conversations
            val searching = state.query.isNotBlank()
            if (searching || !list.isNullOrEmpty()) {
                item {
                    com.otoviser.app.core.ui.AppTextField(
                        state.query, viewModel::onQueryChange,
                        if (forProvider) "Müşteri, plaka ya da mesaj ara" else "İşletme, plaka ya da mesaj ara",
                        leadingIcon = AppIcons.Search,
                    )
                }
            }
            when {
                state.error != null && list == null -> item { ErrorText(state.error) }
                list == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                list.isEmpty() && searching -> item {
                    EmptyState("Sonuç yok", "\"${state.query.trim()}\" hiçbir yazışmada geçmiyor.", icon = AppIcons.Search)
                }
                list.isEmpty() -> item {
                    EmptyState(
                        title = "Henüz mesaj yok",
                        description = if (forProvider) {
                            "Müşterilerinizle yazışmalar burada görünür. Bir talebi açıp \"Mesajlar\" ile yazabilirsiniz."
                        } else {
                            "İşletmelerle yazışmalarınız burada görünür. Bir randevuyu açıp \"Mesajlar\" ile yazabilirsiniz."
                        },
                        icon = AppIcons.Messages,
                    )
                }
                else -> items(list, key = { it.key }) { conversation ->
                    ConversationRow(conversation, photos, forProvider, state.query, onClick = { onOpen(conversation, state.query) })
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: ConversationDto,
    photos: BusinessPhotoCache,
    forProvider: Boolean,
    query: String,
    onClick: () -> Unit,
) {
    val mark = AppColors.Amber.container
    val unread = conversation.unread > 0
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (forProvider) {
                IconTile(AppIcons.Customer, AppColors.Violet, size = 48.dp)
            } else {
                // The business's own photo when it has one, as in the explore list.
                BusinessPhoto(
                    BusinessDto(id = conversation.businessId, name = conversation.counterpart, phone = "", city = "", district = "",
                        address = "", categories = listOfNotNull(conversation.category), photoVersion = conversation.businessPhotoVersion),
                    photos,
                    Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)),
                    iconSize = 22.dp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(highlight(conversation.counterpart, query, mark), style = MaterialTheme.typography.titleMedium, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(whenLabel(conversation.lastAt), color = if (unread) AppColors.AccentText else AppColors.Muted,
                        style = MaterialTheme.typography.bodySmall)
                }
                val category = conversation.category
                val date = conversation.date
                val start = conversation.startTime
                Text(
                    if (category != null && date != null && start != null) {
                        "${category.label} · ${date.formattedShort()} ${start.hhmm()} · ${conversation.plate.orEmpty()}"
                    } else {
                        "Randevu öncesi soru"
                    },
                    color = AppColors.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // A search hit shows the matching message, not the last one.
                    Text(
                        conversation.match?.let { highlight(it, query, mark) }
                            ?: androidx.compose.ui.text.AnnotatedString((if (conversation.lastMine) "Siz: " else "") + conversation.lastMessage),
                        color = if (unread) AppColors.Ink else AppColors.Muted,
                        fontWeight = if (unread) FontWeight.SemiBold else null,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (unread) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.widthIn(min = 22.dp).height(22.dp).clip(CircleShape).background(AppColors.Accent)
                                .padding(horizontal = 6.dp),
                        ) {
                            Text(conversation.unread.toString(), color = AppColors.Surface, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

/** "14:05" for today, otherwise the short date. */
private fun whenLabel(iso: String): String = runCatching {
    val local = Instant.parse(iso).toLocalDateTime(TimeZone.currentSystemDefault())
    if (local.date == today()) "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
    else local.date.formattedShort()
}.getOrDefault("")
