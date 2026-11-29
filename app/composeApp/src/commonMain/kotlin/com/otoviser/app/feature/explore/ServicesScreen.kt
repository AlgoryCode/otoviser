package com.otoviser.app.feature.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.otoviser.app.core.format.Cities
import com.otoviser.app.core.format.turkishLowercase
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.EmptyState
import com.otoviser.app.core.ui.ErrorText
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.PrimaryButton
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.SelectField
import com.otoviser.app.core.ui.SecondaryButton
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.core.ui.Tone
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.slotLabel
import com.otoviser.app.feature.market.BusinessPhoto
import com.otoviser.app.feature.market.BusinessPhotoCache
import com.otoviser.app.feature.market.FavoriteButton
import com.otoviser.app.feature.market.RatingLabel
import com.otoviser.app.feature.market.ServiceCategory
import com.otoviser.app.feature.market.ratingLabel
import com.otoviser.app.core.ui.IconTile
import kotlinx.datetime.daysUntil
import androidx.compose.runtime.LaunchedEffect
import com.otoviser.app.feature.market.SortOption
import com.otoviser.app.feature.market.SortChoice
import com.otoviser.app.feature.market.ExploreFilters

/**
 * "Servisleri keşfet": every business search lives here, apart from the personal Keşfet home.
 * The city and the everyday filters are chips on top, so what is applied is always in sight; sorting, price and
 * "onaylı" sit in the filter sheet. The same results show as a list or on the map.
 */
@Composable
fun ServicesScreen(
    viewModel: ServicesViewModel,
    photos: BusinessPhotoCache,
    onOpenBusiness: (Long) -> Unit,
    onBack: () -> Unit,
    startOnMap: Boolean = false,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showFilters by remember { mutableStateOf(false) }
    var pickCity by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    var mapMode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(startOnMap) }
    val provinces = com.otoviser.app.core.location.rememberProvinceResolver()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // The first, automatic position check stays silent; later ones (distance order) report problems.
    var autoLocating by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val locator = com.otoviser.app.core.location.rememberLocationRequester { point, error ->
        if (autoLocating) {
            autoLocating = false
            scope.launch { viewModel.onAutoPosition(point, point?.let { provinces.provinceAt(it) }) }
        } else {
            viewModel.onPosition(point, error)
        }
    }
    // On opening: where the customer is decides the city and puts the nearest businesses first.
    LaunchedEffect(Unit) {
        if (state.position == null && state.city == null) {
            autoLocating = true
            locator.request()
        }
    }
    // Distance order asks for the phone's position once.
    LaunchedEffect(state.needsPosition) { if (state.needsPosition && !autoLocating) locator.request() }
    val filters = state.filters

    AppScreen(title = "Servisler", onBack = onBack) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                label = "İşletme ya da ilçe ara",
                leadingIcon = AppIcons.Search,
                modifier = Modifier.fillMaxWidth(),
            )
            // Filtrele and Sırala side by side, same size: the two ways to shape the list.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolButton(
                    icon = AppIcons.Filter, label = "Filtrele", active = filters.chosenCount > 0,
                    badge = filters.chosenCount.takeIf { it > 0 }?.toString(),
                    onClick = { showFilters = true }, modifier = Modifier.weight(1f),
                )
                val choice = filters.sortChoice
                ToolButton(
                    icon = AppIcons.Sort, label = if (choice == SortChoice.NAME_ASC) "Sırala" else "Sırala · ${choice.short}",
                    active = choice != SortChoice.NAME_ASC,
                    onClick = { showSort = true }, modifier = Modifier.weight(1f),
                )
            }
        }
        // The city stays put on the left; what is selected lines up beside it and scrolls. Everything else is
        // chosen in the filter sheet, so this row only ever shows what is on.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 6.dp, bottom = 6.dp),
        ) {
            CityChip(state.city, onClick = { pickCity = true })
            val selected = selectedFilters(filters, viewModel)
            if (selected.isEmpty()) {
                Text(if (state.cityFromLocation) "Konumunuza göre, en yakın önce" else "Filtre seçilmedi",
                    color = AppColors.Muted, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 12.dp, top = 6.dp))
            } else {
                Box(Modifier.padding(start = 10.dp, top = 6.dp).width(1.dp).height(24.dp).background(AppColors.Line))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f).horizontalScroll(androidx.compose.foundation.rememberScrollState())
                        .padding(start = 6.dp, end = 20.dp),
                ) {
                    selected.forEach { (label, remove) ->
                        FilterOption(label, selected = true, onClick = { showFilters = true }, onRemove = remove)
                    }
                }
            }
        }
        state.locationError?.let {
            Text(it, color = AppColors.Danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
            Text(
                state.businesses?.let { "${it.size} işletme" } ?: "Aranıyor…",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            ListMapSwitch(mapMode, onChange = { mapMode = it })
        }

        if (mapMode) {
            ExploreMap(
                businesses = state.businesses.orEmpty(),
                position = state.position,
                photos = photos,
                onOpenBusiness = onOpenBusiness,
                onToggleFavorite = viewModel::toggleFavorite,
                onLocate = locator::request,
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().weight(1f),
            )
        } else {
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            // New results in a new order (city from the position, another sort, a filter) start again from the top;
            // a favourite heart changes no order, so it leaves the list where it is.
            val order = state.businesses?.map { it.id }
            LaunchedEffect(order) { if (order != null) listState.scrollToItem(0) }
            LazyColumn(state = listState, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp), verticalArrangement = ItemSpacing) {
                val businesses = state.businesses
                when {
                    state.error != null -> item { ErrorText(state.error) }
                    businesses == null -> item { Text("Yükleniyor…", color = AppColors.Muted) }
                    businesses.isEmpty() -> item {
                        // Only "coming soon" services chosen: say so instead of "nothing found".
                        val upcoming = state.categories.singleOrNull()?.takeIf { it.phase > 1 }
                        EmptyState(
                            title = if (upcoming != null) "${upcoming.label} yakında" else "İşletme bulunamadı",
                            description = if (upcoming != null) {
                                "Bu hizmet alanı ${upcoming.phase}. aşamada OtoViser'a eklenecek."
                            } else {
                                "Aramayı ya da filtreleri değiştirerek tekrar deneyin."
                            },
                            icon = upcoming?.icon ?: AppIcons.Business,
                        )
                    }
                    else -> items(businesses, key = { it.id }) { business ->
                        BusinessCard(business, photos, onClick = { onOpenBusiness(business.id) },
                            onToggleFavorite = { viewModel.toggleFavorite(business) })
                    }
                }
            }
        }
    }

    if (pickCity) {
        CityDialog(current = state.city, onDismiss = { pickCity = false }, onPick = { city ->
            pickCity = false
            viewModel.applyFilters(filters.copy(city = city))
        })
    }
    if (showSort) {
        SortSheet(filters.sortChoice, onPick = { viewModel.setSort(it); showSort = false }, onDismiss = { showSort = false })
    }
    if (showFilters) {
        FilterSheet(
            filters = filters,
            onApply = { viewModel.applyFilters(it); showFilters = false },
            onDismiss = { showFilters = false },
        )
    }
}

/** Everything chosen in the filter sheet (the city and the order have their own controls): the number on the filter button. */
private val ExploreFilters.chosenCount: Int
    get() = count - (if (city != null) 1 else 0)

/** The applied filters, in the order the sheet lists them, each with how to take it off. */
private fun selectedFilters(filters: ExploreFilters, viewModel: ServicesViewModel): List<Pair<String, () -> Unit>> = buildList {
    filters.categories.sortedBy { it.ordinal }.forEach { c -> add(c.label to { viewModel.removeCategory(c) }) }
    if (filters.openNow) add("Şu an açık" to { viewModel.toggleOpenNow() })
    if (filters.verifiedOnly) add("Onaylı" to { viewModel.clearVerified() })
    filters.priceLabel?.let { add(it to { viewModel.clearPrice() }) }
}

/**
 * One look for every filter, on the screen and in the sheet: selected ones are red with a small × on the top-right
 * corner. [onRemove] is what the × does (by default the same as tapping the chip, which toggles it in the sheet);
 * on the screen the chip opens the sheet and only the × removes, so scrolling never takes a filter off by accident.
 * [removable] = false for a choice that cannot be "off" (the default "Ada göre" order).
 */
@Composable
private fun FilterOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit = onClick,
    removable: Boolean = true,
) {
    val red = AppColors.Red
    Box(Modifier.padding(top = 6.dp, end = 6.dp)) {
        Text(
            label,
            color = if (selected) red.content else AppColors.Ink,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.height(34.dp).clip(RoundedCornerShape(8.dp))
                .background(if (selected) red.container else AppColors.Surface)
                .border(1.dp, if (selected) red.content.copy(alpha = 0.45f) else AppColors.Line, RoundedCornerShape(8.dp))
                .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        )
        if (selected && removable) {
            // 28dp touch area around the 18dp badge, so the × is easy to hit.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 11.dp, y = (-11).dp).size(28.dp).clip(CircleShape)
                    .clickable(onClick = onRemove),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(18.dp).clip(CircleShape).background(red.content).border(1.5.dp, AppColors.Surface, CircleShape),
                ) {
                    Icon(AppIcons.Close, contentDescription = "$label filtresini kaldır", tint = AppColors.Surface, modifier = Modifier.size(10.dp))
                }
            }
        }
    }
}

/** The one place the city is chosen; "Tüm iller" when none. */
@Composable
private fun CityChip(city: String?, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 6.dp).height(32.dp).clip(RoundedCornerShape(8.dp))
            .background(if (city != null) AppColors.Teal.container else AppColors.Surface)
            .border(1.dp, if (city != null) AppColors.Teal.content else AppColors.Line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp),
    ) {
        Icon(AppIcons.Location, contentDescription = null, tint = AppColors.Teal.content, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(city ?: "Tüm iller", style = MaterialTheme.typography.labelLarge, color = AppColors.Ink)
        Icon(AppIcons.Expand, contentDescription = "İl seç", tint = AppColors.Muted, modifier = Modifier.padding(start = 2.dp).size(14.dp))
    }
}

/** Wide outlined button with an icon; tinted when something is applied, with an optional count badge. */
@Composable
private fun ToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier.height(44.dp).clip(RoundedCornerShape(12.dp))
            .background(if (active) AppColors.Violet.container else AppColors.Surface)
            .border(1.dp, if (active) AppColors.Accent else AppColors.Line, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = if (active) AppColors.AccentText else AppColors.Ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) AppColors.AccentText else AppColors.Ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        badge?.let {
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(20.dp).clip(CircleShape).background(AppColors.Accent), contentAlignment = Alignment.Center) {
                Text(it, color = AppColors.Surface, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** "Sırala" sheet: every order both ways, grouped by field; tapping one applies it at once. */
@Composable
private fun SortSheet(current: SortChoice, onPick: (SortChoice) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppColors.Surface,
    ) {
        Column(
            Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
        ) {
            Text("Sırala", style = MaterialTheme.typography.titleLarge)
            SortChoice.entries.groupBy { it.group }.forEach { (group, choices) ->
                Text(group, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 18.dp, bottom = 4.dp))
                choices.forEach { choice ->
                    val selected = choice == current
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onPick(choice) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                    ) {
                        Text(choice.label, style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) AppColors.AccentText else AppColors.Ink, modifier = Modifier.weight(1f))
                        // Radio-style mark: filled ring when chosen.
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(22.dp).clip(CircleShape)
                                .border(2.dp, if (selected) AppColors.Accent else AppColors.Line, CircleShape),
                        ) {
                            if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(AppColors.Accent))
                        }
                    }
                }
            }
        }
    }
}

/** Liste | Harita, as a two-part switch with words, so the map is hard to miss. */
@Composable
private fun ListMapSwitch(map: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, AppColors.Line, RoundedCornerShape(50)).background(AppColors.Surface),
    ) {
        SwitchPart("Liste", AppIcons.ListView, selected = !map, onClick = { onChange(false) })
        SwitchPart("Harita", AppIcons.Map, selected = map, onClick = { onChange(true) })
    }
}

@Composable
private fun SwitchPart(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) AppColors.Violet.container else AppColors.Surface)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) AppColors.AccentText else AppColors.Muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) AppColors.AccentText else AppColors.Muted)
    }
}

/** Bottom sheet with the filters; nothing changes until "Uygula", so the list reloads once. */
@Composable
private fun FilterSheet(
    filters: ExploreFilters,
    onApply: (ExploreFilters) -> Unit,
    onDismiss: () -> Unit,
) {
    var draftCategories by remember { mutableStateOf(filters.categories) }
    var draftOpenNow by remember { mutableStateOf(filters.openNow) }
    var draftVerified by remember { mutableStateOf(filters.verifiedOnly) }
    var draftMin by remember { mutableStateOf(filters.minPrice?.toString().orEmpty()) }
    var draftMax by remember { mutableStateOf(filters.maxPrice?.toString().orEmpty()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppColors.Surface,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
        ) {
            Text("Filtrele", style = MaterialTheme.typography.titleLarge)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Hizmet türü", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(if (draftCategories.isEmpty()) "Birden fazla seçebilirsiniz" else "${draftCategories.size} seçili",
                    color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ServiceCategory.entries.forEach { option ->
                    FilterOption(
                        label = if (option.phase > 1) "${option.label} · Yakında" else option.label,
                        selected = option in draftCategories,
                        onClick = { draftCategories = if (option in draftCategories) draftCategories - option else draftCategories + option },
                    )
                }
            }

            Text("Durum", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterOption("Şu an açık", selected = draftOpenNow, onClick = { draftOpenNow = !draftOpenNow })
                FilterOption("Sadece onaylı işletmeler", selected = draftVerified, onClick = { draftVerified = !draftVerified })
            }

            Text(if (draftCategories.isEmpty()) "Fiyat aralığı" else "Fiyat aralığı (seçili hizmetler)",
                style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(draftMin, { draftMin = it.filter(Char::isDigit).take(6) }, "En az", Modifier.weight(1f),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    suffix = "₺")
                AppTextField(draftMax, { draftMax = it.filter(Char::isDigit).take(6) }, "En çok", Modifier.weight(1f),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    suffix = "₺")
            }

            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = "Sıfırla",
                    onClick = {
                        draftCategories = emptySet()
                        draftOpenNow = false
                        draftVerified = false
                        draftMin = ""
                        draftMax = ""
                    },
                    tone = AppColors.Grey,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton("Uygula", onClick = { onApply(ExploreFilters(draftCategories, filters.city, draftOpenNow, draftVerified,
                    draftMin.toIntOrNull(), draftMax.toIntOrNull(), filters.sort, filters.descending)) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Small square photo on the left; name, rating, place and the first service beside it, a favourite heart on the right. */
@Composable
fun BusinessCard(business: BusinessDto, photos: BusinessPhotoCache, onClick: () -> Unit, onToggleFavorite: (() -> Unit)? = null) {
    AppCard(onClick = onClick, contentPadding = PaddingValues(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BusinessPhoto(business, photos, Modifier.size(88.dp).clip(RoundedCornerShape(12.dp)), iconSize = 28.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(business.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false))
                    if (business.verified) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedMark()
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RatingLabel(business)
                    Text("  ·  ", color = AppColors.Muted, style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (business.openNow) "Açık" else "Kapalı",
                        color = if (business.openNow) AppColors.Green.content else AppColors.Muted,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.Location, contentDescription = null, tint = AppColors.Muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(business.distanceLabel?.let { "$it · ${business.location}" } ?: business.location,
                        color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                business.nextFreeSlot?.let { slot ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.Appointment, contentDescription = null, tint = AppColors.AccentText, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${slot.slotLabel()} müsait", color = AppColors.AccentText,
                            style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    business.categories.firstOrNull()?.let { StatusChip(it.label, it.tone) }
                    if (business.categories.size > 1) StatusChip("+${business.categories.size - 1}")
                }
            }
            if (onToggleFavorite != null) {
                FavoriteButton(business.favorite, onToggleFavorite)
            } else {
                Icon(AppIcons.Next, contentDescription = null, tint = AppColors.Muted, modifier = Modifier.padding(end = 8.dp).size(18.dp))
            }
        }
    }
}

/** Blue seal shown next to the name of a business whose tax certificate OtoViser approved. */
@Composable
fun VerifiedMark(size: androidx.compose.ui.unit.Dp = 16.dp) {
    Icon(AppIcons.VerifiedFill, contentDescription = "Onaylı işletme", tint = AppColors.Blue.content, modifier = Modifier.size(size))
}


/** The city list with a search box on top (81 cities); "Tüm iller" clears the choice. */
@Composable
private fun CityDialog(current: String?, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    var query by remember { mutableStateOf("") }
    // Turkish-aware and accent-tolerant, so "izmir", "İzm" and "canakkale" all match.
    val needle = query.trim().searchKey()
    val cities = if (needle.isEmpty()) Cities else Cities.filter { it.searchKey().contains(needle) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        title = { Text("İl seçin", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                AppTextField(
                    value = query,
                    onValueChange = { query = it.take(20) },
                    label = "İl ara",
                    leadingIcon = AppIcons.Search,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.height(320.dp)) {
                    if (needle.isEmpty()) item { CityRow("Tüm iller", current == null) { onPick(null) } }
                    items(cities) { city -> CityRow(city, city == current) { onPick(city) } }
                    if (cities.isEmpty()) {
                        item { Text("Bu adla bir il yok.", color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat", color = AppColors.Muted) } },
    )
}

@Composable
private fun CityRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) AppColors.AccentText else AppColors.Ink,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
    )
}

/** Lowercase in Turkish with the accents dropped: what the city search compares. */
private fun String.searchKey(): String = turkishLowercase()
    .map { when (it) { 'ç' -> 'c'; 'ğ' -> 'g'; 'ı' -> 'i'; 'ö' -> 'o'; 'ş' -> 's'; 'ü' -> 'u'; 'â' -> 'a'; 'î' -> 'i'; 'û' -> 'u'; else -> it } }
    .joinToString("")
