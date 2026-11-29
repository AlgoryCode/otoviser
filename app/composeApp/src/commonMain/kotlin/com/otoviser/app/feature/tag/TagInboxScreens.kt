package com.otoviser.app.feature.tag

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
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
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.ConfirmDialog
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.LoadingContent
import com.otoviser.app.core.ui.PlateLabel
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SecondaryButton
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.core.ui.Tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

private val TagMessageType.icon get() = when (this) {
    TagMessageType.CALL_REQUEST -> AppIcons.CallBack
    TagMessageType.DAMAGE_REPORT -> AppIcons.Damage
    else -> AppIcons.Message
}

private val TagMessageType.tone: Tone get() = when (this) {
    TagMessageType.DAMAGE_REPORT -> AppColors.Red
    else -> AppColors.Green
}

// ---------------------------------------------------------------- Inbox

enum class TagInboxTab(val label: String) { ALL("Tümü"), UNREAD("Okunmamış"), ARCHIVED("Arşiv") }

data class TagInboxUiState(
    val tab: TagInboxTab = TagInboxTab.ALL,
    val messages: List<TagMessageDto>? = null,
    val error: String? = null,
)

/** QR conversations, newest activity first; live updates come from [realtime]. [vehicleId] narrows it to one car. */
class TagInboxViewModel(
    private val repository: TagRepository,
    private val realtime: TagRealtime,
    private val vehicleId: Long? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(TagInboxUiState())
    val state: StateFlow<TagInboxUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            realtime.events.collect { event ->
                if (event.type == LiveEventType.MESSAGE_CREATED || event.type == LiveEventType.CONVERSATION_UPDATED) load()
            }
        }
    }

    fun onTab(tab: TagInboxTab) {
        _state.update { it.copy(tab = tab, messages = null) }
        load()
    }

    fun load() {
        val tab = _state.value.tab
        viewModelScope.launch {
            safeCall {
                repository.inbox(0, TagInboxFilter(unreadOnly = tab == TagInboxTab.UNREAD, archived = tab == TagInboxTab.ARCHIVED, vehicleId = vehicleId))
            }
                .onSuccess { page -> _state.update { it.copy(messages = page.content, error = null) } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
        realtime.refreshUnread()
    }
}

/** The list itself, used inside Mesajlar ("Araç QR") and on its own for one car. */
@Composable
fun TagInboxContent(viewModel: TagInboxViewModel, onOpen: (Long) -> Unit, header: @Composable () -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }
    LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
        item { header() }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TagInboxTab.entries.forEach { ChoiceChip(it.label, state.tab == it, onClick = { viewModel.onTab(it) }) }
            }
        }
        val list = state.messages
        when {
            state.error != null && list == null -> item { ErrorText(state.error) }
            list == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
            list.isEmpty() -> item {
                EmptyState(
                    title = if (state.tab == TagInboxTab.ARCHIVED) "Arşiv boş" else "Henüz QR mesajı yok",
                    description = "Aracınızın QR'ını okutan kişilerin mesajları, arama istekleri ve hasar bildirimleri burada görünür.",
                    icon = AppIcons.QrCode,
                )
            }
            else -> items(list, key = { it.id }) { message -> TagMessageRow(message, onClick = { onOpen(message.id) }) }
        }
    }
}

@Composable
private fun TagMessageRow(message: TagMessageDto, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(message.type.icon, message.type.tone, size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(message.senderLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(8.dp))
                    Text(message.vehiclePlate, color = AppColors.Muted, style = MaterialTheme.typography.labelMedium)
                }
                Text(message.preview, color = if (message.read) AppColors.Muted else AppColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(formatShortTime(message.lastActivityAt), color = AppColors.Muted, style = MaterialTheme.typography.labelMedium)
                if (!message.read) Box(Modifier.size(10.dp).clip(CircleShape).background(AppColors.Accent))
                else if (message.type != TagMessageType.MESSAGE) StatusChip(message.type.label, message.type.tone)
            }
        }
    }
}

/** One car's messages, opened from its QR screen. */
@Composable
fun TagVehicleInboxScreen(viewModel: TagInboxViewModel, plate: String, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    AppScreen(title = "$plate mesajları", onBack = onBack) {
        TagInboxContent(viewModel, onOpen)
    }
}

/** "İşletmeler | Araç QR" at the top of Mesajlar, with the QR unread count. */
@Composable
fun MessagesSwitch(tagSelected: Boolean, tagUnread: Long, onSelect: (Boolean) -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp).padding(bottom = 4.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(AppColors.Line.copy(alpha = 0.5f)).padding(4.dp),
    ) {
        SwitchTab("İşletmeler", !tagSelected, null, Modifier.weight(1f)) { onSelect(false) }
        SwitchTab("Araç QR", tagSelected, tagUnread.takeIf { it > 0 }, Modifier.weight(1f)) { onSelect(true) }
    }
}

@Composable
private fun SwitchTab(label: String, selected: Boolean, badge: Long?, modifier: Modifier, onClick: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.clip(RoundedCornerShape(9.dp)).background(if (selected) AppColors.Surface else AppColors.Line.copy(alpha = 0f))
            .clickable(onClick = onClick).padding(vertical = 9.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) AppColors.Ink else AppColors.Muted)
        badge?.let {
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(20.dp).clip(CircleShape).background(AppColors.Red.content), contentAlignment = Alignment.Center) {
                Text(if (it > 9) "9+" else it.toString(), color = AppColors.Surface, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

// ---------------------------------------------------------------- Conversation

data class TagConversationUiState(
    val message: TagMessageDto? = null,
    val photo: ImageBitmap? = null,
    val draft: String = "",
    val sending: Boolean = false,
    val visitorTyping: Boolean = false,
    val error: String? = null,
    val closed: Boolean = false,
)

class TagConversationViewModel(
    private val messageId: Long,
    private val repository: TagRepository,
    private val realtime: TagRealtime,
) : ViewModel() {
    private val _state = MutableStateFlow(TagConversationUiState())
    val state: StateFlow<TagConversationUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.markAsRead(messageId) }
                .onSuccess { m ->
                    _state.update { it.copy(message = m) }
                    realtime.refreshUnread()
                    if (m.hasPhoto) loadPhoto()
                }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
        viewModelScope.launch {
            realtime.events.collect { event ->
                when {
                    event.type == LiveEventType.CONVERSATION_UPDATED && event.messageId == messageId -> {
                        event.message?.let { m -> _state.update { it.copy(message = m, visitorTyping = false) } }
                        // Open on screen: what the visitor wrote counts as read at once.
                        if (event.reply?.author == ReplyAuthor.VISITOR) safeCall { repository.markAsRead(messageId) }
                        realtime.refreshUnread()
                    }
                    event.type == LiveEventType.TYPING && event.messageId == messageId -> {
                        _state.update { it.copy(visitorTyping = true) }
                        kotlinx.coroutines.delay(4_000)
                        _state.update { it.copy(visitorTyping = false) }
                    }
                }
            }
        }
    }

    private fun loadPhoto() {
        viewModelScope.launch {
            safeCall { repository.photo(messageId) }.onSuccess { bytes ->
                val image = runCatching { withContext(Dispatchers.Default) { bytes.decodeToImageBitmap() } }.getOrNull()
                _state.update { it.copy(photo = image) }
            }
        }
    }

    fun onDraftChange(value: String) {
        _state.update { it.copy(draft = value.take(500)) }
        viewModelScope.launch { realtime.sendTyping(messageId) }
    }

    fun send() {
        val text = _state.value.draft.trim()
        if (text.isEmpty() || _state.value.sending) return
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            safeCall { repository.reply(messageId, text) }
                .onSuccess { m -> _state.update { it.copy(message = m, draft = "", sending = false, error = null) } }
                .onFailure { e -> _state.update { it.copy(sending = false, error = e.userMessage()) } }
        }
    }

    fun archive() {
        val archived = _state.value.message?.archived ?: return
        viewModelScope.launch {
            safeCall { repository.setArchived(messageId, !archived) }
                .onSuccess { m -> _state.update { it.copy(message = m, closed = !archived) } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }

    fun block() {
        viewModelScope.launch {
            safeCall { repository.block(messageId) }
                .onSuccess { safeCall { repository.get(messageId) }.onSuccess { m -> _state.update { it.copy(message = m) } } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }

    fun delete() {
        viewModelScope.launch {
            safeCall { repository.delete(messageId) }
                .onSuccess { _state.update { it.copy(closed = true) } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }
}

/**
 * A QR conversation: what the scanner sent first (a message, a call-me request with their number, or a damage
 * photo), then the chat. The owner answers here; the visitor sees it live on the QR page.
 */
@Composable
fun TagConversationScreen(viewModel: TagConversationViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.closed) { if (state.closed) onBack() }
    val uri = LocalUriHandler.current
    var confirm by remember { mutableStateOf<String?>(null) }
    val m = state.message

    AppScreen(
        title = m?.senderLabel ?: "Mesaj",
        onBack = onBack,
        actions = {
            if (m != null) {
                IconButton(onClick = viewModel::archive) {
                    Icon(AppIcons.Archive, contentDescription = if (m.archived) "Arşivden çıkar" else "Arşivle", tint = AppColors.Ink)
                }
                IconButton(onClick = { confirm = "delete" }) { Icon(AppIcons.Delete, contentDescription = "Sil", tint = AppColors.Danger) }
            }
        },
    ) {
        if (m == null) {
            if (state.error != null) ErrorText(state.error, Modifier.padding(20.dp)) else LoadingContent()
            return@AppScreen
        }
        val listState = rememberLazyListState()
        LaunchedEffect(m.replies.size) { listState.animateScrollToItem(Int.MAX_VALUE.coerceAtMost(m.replies.size + 1)) }
        LazyColumn(state = listState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(m.type.icon, m.type.tone)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.type.label, style = MaterialTheme.typography.titleMedium)
                            Text(formatDayTime(m.createdAt), color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        PlateLabel(m.vehiclePlate)
                    }
                    m.content?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp)) }
                    state.photo?.let {
                        Image(it, contentDescription = "Hasar fotoğrafı", contentScale = ContentScale.Crop,
                            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(max = 260.dp).clip(RoundedCornerShape(12.dp)))
                    }
                    m.senderPhone?.let { phone ->
                        Spacer(Modifier.padding(top = 12.dp))
                        if (m.senderBlocked) {
                            StatusChip("Bu numara engellendi", AppColors.Red)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryButton("Ara", onClick = { runCatching { uri.openUri("tel:" + phone.filter { it.isDigit() || it == '+' }) } },
                                    tone = AppColors.Green, icon = AppIcons.Phone, modifier = Modifier.weight(1f))
                                // Both weighted: the shared button fills its width, so an unweighted one would take the whole row.
                                SecondaryButton("Engelle", onClick = { confirm = "block" }, tone = AppColors.Red, icon = AppIcons.Block,
                                    modifier = Modifier.weight(0.7f))
                            }
                        }
                    }
                }
            }
            items(m.replies, key = { it.id }) { reply -> ReplyBubble(reply, seen = m.seen(reply)) }
            if (state.visitorTyping) item { Text("Yazıyor…", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall) }
        }
        ErrorText(state.error, Modifier.padding(horizontal = 20.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            AppTextField(state.draft, viewModel::onDraftChange, "Cevap yazın", Modifier.weight(1f), singleLine = false)
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = viewModel::send, enabled = state.draft.isNotBlank() && !state.sending) {
                Icon(AppIcons.Send, contentDescription = "Gönder", tint = if (state.draft.isNotBlank()) AppColors.AccentText else AppColors.Muted)
            }
        }
    }

    when (confirm) {
        "delete" -> ConfirmDialog("Konuşma silinsin mi?", "Mesajlar ve fotoğraf kalıcı olarak silinir.", "Sil",
            onConfirm = { confirm = null; viewModel.delete() }, onDismiss = { confirm = null })
        "block" -> ConfirmDialog("Numara engellensin mi?", "Bu numaradan gelen mesajlar ve arama istekleri artık size ulaşmaz; gönderen bunu fark etmez.",
            "Engelle", onConfirm = { confirm = null; viewModel.block() }, onDismiss = { confirm = null })
    }
}

/**
 * Whether the visitor has seen this line of the owner's: their page showed the chat after it, or they wrote after
 * it. Never with read receipts off.
 */
private fun TagMessageDto.seen(reply: TagReplyDto): Boolean {
    if (!readReceipts || reply.author != ReplyAuthor.OWNER) return false
    val at = runCatching { kotlin.time.Instant.parse(reply.createdAt) }.getOrNull() ?: return false
    val seenAt = visitorSeenAt?.let { runCatching { kotlin.time.Instant.parse(it) }.getOrNull() }
    if (seenAt != null && seenAt >= at) return true
    return replies.any { it.author == ReplyAuthor.VISITOR && (runCatching { kotlin.time.Instant.parse(it.createdAt) }.getOrNull() ?: at) > at }
}

/** Light blue that reads on the violet bubble, like a "seen" tick. */
private val SeenBlue = androidx.compose.ui.graphics.Color(0xFF5CCFFF)

@Composable
private fun ReplyBubble(reply: TagReplyDto, seen: Boolean) {
    val mine = reply.author == ReplyAuthor.OWNER
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(16.dp))
                .background(if (mine) AppColors.Accent else AppColors.Surface)
                .border(1.dp, if (mine) AppColors.Accent else AppColors.Line, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            Text(reply.content, color = if (mine) AppColors.Surface else AppColors.Ink, style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.End)) {
                Text(formatShortTime(reply.createdAt), color = if (mine) AppColors.Surface.copy(alpha = 0.75f) else AppColors.Muted,
                    style = MaterialTheme.typography.labelSmall)
                if (mine) {
                    // Two ticks: delivered (light) or seen (blue).
                    Icon(AppIcons.ReadReceipt, contentDescription = if (seen) "Görüldü" else "İletildi",
                        tint = if (seen) SeenBlue else AppColors.Surface.copy(alpha = 0.75f),
                        modifier = Modifier.padding(start = 4.dp).size(16.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Scan history

data class ScanHistoryUiState(val scans: List<ScanEventDto>? = null, val error: String? = null)

class ScanHistoryViewModel(private val vehicleId: Long, private val repository: TagRepository) : ViewModel() {
    private val _state = MutableStateFlow(ScanHistoryUiState())
    val state: StateFlow<ScanHistoryUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.scans(vehicleId) }
                .onSuccess { list -> _state.update { it.copy(scans = list) } }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage()) } }
        }
    }
}

/** When the car's QR was opened, and whether the visitor then got in touch; nothing about who it was is kept. */
@Composable
fun ScanHistoryScreen(viewModel: ScanHistoryViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AppScreen(title = "Okutma geçmişi", onBack = onBack) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item {
                Text("Kimin okuttuğu kaydedilmez; yalnızca zamanı ve ardından size yazılıp yazılmadığı görünür.",
                    color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
            val scans = state.scans
            when {
                state.error != null -> item { ErrorText(state.error) }
                scans == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                scans.isEmpty() -> item { EmptyState("Henüz okutulmadı", "QR'ınız okutulduğunda burada görünür.", icon = AppIcons.History) }
                else -> items(scans) { scan ->
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(AppIcons.QrCode, AppColors.Violet, size = 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(formatDayTime(scan.scannedAt), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            if (scan.contacted) StatusChip("İletişime geçti", AppColors.Green) else StatusChip("Yazmadı")
                        }
                    }
                }
            }
        }
    }
}
