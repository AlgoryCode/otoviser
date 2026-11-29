package com.otoviser.app.feature.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.feature.provider.BusinessFormFields
import com.otoviser.app.resources.Res
import com.otoviser.app.resources.logo_mark
import com.otoviser.app.resources.role_customer
import com.otoviser.app.resources.role_provider
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/*
 * Sign-in and sign-up in the OtoViser lilac: a flat lilac brand panel on top, a pale lilac page, the logo's violet
 * for the one filled button and focus, hairline fields. No gradients, glows or floating shapes.
 */
private val Brand = Color(0xFF6417F9)
private val Lilac = Color(0xFFECE4FF)
private val Paper = Color(0xFFF9F7FF)
private val Hairline = Color(0xFFE2DAF6)
private val Ink = AppColors.Ink
private val Muted = AppColors.Muted
private val Accent = Brand
private val PanelShape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
private val Radius = RoundedCornerShape(12.dp)
private val CardRadius = RoundedCornerShape(16.dp)
private val Gutter = 24.dp

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AuthScreen(viewModel: AuthViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val goBack = { viewModel.setMode(if (state.mode == AuthMode.VERIFY_EMAIL) AuthMode.LOGIN else AuthMode.WELCOME) }
    BackHandler(enabled = state.mode != AuthMode.WELCOME, onBack = goBack)

    Box(Modifier.fillMaxSize().background(Paper)) {
        AnimatedContent(
            targetState = state.mode,
            transitionSpec = {
                val forward = targetState != AuthMode.WELCOME
                (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { if (forward) it / 12 else -it / 12 }) togetherWith
                    fadeOut(tween(140))
            },
            label = "auth-mode",
        ) { mode ->
            if (mode == AuthMode.WELCOME) {
                Welcome(onSelect = viewModel::setMode)
            } else {
                FormPage(
                    onBack = goBack,
                    title = titleOf(mode),
                    subtitle = subtitleOf(mode),
                    compact = mode == AuthMode.LOGIN || mode == AuthMode.VERIFY_EMAIL,
                ) {
                    state.notice?.let { Notice(it, onDismiss = viewModel::dismissNotice) }
                    when (mode) {
                        AuthMode.LOGIN -> LoginForm(state, viewModel)
                        AuthMode.CUSTOMER_SIGNUP -> CustomerForm(state, viewModel)
                        AuthMode.PROVIDER_SIGNUP -> ProviderForm(state, viewModel)
                        AuthMode.VERIFY_EMAIL -> CodeForm(
                            code = state.code,
                            onCodeChange = viewModel::onCodeChange,
                            info = state.info,
                            error = state.error,
                            loading = state.isLoading,
                            resendIn = state.resendIn,
                            onConfirm = viewModel::submit,
                            onResend = viewModel::resendCode,
                        )
                        AuthMode.WELCOME -> Unit
                    }
                    if (mode != AuthMode.VERIFY_EMAIL) {
                        Spacer(Modifier.height(20.dp))
                        SwitchLink(mode, viewModel::setMode)
                    }
                }
            }
        }
    }
}

private fun titleOf(mode: AuthMode) = when (mode) {
    AuthMode.LOGIN -> "Giriş yapın"
    AuthMode.CUSTOMER_SIGNUP -> "Hesap oluşturun"
    AuthMode.PROVIDER_SIGNUP -> "İşletmenizi ekleyin"
    AuthMode.VERIFY_EMAIL -> "E-postanızı doğrulayın"
    AuthMode.WELCOME -> ""
}

private fun subtitleOf(mode: AuthMode) = when (mode) {
    AuthMode.LOGIN -> "Tekrar hoş geldiniz."
    AuthMode.CUSTOMER_SIGNUP -> "Servis bulun, teklif alın, randevunuzu takip edin."
    AuthMode.PROVIDER_SIGNUP -> "Müşteriler sizi bulsun, randevuları tek yerden yönetin."
    AuthMode.VERIFY_EMAIL -> "İşletme hesabınızı açmak için son adım."
    AuthMode.WELCOME -> ""
}

/** "OtoViser" in the logo's two colours. */
@Composable
private fun Wordmark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append("Oto")
                pushStyle(androidx.compose.ui.text.SpanStyle(color = Brand))
                append("Viser")
                pop()
            },
            style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
            color = Ink,
        )
    }
}

/**
 * First screen: a flat lilac brand panel (logo, one-line promise) filling the top, and below it, within thumb reach,
 * the two ways in and sign-in.
 */
@Composable
private fun Welcome(onSelect: (AuthMode) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(PanelShape).background(Lilac)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = Gutter)
                    .padding(top = 16.dp, bottom = 28.dp),
            ) {
                Spacer(Modifier.weight(0.55f))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(96.dp).clip(RoundedCornerShape(28.dp)).background(Color.White),
                ) {
                    Image(painterResource(Res.drawable.logo_mark), contentDescription = "OtoViser", modifier = Modifier.width(62.dp))
                }
                Spacer(Modifier.height(16.dp))
                Wordmark()
                Spacer(Modifier.height(28.dp))
                Text(
                    "Aracınız için\ndoğru servis.",
                    style = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.8).sp),
                    color = Ink,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Tamir, bakım ve muayene için işletmeleri karşılaştırın, randevunuzu birkaç dokunuşla alın.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Ink.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Service(AppIcons.Repair, "Tamir")
                    Service(AppIcons.Maintenance, "Bakım")
                    Service(AppIcons.Inspection, "Muayene")
                }
                Spacer(Modifier.weight(0.45f))
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = Gutter)
                .padding(top = 24.dp, bottom = 16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RoleCard(
                    image = Res.drawable.role_customer,
                    title = "Hizmet almak istiyorum",
                    text = "Servis bul, randevu al",
                    onClick = { onSelect(AuthMode.CUSTOMER_SIGNUP) },
                )
                RoleCard(
                    image = Res.drawable.role_provider,
                    title = "Hizmet vermek istiyorum",
                    text = "İşletmeni listele",
                    onClick = { onSelect(AuthMode.PROVIDER_SIGNUP) },
                )
            }
            Spacer(Modifier.height(14.dp))
            PrimaryAction("Giriş yap", onClick = { onSelect(AuthMode.LOGIN) })
        }
    }
}

@Composable
private fun Service(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Brand, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = Ink)
    }
}

/**
 * One way in: the illustration fills the card from the right (its art sits on the right half of a white canvas), the
 * title and a short line sit on the left.
 */
@Composable
private fun RoleCard(image: DrawableResource, title: String, text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(124.dp)
            .clip(CardRadius)
            .background(Color.White)
            .border(1.dp, Hairline, CardRadius)
            .clickable(onClick = onClick),
    ) {
        Image(
            painterResource(image),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.CenterEnd,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxHeight().fillMaxWidth(0.5f).padding(start = 18.dp, end = 4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(lineHeight = 20.sp), color = Ink)
            Spacer(Modifier.height(4.dp))
            Text(text, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp), color = Muted)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Başla", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = Brand)
                Spacer(Modifier.width(4.dp))
                Icon(AppIcons.Next, contentDescription = null, tint = Brand, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/**
 * Lilac header panel (back, logo, title), then the form on the pale page. Short forms ([compact]: sign-in, code)
 * don't scroll: the panel takes the free height and carries the big logo, and shrinks when the keyboard opens.
 * Long forms scroll as a whole.
 */
@Composable
private fun FormPage(
    onBack: () -> Unit,
    title: String,
    subtitle: String,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val outer = if (compact) Modifier.fillMaxSize().imePadding() else Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
    Column(outer) {
        Column(
            (if (compact) Modifier.weight(1f) else Modifier)
                .fillMaxWidth()
                .clip(PanelShape)
                .background(Lilac)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = Gutter)
                .padding(top = 8.dp, bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onBack),
                ) {
                    Icon(AppIcons.Back, contentDescription = "Geri", tint = Ink, modifier = Modifier.size(18.dp))
                }
                if (!compact) {
                    Spacer(Modifier.weight(1f))
                    Image(painterResource(Res.drawable.logo_mark), contentDescription = "OtoViser", modifier = Modifier.width(34.dp))
                }
            }
            if (compact) {
                Spacer(Modifier.weight(1f))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(Color.White),
                ) {
                    Image(painterResource(Res.drawable.logo_mark), contentDescription = "OtoViser", modifier = Modifier.width(46.dp))
                }
                Spacer(Modifier.height(12.dp))
                Wordmark()
            }
            Spacer(Modifier.height(24.dp))
            Text(
                title,
                style = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
                color = Ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = Ink.copy(alpha = 0.7f))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = Gutter)
                .padding(top = 24.dp, bottom = 16.dp),
            content = content,
        )
    }
}

/** Why the last session ended ("Oturumunuz kapatıldı…"); tap to dismiss. */
@Composable
private fun Notice(text: String, onDismiss: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp)
            .clip(Radius)
            .background(Color.White)
            .border(1.dp, Hairline, Radius)
            .clickable(onClick = onDismiss)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(AppColors.Amber.content))
        Spacer(Modifier.width(12.dp))
        Text(text, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text("Tamam", color = Muted, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun LoginForm(state: AuthUiState, viewModel: AuthViewModel) {
    Fields {
        EmailField(state, viewModel)
        PasswordField(state, viewModel, hint = null)
    }
    FormError(state.error)
    Spacer(Modifier.height(24.dp))
    PrimaryAction("Giriş yap", onClick = viewModel::submit, enabled = state.canSubmit, loading = state.isLoading)
}

@Composable
private fun CustomerForm(state: AuthUiState, viewModel: AuthViewModel) {
    Fields {
        Field("Ad soyad", state.fullName, viewModel::onFullNameChange)
        EmailField(state, viewModel)
        Field("Cep telefonu", state.phone, viewModel::onPhoneChange, keyboardType = KeyboardType.Phone, placeholder = "05XX XXX XX XX")
        PasswordField(state, viewModel, hint = "En az 8 karakter")
    }
    FormError(state.error)
    Spacer(Modifier.height(24.dp))
    PrimaryAction("Hesap oluştur", onClick = viewModel::submit, enabled = state.canSubmit, loading = state.isLoading)
}

@Composable
private fun ProviderForm(state: AuthUiState, viewModel: AuthViewModel) {
    SectionLabel("Yetkili")
    Fields {
        Field("Ad soyad", state.fullName, viewModel::onFullNameChange)
        EmailField(state, viewModel)
        PasswordField(state, viewModel, hint = "En az 8 karakter")
    }
    Spacer(Modifier.height(32.dp))
    SectionLabel("İşletme")
    BusinessFormFields(state.business, viewModel::onBusinessChange, showCapacity = false)
    FormError(state.error)
    Spacer(Modifier.height(24.dp))
    PrimaryAction("İşletmeyi kaydet", onClick = viewModel::submit, enabled = state.canSubmit, loading = state.isLoading)
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = Muted,
        modifier = Modifier.padding(bottom = 12.dp),
    )
}

@Composable
private fun Fields(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}

@Composable
private fun FormError(message: String?) {
    if (message.isNullOrBlank()) return
    Text(message, color = AppColors.Danger, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 14.dp))
}

/** "No account yet? Sign up" / "Already have one? Sign in". */
@Composable
private fun SwitchLink(mode: AuthMode, onSelect: (AuthMode) -> Unit) {
    val (question, action, target) = when (mode) {
        AuthMode.LOGIN -> Triple("Hesabınız yok mu?", "Kayıt olun", AuthMode.WELCOME)
        else -> Triple("Zaten hesabınız var mı?", "Giriş yapın", AuthMode.LOGIN)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(question, color = Muted, style = MaterialTheme.typography.bodyMedium)
        Text(
            action,
            color = Brand,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onSelect(target) }.padding(horizontal = 6.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun EmailField(state: AuthUiState, viewModel: AuthViewModel) {
    Field("E-posta", state.email, viewModel::onEmailChange, keyboardType = KeyboardType.Email, placeholder = "ornek@eposta.com")
}

@Composable
private fun PasswordField(state: AuthUiState, viewModel: AuthViewModel, hint: String?) {
    var visible by remember { mutableStateOf(false) }
    Field(
        label = "Şifre",
        value = state.password,
        onValueChange = viewModel::onPasswordChange,
        keyboardType = KeyboardType.Password,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        hint = hint,
        trailing = {
            Text(
                if (visible) "Gizle" else "Göster",
                color = Muted,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { visible = !visible }.padding(6.dp),
            )
        },
    )
}

/** Label above, white field with a hairline border that darkens on focus. */
@Composable
private fun Field(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    placeholder: String? = null,
    hint: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = Ink)
        Spacer(Modifier.height(8.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = visualTransformation,
            interactionSource = interaction,
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(Radius)
                        .background(Color.White)
                        .border(BorderStroke(if (focused) 1.5.dp else 1.dp, if (focused) Brand else Hairline), Radius)
                        .padding(start = 16.dp, end = if (trailing != null) 8.dp else 16.dp),
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Muted.copy(alpha = 0.6f))
                        }
                        inner()
                    }
                    trailing?.invoke()
                }
            },
        )
        hint?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

/** The one filled button: solid brand violet, no gradient, no glow. */
@Composable
private fun PrimaryAction(text: String, onClick: () -> Unit, enabled: Boolean = true, loading: Boolean = false) {
    val active = enabled && !loading
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(Radius)
            .background(if (enabled || loading) Brand else Lilac)
            .clickable(enabled = active, onClick = onClick),
    ) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp), color = if (enabled) Color.White else Brand.copy(alpha = 0.45f))
        }
    }
}

/** 6-digit e-mail code in six cells, with "kodu tekrar gönder" and its countdown. */
@Composable
private fun CodeForm(
    code: String,
    onCodeChange: (String) -> Unit,
    info: String?,
    error: String?,
    loading: Boolean,
    resendIn: Int,
    onConfirm: () -> Unit,
    onResend: () -> Unit,
) {
    info?.let {
        Text(it, color = Muted, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(20.dp))
    }
    CodeCells(code, onCodeChange)
    FormError(error)
    Spacer(Modifier.height(24.dp))
    PrimaryAction("Doğrula", onClick = onConfirm, enabled = code.length == 6, loading = loading)
    Spacer(Modifier.height(16.dp))
    Text(
        if (resendIn > 0) "Yeni kod $resendIn sn sonra istenebilir" else "Kodu tekrar gönder",
        color = if (resendIn > 0) Muted else Brand,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = resendIn == 0, onClick = onResend)
            .padding(vertical = 10.dp),
    )
}

@Composable
private fun CodeCells(code: String, onCodeChange: (String) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value = code,
        onValueChange = { onCodeChange(it.filter(Char::isDigit).take(6)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        interactionSource = interaction,
        textStyle = TextStyle(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box {
                Box(Modifier.size(1.dp)) { inner() }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    repeat(6) { index ->
                        val digit = code.getOrNull(index)
                        val current = focused && index == code.length.coerceAtMost(5)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(Radius)
                                .background(Color.White)
                                .border(BorderStroke(if (current) 1.5.dp else 1.dp, if (current) Brand else Hairline), Radius),
                        ) {
                            Text(
                                digit?.toString() ?: "",
                                style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
                                color = Ink,
                            )
                        }
                    }
                }
            }
        },
    )
}

/**
 * Shown instead of the app while a business that just signed up has not confirmed its e-mail (the server answers
 * EMAIL_NOT_VERIFIED to everything else until then).
 */
@Composable
fun EmailVerificationScreen(viewModel: EmailVerificationViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(Paper)) {
        FormPage(
            onBack = viewModel::signOut,
            title = titleOf(AuthMode.VERIFY_EMAIL),
            subtitle = subtitleOf(AuthMode.VERIFY_EMAIL),
            compact = true,
        ) {
            CodeForm(
                code = state.code,
                onCodeChange = viewModel::onCodeChange,
                info = state.info,
                error = state.error,
                loading = state.isLoading,
                resendIn = state.resendIn,
                onConfirm = viewModel::confirm,
                onResend = viewModel::resend,
            )
            Text(
                "Farklı bir hesapla giriş yap",
                color = Muted,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = viewModel::signOut).padding(8.dp),
            )
        }
    }
}
