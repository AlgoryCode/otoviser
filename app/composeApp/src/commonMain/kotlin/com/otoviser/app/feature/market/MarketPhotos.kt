package com.otoviser.app.feature.market

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.otoviser.app.core.network.safeCall
import com.otoviser.app.core.photo.rememberPhotoPicker
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

/** Decodes off the main thread; `null` for bytes that are not an image. */
suspend fun ByteArray.toImage(): ImageBitmap? = withContext(Dispatchers.Default) { runCatching { decodeToImageBitmap() }.getOrNull() }

/** A row of photos behind the login (booking or quote photos); tapping one opens it full screen. */
@Composable
fun RemotePhotoRow(ids: List<Long>, load: suspend (Long) -> ByteArray) {
    var open by remember { mutableStateOf<ImageBitmap?>(null) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ids, key = { it }) { id ->
            val image by produceState<ImageBitmap?>(null, id) { value = safeCall { load(id) }.getOrNull()?.toImage() }
            Thumb(image, onClick = { image?.let { open = it } })
        }
    }
    open?.let { FullPhoto(it, onDismiss = { open = null }) }
}

/** Photos picked on this phone but not uploaded yet, with a remove cross and an add tile up to [max]. */
@Composable
fun LocalPhotoPicker(photos: List<ByteArray>, onAdd: (ByteArray) -> Unit, onRemove: (Int) -> Unit, onError: (String) -> Unit, max: Int = 4) {
    val picker = rememberPhotoPicker(onPicked = onAdd, onError = onError)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(photos.size) { index ->
            val bytes = photos[index]
            val image by produceState<ImageBitmap?>(null, bytes) { value = bytes.toImage() }
            Box {
                Thumb(image, onClick = {})
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape)
                        .background(AppColors.Ink.copy(alpha = 0.7f)).clickable { onRemove(index) },
                ) {
                    Icon(AppIcons.Close, contentDescription = "Kaldır", tint = AppColors.Surface, modifier = Modifier.size(14.dp))
                }
            }
        }
        if (photos.size < max) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AddTile(AppIcons.Photo, "Galeri", picker::pickFromGallery)
                    if (picker.canTakePhoto) AddTile(AppIcons.Camera, "Çek", picker::takePhoto)
                }
            }
        }
    }
}

@Composable
private fun AddTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(84.dp).clip(RoundedCornerShape(14.dp)).background(AppColors.Violet.container).clickable(onClick = onClick),
    ) {
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = AppColors.AccentText)
            Text(label, color = AppColors.AccentText, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun Thumb(image: ImageBitmap?, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(84.dp).clip(RoundedCornerShape(14.dp)).background(AppColors.Subtle).clickable(onClick = onClick),
    ) {
        if (image != null) {
            Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(AppIcons.Photo, contentDescription = null, tint = AppColors.Muted)
        }
    }
}

@Composable
private fun FullPhoto(image: ImageBitmap, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(AppColors.Ink).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
            Image(image, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
    }
}
