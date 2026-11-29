package com.otoviser.app.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.otoviser.app.core.ui.AppIcons
import com.otoviser.app.resources.Res
import com.otoviser.app.resources.qr_story_cover
import org.jetbrains.compose.resources.DrawableResource

/** How long one story page stays on screen before the next one starts. */
private const val PAGE_MILLIS = 6_000

private val StoryBrand = Color(0xFF6417F9)
private val StoryDeep = Color(0xFF3B0E9E)
private val StoryLilac = Color(0xFFECE4FF)

/** One page of a story: a big icon, a headline, a short text and optionally a few points. */
internal data class StoryPage(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val points: List<Pair<ImageVector, String>> = emptyList(),
    val background: Color = StoryBrand,
)

/** What the button on a story's last page does; the screen that hosts the story decides where it leads. */
enum class StoryAction { VEHICLE_QR, REQUEST_QUOTE, ADD_VEHICLE }

/**
 * One story in "OtoViser'ı Keşfet". [cover] is the card illustration (null → plain brand card with [icon]);
 * [coverAlignment] keeps the subject of a wide illustration inside the tall card.
 */
class AppStory internal constructor(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val cover: DrawableResource?,
    val coverAlignment: Alignment,
    val action: StoryAction,
    internal val pages: List<StoryPage>,
)

val AppStories: List<AppStory> = listOf(
    AppStory(
        id = "qr",
        title = "OtoViser QR nedir?",
        icon = AppIcons.QrCode,
        cover = Res.drawable.qr_story_cover,
        coverAlignment = Alignment.Center,
        action = StoryAction.VEHICLE_QR,
        pages = listOf(
            StoryPage(
                AppIcons.QrCode,
                "OtoViser QR nedir?",
                "Aracınıza özel bir QR kod. Ön camınıza yapıştırırsınız; okutan herkes size numaranızı görmeden ulaşır.",
            ),
            StoryPage(
                AppIcons.Vehicle,
                "Ne işe yarar?",
                "Park ettiğiniz araç için size haber vermek isteyen olursa:",
                listOf(
                    AppIcons.Block to "Aracınız birinin önünü kapattıysa",
                    AppIcons.Damage to "Farı açık kaldıysa ya da bir sorun varsa",
                    AppIcons.Camera to "Aracınıza çarpıldıysa",
                ),
                background = StoryDeep,
            ),
            StoryPage(
                AppIcons.Scan,
                "Nasıl çalışır?",
                "QR telefon kamerasıyla okutulur; okutan kişinin uygulama indirmesi gerekmez. Size şunları gönderebilir:",
                listOf(
                    AppIcons.Message to "Mesaj",
                    AppIcons.CallBack to "Arama isteği",
                    AppIcons.Photo to "Fotoğraflı hasar bildirimi",
                ),
            ),
            StoryPage(
                AppIcons.Security,
                "Numaranız gizli kalır",
                "Siz açmadıkça telefon numaranız kimseyle paylaşılmaz. Plakayı ve araç bilgisini gösterip göstermemeyi de siz seçersiniz.",
                background = StoryDeep,
            ),
            StoryPage(
                AppIcons.Pause,
                "Kontrol sizde",
                "Mesajlar uygulamaya anında düşer. Dilediğiniz an:",
                listOf(
                    AppIcons.Pause to "QR'ı duraklatın",
                    AppIcons.Block to "Rahatsız eden numarayı engelleyin",
                    AppIcons.History to "Ne zaman okutulduğunu görün",
                ),
            ),
            StoryPage(
                AppIcons.Check,
                "Hemen başlayın",
                "Araçlarım'dan aracınızın QR'ını açın, yazdırıp ön camın iç yüzüne yapıştırın.",
                background = StoryDeep,
            ),
        ),
    ),
    AppStory(
        id = "quote",
        title = "Teklif al nasıl çalışır?",
        icon = AppIcons.Receipt,
        cover = null,
        coverAlignment = Alignment.Center,
        action = StoryAction.REQUEST_QUOTE,
        pages = listOf(
            StoryPage(
                AppIcons.Receipt,
                "Fiyatları karşılaştırın",
                "Sorununuzu bir kez anlatın; şehrinizde bu hizmeti veren işletmeler size fiyat teklifi göndersin.",
            ),
            StoryPage(
                AppIcons.Camera,
                "Sorunu anlatın",
                "Alttaki \"Teklif al\" ile başlayın:",
                listOf(
                    AppIcons.Camera to "Arızanın fotoğrafını çekin",
                    AppIcons.Photo to "Ya da galeriden seçin",
                    AppIcons.Edit to "Ya da yalnızca yazarak anlatın",
                ),
                background = StoryDeep,
            ),
            StoryPage(
                AppIcons.Notifications,
                "Teklifler gelsin",
                "İşletmeler isteğinizi inceler. Teklif geldiğinde bildirim alırsınız; hepsini tek ekranda yan yana görürsünüz.",
            ),
            StoryPage(
                AppIcons.Approve,
                "Uygun olanı seçin",
                "Beğendiğiniz teklifi kabul edip randevunuzu alın.",
                background = StoryDeep,
            ),
        ),
    ),
    AppStory(
        id = "reminders",
        title = "Muayene ve bakımı kaçırmayın",
        icon = AppIcons.Inspection,
        cover = null,
        coverAlignment = Alignment.Center,
        action = StoryAction.ADD_VEHICLE,
        pages = listOf(
            StoryPage(
                AppIcons.Vehicle,
                "Aracınızı ekleyin",
                "Plakanızı ve muayene, bakım tarihlerinizi bir kez girin.",
            ),
            StoryPage(
                AppIcons.Inspection,
                "Zamanı gelince hatırlatalım",
                "Muayene ve bakım yaklaşınca Keşfet'teki Hatırlatmalar'da görünür:",
                listOf(
                    AppIcons.Inspection to "Muayeneye kalan gün",
                    AppIcons.Maintenance to "Bakıma kalan gün",
                    AppIcons.Appointment to "Yaklaşan randevularınız",
                ),
                background = StoryDeep,
            ),
            StoryPage(
                AppIcons.Search,
                "Tek dokunuşla işletme bulun",
                "Hatırlatmaya dokunun; muayene ya da bakım yapan işletmeleri hemen görün ve randevu alın.",
            ),
        ),
    ),
)

/**
 * Full-screen, Instagram-style story. Each page stays [PAGE_MILLIS]; the bar of the current page
 * fills up, finished pages stay full. Tap the right two thirds for the next page, the left third for the previous one,
 * hold to pause. The last page stays open with its button; tapping past it or the close button closes the story.
 *
 * @param actionLabel label of the button on the last page, e.g. "QR'ımı aç" or "Araç ekle"
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun StoryScreen(story: AppStory, actionLabel: String, onAction: () -> Unit, onClose: () -> Unit) {
    val pages = story.pages
    var index by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    // Bumped when "back" is tapped on the first page, so its bar starts over.
    var restart by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }
    // Which page the bar currently belongs to; a new page (or a restart) starts the bar at zero.
    var barOwner by remember { mutableStateOf(-1 to -1) }
    BackHandler(onBack = onClose)

    fun next() {
        if (index < pages.lastIndex) index++ else onClose()
    }

    fun previous() {
        if (index > 0) index-- else restart++
    }

    LaunchedEffect(index, restart, paused) {
        if (barOwner != index to restart) {
            progress.snapTo(0f)
            barOwner = index to restart
        }
        if (paused) return@LaunchedEffect
        val remaining = ((1f - progress.value) * PAGE_MILLIS).toInt().coerceAtLeast(1)
        progress.animateTo(1f, tween(remaining, easing = LinearEasing))
        // The last page waits with its button instead of closing under the user's thumb.
        if (index < pages.lastIndex) next()
    }

    val page = pages[index]
    Box(
        Modifier
            .fillMaxSize()
            .background(page.background)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        paused = true
                        tryAwaitRelease()
                        paused = false
                    },
                    onTap = { offset -> if (offset.x < size.width / 3f) previous() else next() },
                )
            },
    ) {
        AnimatedContent(
            targetState = index,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "story-page",
        ) { shown ->
            PageContent(pages[shown])
        }

        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp)
                .padding(top = 8.dp),
        ) {
            ProgressBars(count = pages.size, current = index, progress = progress.value)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 4.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(Color.White),
                ) {
                    Icon(story.icon, contentDescription = null, tint = StoryBrand, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("OtoViser", color = Color.White, style = MaterialTheme.typography.titleSmall)
                Text("  ·  ${index + 1}/${pages.size}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.weight(1f))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClose),
                ) {
                    Icon(AppIcons.Close, contentDescription = "Kapat", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }

        if (index == pages.lastIndex) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 24.dp)
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .clickable(onClick = onAction),
            ) {
                Text(actionLabel, color = StoryBrand, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp))
            }
        }
    }
}

/** One thin bar per page: finished pages full, the current one filling, later ones empty. */
@Composable
private fun ProgressBars(count: Int, current: Int, progress: Float) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        repeat(count) { i ->
            val fill = when {
                i < current -> 1f
                i == current -> progress
                else -> 0f
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.35f)),
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(Color.White))
            }
        }
    }
}

@Composable
private fun PageContent(page: StoryPage) {
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 28.dp)
            .padding(top = 72.dp, bottom = 96.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(112.dp).clip(RoundedCornerShape(32.dp)).background(Color.White),
        ) {
            Icon(page.icon, contentDescription = null, tint = StoryBrand, modifier = Modifier.size(60.dp))
        }
        Spacer(Modifier.height(32.dp))
        Text(
            page.title,
            color = Color.White,
            style = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        )
        Spacer(Modifier.height(14.dp))
        Text(page.body, color = Color.White.copy(alpha = 0.88f), style = TextStyle(fontSize = 17.sp, lineHeight = 25.sp))
        if (page.points.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                page.points.forEach { (icon, text) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(34.dp).clip(CircleShape).background(StoryLilac),
                        ) {
                            Icon(icon, contentDescription = null, tint = StoryBrand, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(text, color = Color.White, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium))
                    }
                }
            }
        }
    }
}
