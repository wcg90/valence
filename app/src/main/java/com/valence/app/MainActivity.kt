package com.valence.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import com.valence.app.data.notifications.NudgeNotificationHelper
import com.valence.app.ui.ValenceApp

class MainActivity : ComponentActivity() {

    private val openLogSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        handleIntent(intent)

        val appContainer = (application as ValenceApplication).container
        setContent {
            ValenceApp(
                container = appContainer,
                openLogSignal = openLogSignal.intValue
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(NudgeNotificationHelper.EXTRA_OPEN_LOG_HOME, false) == true) {
            openLogSignal.intValue++
            intent.removeExtra(NudgeNotificationHelper.EXTRA_OPEN_LOG_HOME)
        }
    }
}
