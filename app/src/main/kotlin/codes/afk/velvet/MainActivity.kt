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
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import dagger.hilt.android.AndroidEntryPoint

/**
 * The one activity. It decides the form factor once, when it starts, and hosts the TV or the phone app; each has its
 * own navigation. Until the app knows whether an add-on is installed (a moment), the screen is the ground colour the
 * window already has, so launch shows no flash.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val app: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is dark in every theme, so the system bars always draw light icons over it.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val formFactor = detectFormFactor()
        setContent {
            val start by app.start.collectAsStateWithLifecycle()
            val hasAddons by app.hasAddons.collectAsStateWithLifecycle()
            val focusStyle by app.focusStyle.collectAsStateWithLifecycle()
            Box(Modifier.fillMaxSize().background(VelvetColors.page)) {
                start?.let { key ->
                    when (formFactor) {
                        FormFactor.Tv -> TvApp(key, app.launcher, focusStyle, hasAddons == true)
                        FormFactor.Phone -> PhoneApp(key, app.launcher, hasAddons == true)
                    }
                }
            }
        }
    }
}
