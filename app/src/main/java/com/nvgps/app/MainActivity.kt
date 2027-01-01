package com.nvgps.app

import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.nvgps.app.ui.NvGpsApp
import com.nvgps.app.ui.theme.NvGpsTheme
import com.nvgps.app.widget.NoriqWidgets
import java.util.Locale

/** Contexto con el idioma elegido en la app; conserva la actividad base. */
private class LocalizedContext(base: Context, language: String) : ContextWrapper(base) {
    private val localized: Context = base.createConfigurationContext(
        Configuration(base.resources.configuration).apply {
            val locale = Locale.forLanguageTag(AppSettings.normalizeLanguage(language))
            setLocale(locale)
            setLayoutDirection(locale)
        },
    )

    override fun getResources(): Resources = localized.resources
}

class MainActivity : ComponentActivity() {
    private val openSearchRequest = mutableStateOf(0)
    private val pipActive = mutableStateOf(false)
    private var pipAllowed = false

    /** Abre la navegación en una ventana flotante (Picture-in-Picture). */
    private fun enterPip() {
        if (pipActive.value) return
        runCatching {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build(),
            )
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipActive.value = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (pipAllowed && !pipActive.value) enterPip()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        val settings = AppSettings(applicationContext)
        setContent {
            var language by remember { mutableStateOf(settings.language) }
            val baseContext = LocalContext.current
            val localizedContext = remember(language) { LocalizedContext(baseContext, language) }
            val configuration = localizedContext.resources.configuration
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides configuration,
            ) {
                NvGpsTheme {
                    NvGpsApp(
                        openSearchRequest = openSearchRequest.value,
                        language = language,
                        onLanguageChange = { selected ->
                            val normalized = AppSettings.normalizeLanguage(selected)
                            settings.language = normalized
                            language = normalized
                        },
                        pipActive = pipActive.value,
                        onEnterPip = { enterPip() },
                        onPipAllowedChange = { allowed -> pipAllowed = allowed },
                    )
                }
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
