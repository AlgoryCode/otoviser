package com.otoviser.app.core.platform

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSBundle
import platform.Foundation.create
import platform.Foundation.writeToURL

/** Simulator default; devices read `ApiBaseUrl` from Info.plist. */
private const val FALLBACK_API_BASE_URL = "http://localhost:8080"

actual val defaultApiBaseUrl: String =
    NSBundle.mainBundle.objectForInfoDictionaryKey("ApiBaseUrl") as? String ?: FALLBACK_API_BASE_URL

actual val platformName: String = "IOS"

actual val platformDeviceInfo: String =
    "iOS ${platform.UIKit.UIDevice.currentDevice.systemVersion}; ${platform.UIKit.UIDevice.currentDevice.model}"

@androidx.compose.runtime.Composable
actual fun rememberFileSharer(): FileSharer = androidx.compose.runtime.remember {
    FileSharer { content, fileName, _ ->
        val url = platform.Foundation.NSURL.fileURLWithPath(platform.Foundation.NSTemporaryDirectory() + fileName)
        content.toSharedNSData().writeToURL(url, atomically = true)
        sharedTopViewController()?.presentViewController(
            platform.UIKit.UIActivityViewController(activityItems = listOf(url), applicationActivities = null),
            animated = true,
            completion = null,
        )
    }
}

private fun sharedTopViewController(): platform.UIKit.UIViewController? {
    val root = platform.UIKit.UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<platform.UIKit.UIWindowScene>()
        .flatMap { scene -> scene.windows.filterIsInstance<platform.UIKit.UIWindow>() }
        .firstOrNull { it.isKeyWindow() }
        ?.rootViewController
        ?: return null
    return generateSequence(root) { it.presentedViewController }.last()
}

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
private fun ByteArray.toSharedNSData(): platform.Foundation.NSData = usePinned { pinned ->
    platform.Foundation.NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
}
