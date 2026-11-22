package codes.afk.velvet.core.designsystem.support

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** Every type role on one screen, so a baseline shows the font, the cuts and the sizes. */
@Composable
internal fun TypeSpecimen(modifier: Modifier = Modifier) {
    val type = VelvetTheme.typography
    val roles: List<Pair<String, TextStyle>> =
        listOf(
            "pageTitle Library" to type.pageTitle,
            "brand Velvet" to type.brand,
            "sectionTitle Continue Watching" to type.sectionTitle,
            "cardTitle Severance" to type.cardTitle,
            "body Nora and Hae Sung are wrested apart." to type.body,
            "meta S3 · E4 · 18 min left" to type.meta,
            "facts 2024 · 2 h 46 min · Sci-fi" to type.facts,
            "EYEBROW MOST POPULAR" to type.eyebrow,
            "button Play 0123456789" to type.button,
            "buttonSecondary Releases" to type.buttonSecondary,
            "buttonDetail 31 min left" to type.buttonDetail,
            "pill Watchlist 12" to type.pill,
            "caption Trailer" to type.caption,
            "navLabel Home" to type.navLabel,
            "BADGE DOLBY VISION" to type.badge,
            "chip 1080p" to type.chip,
            "input https://example.com" to type.input,
            "mono Show.S01E01.1080p.WEB-DL.x265" to type.mono,
        )
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        roles.forEach { (text, style) -> BasicText(text, style = style) }
    }
}
