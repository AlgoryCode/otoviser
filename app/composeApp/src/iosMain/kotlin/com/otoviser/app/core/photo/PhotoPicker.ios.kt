package com.otoviser.app.core.photo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.math.max

/** UIImagePickerController for both sources; the library runs out of process, so it needs no permission. */
@Composable
actual fun rememberPhotoPicker(onPicked: (ByteArray) -> Unit, onError: (String) -> Unit): PhotoPicker {
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnError by rememberUpdatedState(onError)
    return remember { IosPhotoPicker(onPicked = { currentOnPicked(it) }, onError = { currentOnError(it) }) }
}

private class IosPhotoPicker(onPicked: (ByteArray) -> Unit, onError: (String) -> Unit) : PhotoPicker {

    // The picker only holds its delegate weakly, so this object keeps it alive.
    private val delegate = PickerDelegate(onPicked, onError)

    override val canTakePhoto: Boolean =
        UIImagePickerController.isSourceTypeAvailable(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera)

    override fun takePhoto() = present(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera)

    override fun pickFromGallery() = present(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary)

    private fun present(source: UIImagePickerControllerSourceType) {
        val picker = UIImagePickerController()
        picker.sourceType = source
        picker.delegate = delegate
        topViewController()?.presentViewController(picker, animated = true, completion = null)
    }
}

private class PickerDelegate(
    private val onPicked: (ByteArray) -> Unit,
    private val onError: (String) -> Unit,
) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {

    override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        picker.dismissViewControllerAnimated(true, completion = null)
        val jpeg = image?.let(::shrinkToJpeg)
        if (jpeg != null) onPicked(jpeg) else onError("Fotoğraf okunamadı.")
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
    }
}

/** Redrawing bakes the orientation into the pixels, which the JPEG decoder on the other side may ignore. */
@OptIn(ExperimentalForeignApi::class)
private fun shrinkToJpeg(image: UIImage): ByteArray? {
    val (width, height) = image.size.useContents { width to height }
    val edge = max(width, height)
    val ratio = if (edge > PHOTO_MAX_EDGE) PHOTO_MAX_EDGE / edge else 1.0
    val format = UIGraphicsImageRendererFormat.defaultFormat().apply { scale = 1.0 }
    val renderer = UIGraphicsImageRenderer(size = CGSizeMake(width * ratio, height * ratio), format = format)
    val resized = renderer.imageWithActions { _ -> image.drawInRect(CGRectMake(0.0, 0.0, width * ratio, height * ratio)) }
    return UIImageJPEGRepresentation(resized, 0.82)?.toByteArray()
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    val bytes = ByteArray(size)
    if (size > 0) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
    return bytes
}

@Suppress("DEPRECATION")
private fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}
