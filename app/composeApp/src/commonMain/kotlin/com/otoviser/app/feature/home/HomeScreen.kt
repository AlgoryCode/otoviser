package com.otoviser.app.feature.home

import androidx.compose.foundation.background
import com.otoviser.app.resources.services_cover
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.otoviser.app.core.format.formattedShort
import com.otoviser.app.core.format.today
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.CardDivider
import com.otoviser.app.core.ui.IconListRow
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.MenuCardPadding
import com.otoviser.app.core.ui.PlateLabel
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.core.ui.Tone
import com.otoviser.app.feature.market.BookingDto
import com.otoviser.app.feature.market.BookingStatus
import com.otoviser.app.feature.market.CampaignDto
import com.otoviser.app.feature.market.MarketRepository
import com.otoviser.app.feature.market.ServiceCategory
import com.otoviser.app.feature.market.VehicleDto
import com.otoviser.app.feature.market.hhmm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

data class HomeUiState(
    val vehicles: List<VehicleDto>? = null,
    val bookings: List<BookingDto> = emptyList(),
    val campaigns: List<CampaignDto> = emptyList(),
)

/** What Keşfet shows about the customer: cars, bookings, and the running campaigns for the announcement cards. */
class HomeViewModel(private val repository: MarketRepository) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    /** Called each time Keşfet shows, so a car added or a booking made a moment ago is already there. */
    fun load() {
        viewModelScope.launch {
            safeCall { repository.vehicles() }.onSuccess { list -> _state.update { it.copy(vehicles = list) } }
        }
        viewModelScope.launch {
            safeCall { repository.myBookings() }.onSuccess { list -> _state.update { it.copy(bookings = list) } }
        }
        viewModelScope.launch {
            safeCall { repository.campaigns(null) }.onSuccess { list -> _state.update { it.copy(campaigns = list) } }
        }
    }
}

/**
 * Keşfet: the customer's own page. On top the way into every business ("Servisleri keşfet"), then what needs
 * attention (Hatırlatmalar), their cars with inspection / service state and the last garage, and announcement cards.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    userName: String,
    onOpenServices: (category: ServiceCategory?, map: Boolean) -> Unit,
    onOpenBooking: (Long) -> Unit,
    onOpenVehicles: () -> Unit,
    onAddVehicle: () -> Unit,
    onRebook: (BookingDto) -> Unit,
    onOpenCampaign: (Long) -> Unit,
    onRequestQuote: () -> Unit,
    actions: @Composable () -> Unit = {},
    onOpenQr: (vehicleId: Long) -> Unit = {},
    onOpenStory: (storyId: String, firstVehicleId: Long?) -> Unit = { _, _ -> },
    onOpenRoadside: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }
    val firstName = userName.trim().substringBefore(' ').ifBlank { null }

    AppScreen(title = firstName?.let { "Merhaba, $it" } ?: "Keşfet", actions = { actions() }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                ServicesEntry(onOpen = onOpenServices)
                Spacer(Modifier.height(12.dp))
                RoadsideEntry(onClick = onOpenRoadside)
            }

            StoriesSection(onOpen = { onOpenStory(it, state.vehicles?.firstOrNull()?.id) })

            Section("Hatırlatmalar", "Aracınız ve randevularınız") {
                Reminders(state, onOpenBooking = onOpenBooking, onFindFor = { onOpenServices(it, false) })
            }

            val vehicles = state.vehicles
            Section(
                "Araçlarım",
                if (vehicles.isNullOrEmpty()) "Muayene ve bakım zamanını takip edin" else "${vehicles.size} araç",
                action = if (vehicles.isNullOrEmpty()) null else "Yönet",
                onAction = onOpenVehicles,
                padded = false,
            ) {
                when {
                    vehicles == null -> Unit
                    vehicles.isEmpty() -> Column(Modifier.padding(horizontal = 20.dp)) {
                        AppCard(contentPadding = MenuCardPadding) {
                            IconListRow(AppIcons.Vehicle, AppColors.Blue, "Aracınızı ekleyin", onClick = onAddVehicle,
                                subtitle = "Muayene ve bakım zamanı gelince hatırlatalım")
                        }
                    }
                    else -> LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(vehicles, key = { it.id }) { vehicle ->
                            val last = state.bookings.filter { it.status == BookingStatus.COMPLETED && it.plate == vehicle.plate }
                                .maxByOrNull { it.date }
                            VehicleCard(vehicle, last, onClick = onOpenVehicles, onRebook = onRebook, onQr = { onOpenQr(vehicle.id) })
                        }
                        item { AddVehicleCard(onAddVehicle) }
                    }
                }
            }

            Section("Duyurular", "Fırsatlar ve OtoViser'dan haberler", padded = false) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.campaigns.take(5), key = { "c${it.id}" }) { campaign ->
                        val days = today().daysUntil(campaign.endsOn)
                        AnnouncementCard(
                            icon = AppIcons.Campaign, tone = AppColors.Violet,
                            tag = campaign.discountPercent?.let { "%$it indirim" } ?: "Fırsat",
                            title = campaign.title,
                            body = "${campaign.businessName} · ${campaign.businessLocation}",
                            footer = if (days <= 0) "Bugün bitiyor" else "$days gün kaldı",
                            onClick = { onOpenCampaign(campaign.id) },
                        )
                    }
                    item {
                        AnnouncementCard(
                            icon = AppIcons.Receipt, tone = AppColors.Teal, tag = "Teklif al",
                            title = "Fiyatları karşılaştırın",
                            body = "Sorununuzu bir kez anlatın, işletmeler size fiyat göndersin.",
                            footer = "Teklif iste", onClick = onRequestQuote,
                        )
                    }
                    item {
                        AnnouncementCard(
                            icon = AppIcons.Map, tone = AppColors.Blue, tag = "Yeni",
                            title = "Servisler artık haritada",
                            body = "Size en yakın işletmeleri haritada görün.",
                            footer = "Haritayı aç", onClick = { onOpenServices(null, true) },
                        )
                    }
                }
            }
        }
    }
}

/** A section: a clear title with a one-line explanation, space above, and an optional action on the right. */
@Composable
private fun Section(
    title: String,
    subtitle: String?,
    action: String? = null,
    onAction: () -> Unit = {},
    padded: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 20.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                subtitle?.let { Text(it, color = AppColors.Muted, style = MaterialTheme.typography.bodySmall) }
            }
            action?.let { TextButton(onClick = onAction) { Text(it, color = AppColors.AccentText) } }
        }
        Spacer(Modifier.height(12.dp))
        Column(if (padded) Modifier.padding(horizontal = 20.dp) else Modifier, content = content)
    }
}

/** The way into the business search: a tinted card with the main services and the map as one-tap shortcuts. */
@Composable
private fun ServicesEntry(onOpen: (ServiceCategory?, Boolean) -> Unit) {
    // One tap target: the whole card opens the business search.
    Column(
        Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppColors.Violet.container)
            .clickable { onOpen(null, false) }.padding(12.dp),
    ) {
        // Illustration (2000 × 857) sits at the bottom of a slightly taller white panel, which leaves a calm strip on
        // top for the title; the art's own white space continues it, so the text reads as written on the picture.
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2000f / 1180f)
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.Surface),
        ) {
            androidx.compose.foundation.Image(
                org.jetbrains.compose.resources.painterResource(com.otoviser.app.resources.Res.drawable.services_cover),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                alignment = Alignment.BottomCenter,
                modifier = Modifier.fillMaxSize(),
            )
            Column(Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 14.dp, end = 64.dp)) {
                Text("Servisleri keşfet", style = MaterialTheme.typography.titleLarge, color = AppColors.Ink)
                Text("İşletmeleri karşılaştırın, haritada görün", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(36.dp).clip(CircleShape)
                    .background(AppColors.Violet.container),
            ) {
                Icon(AppIcons.Next, contentDescription = null, tint = AppColors.AccentText, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private class Reminder(
    val icon: ImageVector,
    val tone: Tone,
    val title: String,
    val subtitle: String,
    val chip: Pair<String, Tone>?,
    val onClick: () -> Unit,
)

/**
 * Upcoming bookings, inspections and services due in 30 days (or late), and a finished job waiting for a review;
 * when nothing needs doing, a calm "all good" line so the section never looks broken.
 */
@Composable
private fun Reminders(state: HomeUiState, onOpenBooking: (Long) -> Unit, onFindFor: (ServiceCategory) -> Unit) {
    val today = today()
    val upcoming = state.bookings.filter { it.status.isActive && it.date >= today }
        .sortedWith(compareBy({ it.date }, { it.startTime })).take(2).map { b ->
            Reminder(
                AppIcons.Appointment, AppColors.Violet,
                "${dayLabel(b.date, today)} ${b.startTime.hhmm()}",
                "${b.category.label} · ${b.business.name}", b.status.label to b.status.tone,
            ) { onOpenBooking(b.id) }
        }
    val dues = state.vehicles.orEmpty().flatMap { v ->
        listOfNotNull(
            due(v.inspectionDue, today)?.let { days ->
                Reminder(AppIcons.Inspection, AppColors.Teal,
                    if (days < 0) "Muayene tarihi geçti" else "Muayeneye $days gün",
                    "${v.plate} · muayene için işletme bulun", lateOrSoon(days)) { onFindFor(ServiceCategory.INSPECTION) }
            },
            due(v.nextMaintenanceDate, today)?.let { days ->
                Reminder(AppIcons.Maintenance, AppColors.Blue,
                    if (days < 0) "Bakım zamanı geçti" else "Bakıma $days gün",
                    "${v.plate} · bakım için işletme bulun", lateOrSoon(days)) { onFindFor(ServiceCategory.MAINTENANCE) }
            },
        )
    }
    val review = state.bookings.filter { it.canBeReviewed }.maxByOrNull { it.date }?.let { b ->
        Reminder(AppIcons.Star, AppColors.Amber, "Hizmeti değerlendirin", "${b.business.name} · ${b.category.label}", null) {
            onOpenBooking(b.id)
        }
    }
    val all = upcoming + dues + listOfNotNull(review)

    AppCard(contentPadding = MenuCardPadding) {
        if (all.isEmpty()) {
            IconListRow(AppIcons.Check, AppColors.Green, "Her şey yolunda", onClick = null,
                subtitle = "Randevu, muayene ve bakım hatırlatmaları burada görünür")
        }
        all.forEachIndexed { index, r ->
            if (index > 0) CardDivider()
            IconListRow(r.icon, r.tone, r.title, onClick = r.onClick, subtitle = r.subtitle,
                trailing = r.chip?.let { (text, tone) -> { StatusChip(text, tone) } })
        }
    }
}

private fun due(date: LocalDate?, today: LocalDate): Int? = date?.let { today.daysUntil(it) }?.takeIf { it <= 30 }

private fun lateOrSoon(days: Int): Pair<String, Tone> = if (days < 0) "Gecikti" to AppColors.Red else "Yaklaşıyor" to AppColors.Amber

private fun dayLabel(date: LocalDate, today: LocalDate): String = when (today.daysUntil(date)) {
    0 -> "Bugün"
    1 -> "Yarın"
    else -> date.formattedShort()
}

/** A car: plate, inspection and service state at a glance, and the last garage with a one-tap rebooking. */
@Composable
private fun VehicleCard(vehicle: VehicleDto, last: BookingDto?, onClick: () -> Unit, onRebook: (BookingDto) -> Unit, onQr: () -> Unit) {
    AppCard(onClick = onClick, modifier = Modifier.width(280.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlateLabel(vehicle.plate)
            Spacer(Modifier.width(10.dp))
            Text(vehicle.description.orEmpty(), color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            // The car's windshield QR, one tap away.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.Violet.container).clickable(onClick = onQr),
            ) {
                Icon(AppIcons.QrCode, contentDescription = "Araç QR'ı", tint = AppColors.AccentText, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        DateLine(AppIcons.Inspection, "Muayene", vehicle.inspectionDue)
        Spacer(Modifier.height(8.dp))
        DateLine(AppIcons.Maintenance, "Bakım", vehicle.nextMaintenanceDate)
        if (last != null) {
            Spacer(Modifier.height(12.dp))
            CardDivider()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Son servis", color = AppColors.Muted, style = MaterialTheme.typography.labelMedium)
                    Text(last.business.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = { onRebook(last) }) { Text("Tekrar randevu", color = AppColors.AccentText) }
            }
        }
    }
}

@Composable
private fun DateLine(icon: ImageVector, label: String, date: LocalDate?) {
    val days = date?.let { today().daysUntil(it) }
    val (text, color) = when {
        date == null -> "Girilmedi" to AppColors.Muted
        days!! < 0 -> "Geçti" to AppColors.Red.content
        days <= 30 -> "$days gün kaldı" to AppColors.Amber.content
        else -> date.formattedShort() to AppColors.Ink
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = AppColors.Muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun AddVehicleCard(onClick: () -> Unit) {
    AppCard(onClick = onClick, modifier = Modifier.width(150.dp)) {
        IconTile(AppIcons.Add, AppColors.Blue)
        Spacer(Modifier.height(10.dp))
        Text("Araç ekle", style = MaterialTheme.typography.titleSmall)
        Text("Başka bir aracınızı da takip edin", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
    }
}

/** "Yol yardım · Çekici": the emergency way in, red so it is found in a hurry. */
@Composable
private fun RoadsideEntry(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppColors.Red.container)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(AppColors.Red.content),
        ) {
            Icon(AppIcons.Roadside, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Yol yardım · Çekici", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
            Text("Yolda mı kaldınız? En yakın çekiciyi tek dokunuşla arayın", color = AppColors.Muted,
                style = MaterialTheme.typography.bodySmall)
        }
        Icon(AppIcons.Next, contentDescription = null, tint = AppColors.Red.content, modifier = Modifier.size(20.dp))
    }
}

/**
 * "OtoViser'ı Keşfet": short Instagram-style stories about what the app does, as tall cards in a horizontal slider.
 * The compass next to the title is the Keşfet tab's own icon.
 */
@Composable
private fun StoriesSection(onOpen: (storyId: String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 20.dp)) {
            Text("OtoViser'ı Keşfet", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(8.dp))
            Icon(AppIcons.Explore, contentDescription = null, tint = StoryCardBrand, modifier = Modifier.size(22.dp))
        }
        Text(
            "Uygulamayı kısa hikâyelerle tanıyın",
            color = AppColors.Muted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(AppStories, key = { it.id }) { story -> StoryCard(story, onClick = { onOpen(story.id) }) }
        }
    }
}

private val StoryCardBrand = Color(0xFF6417F9)
private val StoryCardShape = RoundedCornerShape(18.dp)

/** A tall story card: the illustration (or a plain brand card with the story's icon), a ring and the title below. */
@Composable
private fun StoryCard(story: AppStory, onClick: () -> Unit) {
    Box(
        Modifier
            .width(168.dp)
            .height(256.dp)
            .clip(StoryCardShape)
            .background(if (story.cover != null) Color(0xFFEDE6FF) else StoryCardBrand)
            .clickable(onClick = onClick),
    ) {
        val cover = story.cover
        if (cover != null) {
            androidx.compose.foundation.Image(
                org.jetbrains.compose.resources.painterResource(cover),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                alignment = story.coverAlignment,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                story.icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.align(Alignment.Center).padding(bottom = 40.dp).size(68.dp),
            )
        }
        // Darkens only the bottom, so the white title reads on any illustration.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(116.dp)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color(0xB31E1033)))),
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(12.dp)
                .size(40.dp)
                .clip(CircleShape)
                .border(2.dp, StoryCardBrand, CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
                .background(Color.White),
        ) {
            Icon(story.icon, contentDescription = null, tint = StoryCardBrand, modifier = Modifier.size(18.dp))
        }
        Text(
            story.title,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 3,
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
        )
    }
}

/** Announcement card for the "Duyurular" row: a tag, a short headline, one line of detail and what tapping does. */
@Composable
private fun AnnouncementCard(
    icon: ImageVector,
    tone: Tone,
    tag: String,
    title: String,
    body: String,
    footer: String,
    onClick: () -> Unit,
) {
    AppCard(onClick = onClick, modifier = Modifier.width(250.dp).height(178.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tone, size = 36.dp)
            Spacer(Modifier.weight(1f))
            StatusChip(tag, tone)
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(body, color = AppColors.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(footer, color = AppColors.AccentText, style = MaterialTheme.typography.labelLarge)
            Icon(AppIcons.Next, contentDescription = null, tint = AppColors.AccentText, modifier = Modifier.padding(start = 2.dp).size(14.dp))
        }
    }
}
