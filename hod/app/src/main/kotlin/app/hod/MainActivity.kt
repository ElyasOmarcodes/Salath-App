package app.hod

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hod.data.ThemeMode
import app.hod.ui.AppModel
import app.hod.ui.Root
import app.hod.ui.theme.nightPages

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { model.settings.value.onboarded && model.states.value == null }
        if (savedInstanceState == null) follow(intent)
        setContent {
            val settings by model.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // The app's own theme choice decides the colour of the clock and battery.
            val white = dark || nightPages.intValue > 0
            LaunchedEffect(white) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (white) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style)
                if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
            }
            Root(model)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        follow(intent)
    }

    override fun onStart() {
        super.onStart()
        // Being in front is the moment every background restriction is lifted. The
        // opening of the app goes first.
        HodApp.of(this).engine.poke(after = 1_800)
    }

    private fun follow(intent: Intent?) {
        intent?.data?.takeIf { it.scheme == "hod" }?.let { model.link.value = it }
    }
}
