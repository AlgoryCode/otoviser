package com.otoviser.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.otoviser.app.core.push.OtoViserMessagingService
import com.otoviser.app.core.push.PushRoutes

class MainActivity : ComponentActivity() {

    private val container get() = (application as OtoViserApplication).container
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        openBookingFrom(intent)
        setContent { App(container, onSignedIn = ::askForNotifications) }
    }

    /** A notification tapped while the app was already open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openBookingFrom(intent)
    }

    /**
     * Both our own notifications and the ones Android shows in the background carry the booking id as a string
     * extra, so either way the tap lands on that booking.
     */
    private fun openBookingFrom(intent: Intent?) {
        intent?.getStringExtra(OtoViserMessagingService.EXTRA_BOOKING_ID)?.toLongOrNull()?.let(PushRoutes::open)
        intent?.getStringExtra(OtoViserMessagingService.EXTRA_CAMPAIGN_ID)?.toLongOrNull()?.let(PushRoutes::openCampaign)
        intent?.getStringExtra(OtoViserMessagingService.EXTRA_TAG_MESSAGE_ID)?.toLongOrNull()?.let(PushRoutes::openTag)
    }

    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
