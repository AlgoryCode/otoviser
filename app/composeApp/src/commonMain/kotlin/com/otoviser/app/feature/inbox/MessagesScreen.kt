package com.otoviser.app.feature.inbox

import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.network.userMessage
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.feature.market.InboxRepository
import com.otoviser.app.feature.market.MessageDto
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime

data class MessagesUiState(
    val messages: List<MessageDto>? = null,
    val draft: String = "",
    val isSending: Boolean = false,
    val error: String? = null,
)

/**
 * One chat, a booking's or a "Soru sor" thread; checks for new messages every 5 seconds while the screen is open.
 * [load] and [post] decide which.
 */
class MessagesViewModel(
    private val load: suspend () -> List<com.otoviser.app.feature.market.MessageDto>,
    private val post: suspend (String) -> com.otoviser.app.feature.market.MessageDto,
) : ViewModel() {

    /** A booking's chat. */
    constructor(repository: InboxRepository, bookingId: Long) :
        this({ repository.messages(bookingId) }, { repository.send(bookingId, it) })

    private val _state = MutableStateFlow(MessagesUiState())
    val state: StateFlow<MessagesUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                refresh()
                delay(5_000)
            }
        }
    }

    private suspend fun refresh() {
        safeCall { load() }
            .onSuccess { list -> _state.update { it.copy(messages = list, error = null) } }
            .onFailure { error -> _state.update { it.copy(error = error.userMessage()) } }
    }

    fun onDraftChange(value: String) = _state.update { it.copy(draft = value.take(1000)) }

    fun send() {
        val text = _state.value.draft.trim()
        if (text.isEmpty() || _state.value.isSending) return
        _state.update { it.copy(isSending = true) }
        viewModelScope.launch {
            safeCall { post(text) }
                .onSuccess { message ->
                    _state.update { it.copy(messages = it.messages.orEmpty() + message, draft = "", isSending = false) }
                }
                .onFailure { error -> _state.update { it.copy(isSending = false, error = error.userMessage()) } }
        }
    }
}

@Composable
fun MessagesScreen(
    viewModel: MessagesViewModel,
    title: String,
    onBack: () -> Unit,
    initialSearch: String? = null,
    emptyText: String = "Henüz mesaj yok. Randevuyla ilgili sorunuzu buradan yazabilirsiniz.",
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val messages = state.messages.orEmpty()

    // Search in this chat: hits newest first, ↑ goes to older ones.
    var searching by remember { mutableStateOf(!initialSearch.isNullOrBlank()) }
    var query by remember { mutableStateOf(initialSearch.orEmpty()) }
    val hits = remember(messages, query) { messages.indices.filter { matches(messages[it].body, query) }.reversed() }
    var current by remember(query) { mutableStateOf(0) }
    val focused = hits.getOrNull(current)

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && (!searching || query.isBlank())) listState.animateScrollToItem(messages.lastIndex)
    }
    LaunchedEffect(focused) { focused?.let { listState.animateScrollToItem(it) } }

    AppScreen(
        title = title,
        onBack = onBack,
        actions = {
            if (!searching) {
                IconButton(onClick = { searching = true }) {
                    Icon(AppIcons.Search, contentDescription = "Sohbette ara", tint = AppColors.Ink)
                }
            }
        },
    ) {
        if (searching) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp, bottom = 4.dp)) {
                AppTextField(query, { query = it.take(60) }, "Sohbette ara", leadingIcon = AppIcons.Search, modifier = Modifier.weight(1f))
                Text(
                    when {
                        query.isBlank() -> ""
                        hits.isEmpty() -> "0"
                        else -> "${current + 1}/${hits.size}"
                    },
                    color = AppColors.Muted, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                IconButton(onClick = { if (current < hits.lastIndex) current++ }, enabled = current < hits.lastIndex) {
                    Icon(AppIcons.Up, contentDescription = "Önceki sonuç", tint = if (current < hits.lastIndex) AppColors.Ink else AppColors.Line)
                }
                IconButton(onClick = { if (current > 0) current-- }, enabled = current > 0) {
                    Icon(AppIcons.Expand, contentDescription = "Sonraki sonuç", tint = if (current > 0) AppColors.Ink else AppColors.Line)
                }
                IconButton(onClick = { searching = false; query = "" }) {
                    Icon(AppIcons.Close, contentDescription = "Aramayı kapat", tint = AppColors.Muted)
                }
            }
        }
        Column(Modifier.weight(1f).imePadding()) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                if (state.messages != null && messages.isEmpty()) {
                    item {
                        Text(emptyText, color = AppColors.Muted,
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 24.dp))
                    }
                }
                itemsIndexed(messages, key = { _, m -> m.id }) { index, message ->
                    Bubble(message, query.takeIf { searching }.orEmpty(), focused = index == focused)
                }
            }
            ErrorText(state.error, Modifier.padding(horizontal = 16.dp))
            HorizontalDivider(color = AppColors.Line)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                AppTextField(state.draft, viewModel::onDraftChange, "Mesaj yazın", singleLine = false, modifier = Modifier.weight(1f))
                IconButton(onClick = viewModel::send, enabled = state.draft.isNotBlank() && !state.isSending) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(44.dp).clip(CircleShape)
                            .background(if (state.draft.isNotBlank()) AppColors.Accent else AppColors.Subtle),
                    ) {
                        Icon(AppIcons.Send, contentDescription = "Gönder",
                            tint = if (state.draft.isNotBlank()) AppColors.Surface else AppColors.Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun Bubble(message: MessageDto, query: String, focused: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.mine) Arrangement.End else Arrangement.Start) {
        Column(
            horizontalAlignment = if (message.mine) Alignment.End else Alignment.Start,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = if (message.mine) 16.dp else 4.dp, bottomEnd = if (message.mine) 4.dp else 16.dp))
                .background(if (message.mine) AppColors.Accent else AppColors.Subtle)
                .then(if (focused) Modifier.border(2.dp, AppColors.Amber.content, RoundedCornerShape(16.dp)) else Modifier)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                highlight(message.body, query, AppColors.Amber.container, color = AppColors.Ink),
                color = if (message.mine) AppColors.Surface else AppColors.Ink,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.size(2.dp))
            Text(timeOf(message.createdAt), color = if (message.mine) AppColors.Surface.copy(alpha = 0.75f) else AppColors.Muted,
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** "14:05" in the device's time zone. */
private fun timeOf(iso: String): String = runCatching {
    val local = kotlin.time.Instant.parse(iso).toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())
    "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
}.getOrDefault("")
