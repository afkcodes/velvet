package codes.afk.velvet.core.designsystem.support

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** Every type role on one screen, so a baseline shows the font, the cuts and the sizes. */
@Composable
internal fun TypeSpecimen(modifier: Modifier = Modifier) {
    val type = VelvetTheme.typography
    val roles: List<Pair<String, TextStyle>> =
        listOf(
            "displayLarge" to type.displayLarge,
            "displaySmall" to type.displaySmall,
            "titleLarge" to type.titleLarge,
            "titleMedium" to type.titleMedium,
            "body" to type.body,
            "bodySmall" to type.bodySmall,
            "LABEL" to type.label,
            "dataLarge 1 234 567" to type.dataLarge,
            "dataSmall 0123456789" to type.dataSmall,
            "button Play" to type.button,
        )
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        roles.forEach { (text, style) -> BasicText(text, style = style) }
        BasicText(
            buildAnnotatedString {
                append("9.8")
                withStyle(type.unit) { append(" GB") }
                append("   25")
                withStyle(type.unit) { append(" Mb/s") }
            },
            style = type.dataLarge,
        )
    }
}
