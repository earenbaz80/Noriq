package com.nvgps.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.nvgps.app.ui.NvGpsApp
import com.nvgps.app.ui.theme.NvGpsTheme
import com.nvgps.app.widget.NoriqWidgets

class MainActivity : ComponentActivity() {
    private val openSearchRequest = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            NvGpsTheme {
                NvGpsApp(openSearchRequest = openSearchRequest.value)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(NoriqWidgets.EXTRA_OPEN_SEARCH, false) == true) {
            openSearchRequest.value += 1
        }
    }
}
