package com.lockedin.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lockedin.app.ui.LockedInApp
import com.lockedin.app.ui.theme.LockedInTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LockedInTheme {
                LockedInApp()
            }
        }
    }
}
