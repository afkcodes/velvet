package codes.afk.velvet

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.accent
import codes.afk.velvet.core.ui.paper
import dagger.hilt.android.AndroidEntryPoint

/**
 * The one activity. It decides the form factor once, when it starts, and hosts the TV or the phone app; each has its
 * own navigation. Until the app knows whether an add-on is installed and which paper and accent the viewer chose (a
 * moment), the screen is the ground colour the window already has. The paper and accent are read once here and given
 * to the theme, so a change in Settings restyles the app at once: its ground and the system bars' icons with it.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val app: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Until the paper is known the window is dark, so the system bars draw light icons over it.
        systemBarsOn(dark = true)
        super.onCreate(savedInstanceState)
        val formFactor = detectFormFactor()
        setContent {
            val start by app.start.collectAsStateWithLifecycle()
            val hasAddons by app.hasAddons.collectAsStateWithLifecycle()
            val appearance by app.appearance.collectAsStateWithLifecycle()
            val key = start ?: return@setContent
            val chosen = appearance ?: return@setContent
            VelvetTheme(formFactor, chosen.paper.paper, chosen.accent.accent) {
                val colors = VelvetTheme.colors
                SystemBarsOn(colors.isDark)
                Box(Modifier.fillMaxSize().background(colors.bg)) {
                    when (formFactor) {
                        FormFactor.Tv -> TvApp(key, app.launcher, hasAddons == true)
                        FormFactor.Phone -> PhoneApp(key, app.launcher, hasAddons == true)
                    }
                }
            }
        }
    }

    /** The system bars' icons for the paper: light on a dark one, dark on the light one; both bars are clear. */
    @Composable
    private fun SystemBarsOn(dark: Boolean) {
        LaunchedEffect(dark) { systemBarsOn(dark) }
    }

    private fun systemBarsOn(dark: Boolean) {
        val style =
            if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
