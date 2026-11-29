package com.lockedin.app.blocking

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import kotlinx.coroutines.launch
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import com.lockedin.app.MainActivity
import com.lockedin.app.ui.screens.BlockOverlayScreen
import com.lockedin.app.ui.theme.LockedInTheme

/**
 * Full-screen interstitial that covers a blocked app. Back press and the
 * primary button both route the user back into LockedIn, never into the
 * blocked app.
 */
class BlockOverlayActivity : ComponentActivity() {

    private var blockedPkg: String = ""
    private var blockedAppName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        blockedPkg = intent?.getStringExtra(EXTRA_PKG) ?: ""
        blockedAppName = intent?.getStringExtra(EXTRA_NAME)
            ?: (if (blockedPkg.isNotEmpty()) com.lockedin.app.util.AppNames.name(this, blockedPkg) else "This app")
        val pickup = intent?.getBooleanExtra(EXTRA_PICKUP, false) ?: false

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goBackToFocus()
        })

        setContent {
            LockedInTheme {
                BlockOverlayScreen(
                    blockedPkg = blockedPkg,
                    blockedAppName = blockedAppName,
                    pickup = pickup,
                    onBackToFocus = { goBackToFocus() },
                    onGraceRequested = { grantGrace() },
                )
            }
        }
    }

    private fun goBackToFocus() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        finish()
    }

    private fun grantGrace() {
        val now = System.currentTimeMillis()
        val until = now + GRACE_MS
        com.lockedin.app.core.BlockingState.graceUntilMs = until
        com.lockedin.app.core.BlockingState.lastGraceMs = now
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            com.lockedin.app.data.StateStore.persistGrace(until, now)
        }
        finish()
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_NAME = "name"
        const val EXTRA_PICKUP = "pickup"
        const val GRACE_MS = 60_000L
        const val GRACE_COOLDOWN_MS = 10 * 60_000L

        fun show(context: Context, pkg: String, appName: String, pickup: Boolean = false) {
            val i = Intent(context, BlockOverlayActivity::class.java)
                .putExtra(EXTRA_PKG, pkg)
                .putExtra(EXTRA_NAME, appName)
                .putExtra(EXTRA_PICKUP, pickup)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            context.startActivity(i)
        }
    }
}
