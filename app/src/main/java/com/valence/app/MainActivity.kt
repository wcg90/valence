package com.valence.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.valence.app.data.notifications.NudgeNotificationHelper
import com.valence.app.domain.model.Quadrant
import com.valence.app.ui.ValenceApp

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PRESELECT_QUADRANT = "extra_preselect_quadrant"
    }

    private val openLogSignal = mutableIntStateOf(0)
    private val preselectedQuadrant = mutableStateOf<Quadrant?>(null)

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
                openLogSignal = openLogSignal.intValue,
                preselectedQuadrant = preselectedQuadrant.value,
                onPreselectedQuadrantConsumed = { preselectedQuadrant.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val rawQuadrant = intent?.getStringExtra(EXTRA_PRESELECT_QUADRANT)
        if (rawQuadrant != null) {
            val parsed = runCatching { Quadrant.valueOf(rawQuadrant) }.getOrNull()
            if (parsed != null) {
                preselectedQuadrant.value = parsed
                openLogSignal.intValue++
            }
            intent.removeExtra(EXTRA_PRESELECT_QUADRANT)
        }

        if (intent?.getBooleanExtra(NudgeNotificationHelper.EXTRA_OPEN_LOG_HOME, false) == true) {
            openLogSignal.intValue++
            intent.removeExtra(NudgeNotificationHelper.EXTRA_OPEN_LOG_HOME)
        }
    }
}
