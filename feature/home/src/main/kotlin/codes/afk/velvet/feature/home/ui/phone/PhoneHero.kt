package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.fog.FogGlass
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.phone.PhoneCircleIconButton
import codes.afk.velvet.core.designsystem.phone.PhonePillButton
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.ArtworkDecoding
import codes.afk.velvet.core.ui.LogoImage
import codes.afk.velvet.core.ui.MetaLine
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R

private val FogHeight = 320.dp
private val LogoBox = 280.dp to 92.dp
private const val TITLE_LINES = 3
private const val GLOW_ALPHA = 0.3f

// The scrim: dark under the status bar, clear over the picture, then darkening to black behind the text.
private const val SCRIM_TOP_CLEAR = 0.18f
private const val SCRIM_BOTTOM_START = 0.42f
private const val SCRIM_TEXT = 0.74f
private const val SCRIM_TEXT_ALPHA = 0.85f
private const val GLOW_CENTER = 0.8f

/**
 * The phone's hero: the title's backdrop under the status bar, darkening into black, a fog and a glow of the title's
 * tint behind its logo (or name), what it is, and Play and details. The picture is full-bleed (edge to edge); only the
 * brand row and the text keep clear of the system bars. [height] is a share of the screen, so it suits a tall 20:9
 * phone as well as a short one.
 */
@Composable
internal fun PhoneHero(hero: HeroUi?, actions: HomeActions, width: Dp, height: Dp, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height).testTag("home:hero")) {
        Crossfade(
            hero?.backdrop,
            animationSpec = tween(VelvetMotion.TintMillis, easing = VelvetMotion.standardEasing),
            label = "backdrop",
        ) { url ->
            if (url != null) {
                val painter = rememberArtwork(url, width, height, ArtworkDecoding.Backdrop)
                Box(Modifier.fillMaxSize()) {
                    Image(painter, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    FogGlass(painter, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(FogHeight))
                }
            }
        }
        Box(Modifier.fillMaxSize().glow().scrim())
        Brand(Modifier.align(Alignment.TopStart))
        if (hero != null) HeroContent(hero, actions, Modifier.align(Alignment.BottomStart))
    }
}

/** Dark over the status bar and, below the picture's middle, darkening to black so text reads at the bottom. */
private fun Modifier.scrim(): Modifier = drawBehind {
    drawRect(
        Brush.verticalGradient(
            0f to VelvetColors.ground.copy(alpha = 0.45f),
            SCRIM_TOP_CLEAR to Color.Transparent,
            SCRIM_BOTTOM_START to Color.Transparent,
            SCRIM_TEXT to VelvetColors.ground.copy(alpha = SCRIM_TEXT_ALPHA),
            1f to VelvetColors.ground,
        )
    )
}

/** The title's tint, glowing behind the text; the scrim over it ends in black, so the hero has no edge. */
@Composable
private fun Modifier.glow(): Modifier {
    val tint = VelvetTheme.tint.tint
    return drawBehind {
        drawRect(
            Brush.radialGradient(
                0f to tint.copy(alpha = GLOW_ALPHA),
                1f to Color.Transparent,
                center = Offset(size.width / 2f, size.height * GLOW_CENTER),
                radius = size.width * 0.7f,
            )
        )
    }
}

@Composable
private fun Brand(modifier: Modifier = Modifier) {
    BasicText(
        stringResource(R.string.home_brand),
        modifier =
            modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = VelvetSpacing.xl, vertical = VelvetSpacing.lg),
        style = VelvetTheme.typography.titleLarge,
    )
}

@Composable
private fun HeroContent(hero: HeroUi, actions: HomeActions, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(
        modifier.fillMaxWidth().padding(horizontal = VelvetSpacing.xl).padding(bottom = VelvetSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
    ) {
        hero.eyebrow?.let { BasicText(it.uppercase(), style = typography.label) }
        if (hero.logo != null) {
            LogoImage(hero.logo, hero.logoIsDark, hero.name, LogoBox.first, LogoBox.second)
        } else {
            BasicText(
                hero.name,
                style = typography.displayLarge,
                maxLines = TITLE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        hero.episode?.let { BasicText(it, style = typography.titleMedium) }
        MetaLine(hero.rating, hero.phoneFacts)
        Actions(hero, actions)
    }
}

@Composable
private fun Actions(hero: HeroUi, actions: HomeActions) {
    val play = {
        if (hero.resumeVideoId != null) actions.onResume(hero.type, hero.resumeVideoId)
        else actions.onPlayTitle(hero.type, hero.titleId)
    }
    Row(Modifier.padding(top = VelvetSpacing.sm), horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        PhonePillButton(
            text = stringResource(R.string.home_play),
            onClick = play,
            modifier = Modifier.weight(1f).testTag("home:play"),
            style = ButtonStyle.Primary,
            icon = PhosphorIcon.Play,
            detail = hero.runtime ?: hero.timeLeft,
        )
        PhoneCircleIconButton(
            PhosphorIcon.Info,
            stringResource(R.string.home_details),
            { actions.onOpenTitle(hero.type, hero.titleId) },
            Modifier.testTag("home:details"),
        )
    }
}
