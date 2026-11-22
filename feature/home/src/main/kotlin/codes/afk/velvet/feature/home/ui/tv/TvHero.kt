package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.KeyHint
import codes.afk.velvet.core.ui.LogoImage
import codes.afk.velvet.core.ui.MetaLine
import codes.afk.velvet.core.ui.ProgressTrack
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.R

private val HeroWidth = 430.dp
private val LogoBox = 300.dp to 75.dp
private val ProgressWidth = 150.dp
private val ProgressThickness = 3.dp
private val HeroTop = 70.dp
private const val OVERVIEW_LINES = 3
private const val TITLE_LINES = 2

/** Text that sits on artwork gets the prototype's soft shadow, on top of the fog behind it. */
private val OnArtwork = Shadow(color = VelvetColors.ground.copy(alpha = 0.55f), blurRadius = 16f)

/**
 * The hero of the title that has focus: its logo (or its name), what it is, a few lines of plot and what OK and hold OK
 * do. It changes as focus moves, cross-fading, and takes no focus itself. [hero] null leaves the space empty.
 */
@Composable
internal fun TvHero(hero: HeroUi?, modifier: Modifier = Modifier) {
    Crossfade(
        hero,
        modifier = modifier.padding(start = VelvetSpacing.tvEdge, top = HeroTop).width(HeroWidth),
        animationSpec = tween(VelvetMotion.TintMillis, easing = VelvetMotion.standardEasing),
        label = "hero",
    ) { shown ->
        if (shown != null) HeroText(shown)
    }
}

@Composable
private fun HeroText(hero: HeroUi) {
    val typography = VelvetTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(VelvetSpacing.sm)) {
        Title(hero)
        hero.episode?.let { BasicText(it, style = typography.titleLarge.copy(shadow = OnArtwork)) }
        hero.progress?.let { Progress(it, hero.timeLeft) }
        if (hero.episode == null) MetaLine(hero.rating, hero.tvFacts)
        hero.overview?.let {
            BasicText(
                it,
                style = typography.body.copy(shadow = OnArtwork),
                maxLines = OVERVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(Modifier.padding(top = VelvetSpacing.xs), horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.xl)) {
            KeyHint(stringResource(R.string.home_key_ok), hero.okHint)
            KeyHint(stringResource(R.string.home_key_hold_ok), hero.holdHint)
        }
    }
}

/** The logo when the add-on has one (a dark one as a white silhouette), the name in display type when it has not. */
@Composable
private fun Title(hero: HeroUi) {
    if (hero.logo != null) {
        LogoImage(hero.logo, hero.logoIsDark, hero.name, LogoBox.first, LogoBox.second)
    } else {
        BasicText(
            hero.name,
            style = VelvetTheme.typography.displayLarge.copy(shadow = OnArtwork),
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Progress(fraction: Float, timeLeft: String?) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProgressTrack(fraction, ProgressThickness, Modifier.width(ProgressWidth), fill = VelvetTheme.tint.tint)
        timeLeft?.let { BasicText(it, style = VelvetTheme.typography.bodySmall.copy(color = VelvetColors.fg2)) }
    }
}
