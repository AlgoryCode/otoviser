package com.otoviser.app.core.photo

import androidx.compose.runtime.Composable

/** Longest edge of an uploaded photo; sharp on a phone screen, and a few hundred KB as JPEG. */
const val PHOTO_MAX_EDGE = 1600

/** Opens the camera or the photo library; the chosen photo arrives as a JPEG no larger than [PHOTO_MAX_EDGE]. */
interface PhotoPicker {
    val canTakePhoto: Boolean

    fun takePhoto()

    fun pickFromGallery()
}

/** [onPicked] and [onError] are called on the main thread. */
@Composable
expect fun rememberPhotoPicker(onPicked: (ByteArray) -> Unit, onError: (String) -> Unit): PhotoPicker
