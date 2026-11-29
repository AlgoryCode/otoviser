package com.otoviser.app.feature.market

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * Decoded cover photos, kept for the whole session so scrolling back through the list does not fetch them again.
 * Keyed by business and photo version, so a new upload is picked up.
 */
class BusinessPhotoCache(private val repository: MarketRepository) {

    private val bitmaps = mutableMapOf<String, ImageBitmap>()

    suspend fun load(businessId: Long, version: String): ImageBitmap? {
        val key = "$businessId:$version"
        bitmaps[key]?.let { return it }
        val bitmap = safeCall {
            val bytes = repository.photo(businessId, version)
            withContext(Dispatchers.Default) { bytes.decodeToImageBitmap() }
        }.getOrNull() ?: return null
        bitmaps[key] = bitmap
        return bitmap
    }

    suspend fun loadCampaign(businessId: Long, campaignId: Long, version: String): ImageBitmap? {
        val key = "c$campaignId:$version"
        bitmaps[key]?.let { return it }
        val bitmap = safeCall {
            val bytes = repository.campaignPhoto(businessId, campaignId, version)
            withContext(Dispatchers.Default) { bytes.decodeToImageBitmap() }
        }.getOrNull() ?: return null
        bitmaps[key] = bitmap
        return bitmap
    }

    /** Lets an owner see a photo they just picked before it comes back from the server. */
    fun put(businessId: Long, version: String, bitmap: ImageBitmap) {
        bitmaps["$businessId:$version"] = bitmap
    }
}

/**
 * The business's cover photo, cropped to fill [modifier]'s box. Without a photo (or while it loads) a pale tile
 * in the colour of the business's first service, with its icon, stands in.
 */
@Composable
fun BusinessPhoto(business: BusinessDto, cache: BusinessPhotoCache, modifier: Modifier = Modifier, iconSize: Dp = 40.dp) =
    BusinessPhoto(business.id, business.photoVersion, business.categories.firstOrNull(), cache, modifier, iconSize)

/** Same as above for lists that only carry the business's id and photo version (offers, campaigns). */
@Composable
fun BusinessPhoto(
    businessId: Long,
    version: String?,
    category: ServiceCategory?,
    cache: BusinessPhotoCache,
    modifier: Modifier = Modifier,
    iconSize: Dp = 40.dp,
) {
    val bitmap = produceState<ImageBitmap?>(null, businessId, version) {
        value = version?.let { cache.load(businessId, it) }
    }.value
    val tone = category?.tone ?: AppColors.Violet

    Box(modifier.background(tone.container), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        } else {
            Icon(category?.icon ?: AppIcons.Business, contentDescription = null, tint = tone.content, modifier = Modifier.size(iconSize))
        }
    }
}
