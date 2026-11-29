package com.otoviser.app.feature.account

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.otoviser.app.core.ui.AppCard
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.core.ui.AppScreen
import com.otoviser.app.core.ui.CardDivider
import com.otoviser.app.core.ui.ConfirmDialog
import com.otoviser.app.core.ui.IconListRow
import com.otoviser.app.core.ui.IconTile
import com.otoviser.app.core.ui.ItemSpacing
import com.otoviser.app.core.ui.ScreenPadding
import com.otoviser.app.core.ui.StatusChip
import com.otoviser.app.feature.auth.AuthRepository
import com.otoviser.app.feature.auth.UserDto
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(
    user: UserDto,
    authRepository: AuthRepository,
    onChangePassword: () -> Unit,
    onOpenVehicles: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenQuotes: () -> Unit,
    onOpenCampaigns: () -> Unit,
    onDeleteAccount: () -> Unit,
    /** Customers open Hesabım from their initials, so it gets a back arrow; businesses have it as a tab. */
    onBack: (() -> Unit)? = null,
    /** "Hesap ve güvenlik": password and account deletion. */
    onOpenSecurity: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onReportProblem: () -> Unit = {},
    onOpenStaff: () -> Unit = {},
    onOpenReviews: () -> Unit = {},
    onOpenCustomers: () -> Unit = {},
    marketRepository: com.otoviser.app.feature.market.MarketRepository? = null,
) {
    val scope = rememberCoroutineScope()
    var confirmSignOut by remember { mutableStateOf(false) }

    AppScreen(title = "Hesabım", onBack = onBack) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(if (user.isProvider) AppIcons.Business else AppIcons.Account, AppColors.Violet, size = 52.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(user.fullName, style = MaterialTheme.typography.titleLarge)
                            Text(user.email, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
                            user.phone?.let { Text(it, color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium) }
                        }
                        StatusChip(user.role.label, if (user.isProvider) AppColors.Teal else AppColors.Violet)
                    }
                }
            }
            // Customer-only shortcuts; a business's tools live in "İşletmem".
            if (!user.isProvider) {
                item {
                    AppCard(contentPadding = com.otoviser.app.core.ui.MenuCardPadding) {
                        IconListRow(AppIcons.Vehicle, AppColors.Blue, "Araçlarım", onClick = onOpenVehicles,
                            subtitle = "Plaka, kilometre ve muayene tarihi")
                        CardDivider()
                        IconListRow(AppIcons.Favorite, AppColors.Red, "Favorilerim", onClick = onOpenFavorites,
                            subtitle = "Kaydettiğiniz işletmeler")
                        CardDivider()
                        IconListRow(AppIcons.Receipt, AppColors.Teal, "Teklif isteklerim", onClick = onOpenQuotes,
                            subtitle = "Gelen fiyat teklifleri")
                    }
                }
            }
            item { com.otoviser.app.core.ui.SectionLabel("Ayarlar") }
            item {
                AppCard(contentPadding = com.otoviser.app.core.ui.MenuCardPadding) {
                    IconListRow(AppIcons.Security, AppColors.Blue, "Hesap ve güvenlik", onClick = onOpenSecurity,
                        subtitle = "Şifre, cihazlar, hesabı silme")
                    if (!user.isProvider) {
                        marketRepository?.let { repository ->
                            CardDivider()
                            Column(Modifier.padding(vertical = 8.dp)) {
                                com.otoviser.app.feature.campaigns.CampaignConsentRow(repository)
                            }
                        }
                    }
                }
            }
            item { com.otoviser.app.core.ui.SectionLabel("Destek") }
            item {
                AppCard(contentPadding = com.otoviser.app.core.ui.MenuCardPadding) {
                    IconListRow(AppIcons.Help, AppColors.Blue, "Yardım merkezi", onClick = onOpenHelp,
                        subtitle = "Sık sorulan sorular")
                    CardDivider()
                    IconListRow(AppIcons.Bug, AppColors.Red, "Sorun bildir", onClick = onReportProblem,
                        subtitle = "Hata, şikayet ya da öneri gönderin")
                }
            }
            // Signing out is easy to undo, so it stays one tap away at the bottom, on its own.
            item {
                AppCard(contentPadding = com.otoviser.app.core.ui.MenuCardPadding) {
                    IconListRow(AppIcons.SignOut, AppColors.Red, "Çıkış yap", onClick = { confirmSignOut = true })
                }
            }
        }
    }

    if (confirmSignOut) {
        ConfirmDialog(
            title = "Çıkış yapılsın mı?",
            message = "Tekrar girmek için e-posta ve şifreniz gerekecek.",
            confirmLabel = "Çıkış yap",
            onConfirm = {
                confirmSignOut = false
                scope.launch { authRepository.logout() }
            },
            onDismiss = { confirmSignOut = false },
        )
    }
}

/**
 * "Hesap ve güvenlik": who is signed in, the password, and — last, set apart and in red — deleting the account. Easy
 * to find, as app stores require, but never next to everyday actions.
 */
@Composable
fun AccountSecurityScreen(
    user: UserDto,
    onBack: () -> Unit,
    onChangePassword: () -> Unit,
    onDeleteAccount: () -> Unit,
    onOpenDevices: () -> Unit = {},
) {
    AppScreen(title = "Hesap ve güvenlik", onBack = onBack) {
        LazyColumn(contentPadding = ScreenPadding, verticalArrangement = ItemSpacing) {
            item { com.otoviser.app.core.ui.SectionLabel("Hesap bilgileri") }
            item {
                AppCard {
                    com.otoviser.app.core.ui.KeyValueRow("Ad soyad", user.fullName)
                    com.otoviser.app.core.ui.KeyValueRow("E-posta", user.email)
                    user.phone?.let { com.otoviser.app.core.ui.KeyValueRow("Telefon", it) }
                    com.otoviser.app.core.ui.KeyValueRow("Hesap türü", user.role.label)
                }
            }
            item { com.otoviser.app.core.ui.SectionLabel("Güvenlik") }
            item {
                AppCard(contentPadding = com.otoviser.app.core.ui.MenuCardPadding) {
                    IconListRow(AppIcons.Password, AppColors.Amber, "Şifre değiştir", onClick = onChangePassword,
                        subtitle = "E-postanıza gelen kodla")
                    com.otoviser.app.core.ui.CardDivider()
                    IconListRow(AppIcons.DeviceMobile, AppColors.Blue, "Oturum açık cihazlar", onClick = onOpenDevices,
                        subtitle = "Diğer cihazlardan çıkış yapın")
                }
            }
            item { com.otoviser.app.core.ui.SectionLabel("Hesabı kapat") }
            item {
                AppCard(contentPadding = com.otoviser.app.core.ui.MenuCardPadding) {
                    IconListRow(AppIcons.DeleteAccount, AppColors.Red, "Hesabımı sil", onClick = onDeleteAccount,
                        subtitle = if (user.isProvider) "Kişisel bilgileriniz silinir, işletmeniz yayından kalkar"
                        else "Kişisel bilgileriniz kalıcı olarak silinir")
                }
            }
        }
    }
}

/** The signed-in customer's initials in a small circle; opens Hesabım. */
@Composable
fun ProfileButton(user: UserDto, onClick: () -> Unit) {
    val initials = user.fullName.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.padding(start = 4.dp, end = 8.dp).size(34.dp)
            .clip(androidx.compose.foundation.shape.CircleShape).background(AppColors.Violet.container)
            .clickable(onClick = onClick),
    ) {
        Text(initials, color = AppColors.AccentText, style = MaterialTheme.typography.labelLarge)
    }
}
