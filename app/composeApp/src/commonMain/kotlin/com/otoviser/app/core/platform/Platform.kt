package com.otoviser.app.core.platform

/** Backend root URL for the current platform build, e.g. `http://10.0.2.2:8080`. */
expect val defaultApiBaseUrl: String

/** "ANDROID" or "IOS", sent with problem reports. */
expect val platformName: String

/** "Android 16; Pixel 9" / "iOS 26.0; iPhone": the backend shows it in the signed-in devices list. */
expect val platformDeviceInfo: String

/** Shown in reports so the team knows which build a bug comes from. */
const val APP_VERSION = "1.0.0"

fun interface FileSharer {
    fun share(content: ByteArray, fileName: String, mimeType: String)
}

/** Opens the platform share sheet, which also offers printing and saving to files. */
@androidx.compose.runtime.Composable
expect fun rememberFileSharer(): FileSharer
