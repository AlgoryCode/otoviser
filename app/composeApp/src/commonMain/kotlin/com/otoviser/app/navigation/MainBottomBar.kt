package com.otoviser.app.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import kotlin.reflect.KClass

/** Tabs of the bottom bar; any other screen is a detail screen with its own back button. */
enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    val label: String,
    val icon: ImageVector,
) {
    EXPLORE(ExploreRoute, ExploreRoute::class, "Keşfet", AppIcons.Explore),
    DEALS(DealsRoute, DealsRoute::class, "Fırsatlar", AppIcons.Campaign),
    MY_BOOKINGS(MyBookingsRoute, MyBookingsRoute::class, "Randevular", AppIcons.Appointment),
    REQUESTS(RequestsRoute, RequestsRoute::class, "Talepler", AppIcons.Requests),
    REPORTS(ReportsRoute, ReportsRoute::class, "Raporlar", AppIcons.Chart),
    MESSAGES(ConversationsRoute, ConversationsRoute::class, "Mesajlar", AppIcons.Messages),
    BUSINESS(BusinessProfileRoute, BusinessProfileRoute::class, "İşletmem", AppIcons.Business),
    ACCOUNT(AccountRoute, AccountRoute::class, "Hesabım", AppIcons.Account);

    companion object {
        fun forRole(isProvider: Boolean): List<TopLevelDestination> =
            // Customers reach Hesabım from the avatar at the top of Keşfet; the middle of their bar is "Teklif al".
            if (isProvider) listOf(REQUESTS, REPORTS, MESSAGES, BUSINESS, ACCOUNT) else listOf(EXPLORE, DEALS, MY_BOOKINGS, MESSAGES)
    }
}

fun NavDestination?.topLevelDestination(): TopLevelDestination? =
    this?.let { destination -> TopLevelDestination.entries.firstOrNull { destination.hasRoute(it.routeClass) } }

/**
 * Switches tabs the usual way: one copy of each tab on the stack, each keeping its scroll and state. The start tab
 * (Keşfet / Talepler) is the root of the stack itself, so going back to it just drops what was opened on top
 * (e.g. Hesabım from the avatar); restoring a saved stack there would bring that screen straight back.
 */
fun NavHostController.navigateToTab(tab: TopLevelDestination) {
    val start = graph.findStartDestination()
    if (start.hasRoute(tab.routeClass)) {
        popBackStack(start.id, inclusive = false)
        return
    }
    navigate(tab.route) {
        popUpTo(start.id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Flat bar matching the cards: white with a thin grey top line and no shadow. */
@Composable
fun MainBottomBar(
    current: TopLevelDestination,
    tabs: List<TopLevelDestination>,
    onSelect: (TopLevelDestination) -> Unit,
    badges: Map<TopLevelDestination, Long> = emptyMap(),
    /** A raised round button in the middle of the bar (customers: "Teklif al"); `null` = plain tabs. */
    centerAction: CenterAction? = null,
) {
    Box(Modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = AppColors.Line)
        NavigationBar(containerColor = AppColors.Surface, tonalElevation = 0.dp) {
            tabs.forEachIndexed { index, tab ->
                if (centerAction != null && index == tabs.size / 2) {
                    // Room for the raised button; its label sits where the others' labels are.
                    Box(Modifier.weight(1f).height(80.dp).clickable(onClick = centerAction.onClick), contentAlignment = Alignment.BottomCenter) {
                        Text(centerAction.label, color = AppColors.Ink, maxLines = 1, softWrap = false,
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                            modifier = Modifier.padding(bottom = 16.dp))
                    }
                }
                NavigationBarItem(
                    selected = tab == current,
                    onClick = { onSelect(tab) },
                    icon = {
                        val count = badges[tab] ?: 0
                        BadgedBox(badge = {
                            if (count > 0) Badge(containerColor = AppColors.Red.content) { Text(if (count > 9) "9+" else count.toString()) }
                        }) { Icon(tab.icon, contentDescription = null) }
                    },
                    // No extra letter spacing and one line: "Randevular" otherwise wraps on iOS.
                    label = { Text(tab.label, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AppColors.AccentText,
                        selectedTextColor = AppColors.AccentText,
                        indicatorColor = AppColors.Violet.container,
                        unselectedIconColor = AppColors.Muted,
                        unselectedTextColor = AppColors.Muted,
                    ),
                )
            }
        }
    }
        centerAction?.let { action ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.align(Alignment.TopCenter).offset(y = (-14).dp).size(56.dp)
                    .shadow(6.dp, CircleShape).clip(CircleShape).background(AppColors.Accent).clickable(onClick = action.onClick),
            ) {
                Icon(action.icon, contentDescription = action.label, tint = AppColors.Surface, modifier = Modifier.size(26.dp))
            }
        }
    }
}

/** The bar's raised middle button. */
class CenterAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)
