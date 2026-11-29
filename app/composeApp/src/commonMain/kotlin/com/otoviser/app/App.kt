package com.otoviser.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.otoviser.app.core.network.safeCall
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.OtoViserTheme
import com.otoviser.app.feature.auth.AuthScreen
import com.otoviser.app.feature.auth.AuthViewModel
import com.otoviser.app.feature.auth.UserDto
import com.otoviser.app.navigation.AppNavHost
import com.otoviser.app.navigation.MainBottomBar
import com.otoviser.app.navigation.TopLevelDestination
import com.otoviser.app.navigation.navigateToTab
import com.otoviser.app.navigation.topLevelDestination

@Composable
/** @param onSignedIn platform hook run once per sign-in, e.g. to ask for notification permission */
fun App(container: AppContainer, onSignedIn: () -> Unit = {}) {
    OtoViserTheme {
        // Brand splash for a moment at start-up, fading into the app.
        var splash by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(1_200)
            splash = false
        }
        Box(Modifier.fillMaxSize().background(AppColors.Base)) {
            val session by container.sessionManager.session.collectAsStateWithLifecycle()
            val user = session?.user
            if (user == null) {
                AuthScreen(viewModel { AuthViewModel(container.authRepository, container.sessionManager) })
            } else if (user.needsEmailVerification) {
                key(user.id) {
                    com.otoviser.app.feature.auth.EmailVerificationScreen(
                        viewModel(key = "verify-${user.id}") { com.otoviser.app.feature.auth.EmailVerificationViewModel(container.authRepository, user.email) },
                    )
                }
            } else {
                // A different account gets a fresh navigation graph, so no screen of the previous one survives.
                key(user.id) {
                    // Tell the backend which phone to push to, and let the platform ask for permission.
                    LaunchedEffect(Unit) {
                        onSignedIn()
                        container.pushRegistrar.register()
                    }
                    MainShell(container, user)
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = splash,
                enter = androidx.compose.animation.EnterTransition.None,
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(300)),
            ) { com.otoviser.app.core.ui.SplashScreen() }
        }
    }
}

/** Navigation host with the bottom bar, shown only on the top-level tabs; customers and businesses get different tabs. */
@Composable
private fun MainShell(container: AppContainer, user: UserDto) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentTab = backStackEntry?.destination.topLevelDestination()
    // Unread messages on the Messages tab, checked again every 15 seconds and on every tab change.
    var unreadMessages by remember { mutableLongStateOf(0L) }
    var quoteSheet by remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(currentTab) {
        while (true) {
            safeCall { container.inboxRepository.unreadMessages() }.onSuccess { unreadMessages = it }
            delay(15_000)
        }
    }

    Column {
        val contentModifier = if (currentTab != null) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier
        Box(contentModifier.weight(1f).fillMaxWidth()) {
            AppNavHost(navController = navController, container = container, user = user)
        }
        if (currentTab != null) {
            MainBottomBar(
                current = currentTab,
                tabs = TopLevelDestination.forRole(user.isProvider),
                onSelect = navController::navigateToTab,
                badges = mapOf(TopLevelDestination.MESSAGES to unreadMessages),
                centerAction = if (user.isProvider) null else com.otoviser.app.navigation.CenterAction(
                    "Teklif al", com.otoviser.app.core.ui.AppIcons.Receipt, onClick = { quoteSheet = true }),
            )
        }
    }
    if (quoteSheet) {
        QuoteStartSheet(
            onDismiss = { quoteSheet = false },
            onStart = { start ->
                quoteSheet = false
                navController.navigate(com.otoviser.app.navigation.QuoteFormRoute(start = start))
            },
        )
    }
}

/** "Teklif al": start with a photo of the problem, or by writing it down. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun QuoteStartSheet(onDismiss: () -> Unit, onStart: (String?) -> Unit) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            androidx.compose.material3.Text("Teklif al", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            androidx.compose.material3.Text(
                "Sorunu anlatın; şehrinizdeki işletmeler fiyat göndersin, uygun olanı seçin.",
                color = AppColors.Muted, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            com.otoviser.app.core.ui.AppCard(contentPadding = com.otoviser.app.core.ui.MenuCardPadding) {
                com.otoviser.app.core.ui.IconListRow(com.otoviser.app.core.ui.AppIcons.Camera, AppColors.Teal, "Fotoğraf çek",
                    onClick = { onStart("CAMERA") }, subtitle = "Arızayı ya da hasarı çekin, sonra anlatın")
                com.otoviser.app.core.ui.CardDivider()
                com.otoviser.app.core.ui.IconListRow(com.otoviser.app.core.ui.AppIcons.Photo, AppColors.Teal, "Galeriden seç",
                    onClick = { onStart("GALLERY") }, subtitle = "Daha önce çektiğiniz bir fotoğrafla başlayın")
                com.otoviser.app.core.ui.CardDivider()
                com.otoviser.app.core.ui.IconListRow(com.otoviser.app.core.ui.AppIcons.Edit, AppColors.Teal, "Yazarak anlat",
                    onClick = { onStart(null) }, subtitle = "Fotoğrafsız, yalnızca açıklamayla")
            }
        }
    }
}
