package codes.afk.velvet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Temporary values until :core:designsystem exists (phase 2, M4); the screen is replaced by the nav hosts in M5.
private val Ground = Color(0xFF000000)
private val Foreground = Color(0xFFF2F2F3)
private val WordmarkSize = 40.sp

/** First screen of the app shell: the wordmark on black. */
@Composable
internal fun LaunchScreen(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().background(Ground), contentAlignment = Alignment.Center) {
        BasicText(
            text = "Velvet",
            style = TextStyle(color = Foreground, fontSize = WordmarkSize, fontWeight = FontWeight.Bold),
        )
    }
}
