package com.otoviser.app.core.platform

import com.otoviser.app.BuildConfig

actual val defaultApiBaseUrl: String = BuildConfig.API_BASE_URL

actual val platformName: String = "ANDROID"

actual val platformDeviceInfo: String =
    "Android ${android.os.Build.VERSION.RELEASE}; ${android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${android.os.Build.MODEL}"

@androidx.compose.runtime.Composable
actual fun rememberFileSharer(): FileSharer {
    val context = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember(context) {
        FileSharer { content, fileName, mimeType ->
            val file = java.io.File(context.cacheDir, "shared").apply { mkdirs() }.resolve(fileName).apply { writeBytes(content) }
            val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                clipData = android.content.ClipData.newRawUri(fileName, uri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
