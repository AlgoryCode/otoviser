package com.otoviser.app.feature.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.Tone
import com.otoviser.app.feature.market.InboxRepository
import com.otoviser.app.feature.market.NotificationDto
import com.otoviser.app.feature.market.NotificationType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NotificationsUiState(val items: List<NotificationDto>? = null, val error: String? = null)

/** Loads the list, then marks everything read; the dots stay on screen until the next visit. */
class NotificationsViewModel(private val repository: InboxRepository) : ViewModel() {

    private val _state = MutableStateFlow(NotificationsUiState())
    val state: StateFlow<NotificationsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safeCall { repository.notifications() }
                .onSuccess { list ->
                    _state.value = NotificationsUiState(items = list)
                    if (list.any { !it.read }) safeCall { repository.markAllRead() }
                }
                .onFailure { _state.value = NotificationsUiState(error = it.userMessage()) }
        }
    }
}

private fun NotificationType.look(): Pair<androidx.compose.ui.graphics.vector.ImageVector, Tone> = when (this) {
    NotificationType.BOOKING_REQUESTED -> AppIcons.Appointment to AppColors.Violet
    NotificationType.BOOKING_CONFIRMED -> AppIcons.Approve to AppColors.Violet
    NotificationType.BOOKING_REJECTED, NotificationType.BOOKING_CANCELLED -> AppIcons.Reject to AppColors.Red
    NotificationType.BOOKING_COMPLETED -> AppIcons.Check to AppColors.Green
    NotificationType.BOOKING_REMINDER -> AppIcons.Time to AppColors.Amber
    NotificationType.NEW_MESSAGE -> AppIcons.Messages to AppColors.Blue
    NotificationType.NEW_REVIEW -> AppIcons.Star to AppColors.Amber
    NotificationType.INSPECTION_DUE -> AppIcons.Inspection to AppColors.Teal
    NotificationType.MAINTENANCE_DUE -> AppIcons.Maintenance to AppColors.Teal
    NotificationType.NEW_QUOTE_REQUEST, NotificationType.NEW_OFFER -> AppIcons.Receipt to AppColors.Violet
    NotificationType.OFFER_ACCEPTED -> AppIcons.Approve to AppColors.Green
    NotificationType.VERIFICATION_APPROVED -> AppIcons.VerifiedFill to AppColors.Blue
    NotificationType.VERIFICATION_REJECTED -> AppIcons.Verified to AppColors.Red
    NotificationType.ADMIN_NOTICE -> AppIcons.Info to AppColors.Violet
    NotificationType.REVIEW_REPLY -> AppIcons.Message to AppColors.Amber
    NotificationType.CAMPAIGN -> AppIcons.Campaign to AppColors.Violet
    NotificationType.REVIEW_REMINDER -> AppIcons.Star to AppColors.Amber
    NotificationType.UNKNOWN -> AppIcons.Notifications to AppColors.Grey
}

private val QUOTE_TYPES = setOf(NotificationType.NEW_QUOTE_REQUEST, NotificationType.NEW_OFFER, NotificationType.OFFER_ACCEPTED)

@Composable
fun NotificationsScreen(
    viewModel: NotificationsViewModel,
    onBack: () -> Unit,
    onOpenBooking: (Long) -> Unit,
    onOpenQuotes: () -> Unit,
    onOpenVehicles: () -> Unit = {},
    onOpenCampaign: (Long) -> Unit = {},
    /** A message without a booking ("Soru sor") opens the Messages tab. */
    onOpenMessages: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AppScreen(title = "Bildirimler", onBack = onBack) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            val items = state.items
            when {
                state.error != null -> item { ErrorText(state.error) }
                items == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                items.isEmpty() -> item {
                    EmptyState("Bildirim yok", "Randevu ve mesaj bildirimleri burada görünür.", icon = AppIcons.Notifications)
                }
                else -> items(items, key = { it.id }) { notification ->
                    val (icon, tone) = notification.type.look()
                    val open: (() -> Unit)? = when {
                        notification.bookingId != null -> { { onOpenBooking(notification.bookingId) } }
                        notification.campaignId != null -> { { onOpenCampaign(notification.campaignId) } }
                        notification.type in QUOTE_TYPES -> onOpenQuotes
                        notification.type == NotificationType.NEW_MESSAGE -> onOpenMessages
                        notification.type == NotificationType.MAINTENANCE_DUE || notification.type == NotificationType.INSPECTION_DUE -> onOpenVehicles
                        else -> null
                    }
                    AppCard(onClick = open) {
                        Row(verticalAlignment = Alignment.Top) {
                            IconTile(icon, tone, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(notification.title, style = MaterialTheme.typography.titleMedium)
                                Text(notification.body, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                                Text(formatInstantDay(notification.createdAt), color = AppColors.Muted,
                                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                            }
                            if (!notification.read) {
                                Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(AppColors.Accent))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Bell for screen headers; shows the unread count and checks again every 20 seconds while visible. */
@Composable
fun NotificationBell(repository: InboxRepository, onClick: () -> Unit) {
    var count by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            safeCall { repository.unreadCount() }.onSuccess { count = it }
            delay(20_000)
        }
    }
    Box {
        IconButton(onClick = onClick) { Icon(AppIcons.Notifications, contentDescription = "Bildirimler") }
        if (count > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = 4.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(AppColors.Red.content),
            ) {
                Text(if (count > 9) "9+" else count.toString(), color = AppColors.Surface, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
