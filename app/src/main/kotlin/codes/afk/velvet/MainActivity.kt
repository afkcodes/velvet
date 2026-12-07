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
 * moment), the screen is the ground colour the window already has. The paper and accent are read once here and given to
 * the theme, so a change in Settings restyles the app at once. Both papers are dark, so the system bars, clear over the
 * app, always draw light icons.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val app: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        super.onCreate(savedInstanceState)
        val formFactor = detectFormFactor()
        setContent {
            val start by app.start.collectAsStateWithLifecycle()
            val hasAddons by app.hasAddons.collectAsStateWithLifecycle()
            val appearance by app.appearance.collectAsStateWithLifecycle()
            val key = start ?: return@setContent
            val chosen = appearance ?: return@setContent
            VelvetTheme(formFactor, chosen.paper.paper, chosen.accent.accent) {
                Box(Modifier.fillMaxSize().background(VelvetTheme.colors.bg)) {
                    when (formFactor) {
                        FormFactor.Tv -> TvApp(key, app.launcher, hasAddons == true)
                        FormFactor.Phone -> PhoneApp(key, app.launcher, hasAddons == true)
                    }
                }
            }
        }
    }
}
