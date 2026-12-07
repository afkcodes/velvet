package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import codes.afk.velvet.core.designsystem.component.HeroArtAlignment
import codes.afk.velvet.core.designsystem.flight.CoverTarget
import codes.afk.velvet.core.designsystem.flight.FlightBed
import codes.afk.velvet.core.designsystem.flight.FlightBedLayer
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberCoverTarget
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.arrivesWhen
import codes.afk.velvet.core.designsystem.theme.StageTheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.HeroLogo
import codes.afk.velvet.core.ui.TitleHeroHeight
import codes.afk.velvet.core.ui.TitleLogoHeight
import codes.afk.velvet.core.ui.TitleLogoWidth
import codes.afk.velvet.core.ui.rememberHeroLook
import codes.afk.velvet.core.ui.sources.SourceBadges
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.TitleUi
import codes.afk.velvet.feature.detail.ui.TitleFacts
import kotlin.coroutines.CoroutineContext
import kotlinx.collections.immutable.ImmutableList

/** The title's hero: 500 dp from the top of the screen (the phone title mock's `.pt-hero`). */
internal val HeroHeight = TitleHeroHeight

// `.pt-words`: 20 in from the hero's sides and 2 over its foot, at its left; the logo 12 under the eyebrow, the facts
// 12
// under it, the tags 10 under them.
private val WordsSide = 20.dp
private val WordsFoot = 2.dp
private val LogoTop = 12.dp
private val FactsTop = 12.dp
private val TagsTop = 10.dp

/** The words over the picture that are quieter (`.on-art .soft`): the words' ink at 80 %. */
private const val SOFT = .8f

/**
 * The phone title page's hero, the stage at the top of the list (dark on every paper): the picture, full bleed from the
 * top of the screen, with its top shade and its foot fading into the stage's ink baked into it ([HeroPicture]); and
 * over it, at its foot and left, the eyebrow, the logo, the facts and the quality tags. Until the title has loaded it
 * shows [cover], the card that opened it, with no words. [flight] is the title's: a card's picture flying in lands on
 * the hero's look. Its look is baked on [baking].
 */
@Composable
internal fun TitleHero(
    page: DetailUiState.Loaded?,
    cover: String?,
    flight: FlightKey?,
    baking: CoroutineContext,
    modifier: Modifier = Modifier,
) {
    StageTheme {
        Box(modifier.fillMaxWidth().height(HeroHeight)) {
            HeroPicture(cover ?: page?.title?.art, flight, baking, Modifier.fillMaxSize())
            page?.let { HeroWords(it, Modifier.align(Alignment.BottomStart)) }
        }
    }
}

/**
 * The hero's picture and its shades, one baked picture ([rememberHeroLook]), and over it the bed a card's picture flies
 * in on. The picture tapped is the picture the page opens on and keeps (the owner, 2026-11-23). Opened with no flight
 * it fades in once, over `Arrives`, painted at an alpha with no layer; a flyer lands on it whole.
 */
@Composable
private fun HeroPicture(picture: String?, flight: FlightKey?, baking: CoroutineContext, modifier: Modifier = Modifier) {
    val bed = remember { FlightBed() }
    val ground = VelvetTheme.colors.bg
    BoxWithConstraints(modifier) {
        val size = IntSize(constraints.maxWidth, constraints.maxHeight)
        val look = rememberHeroLook(picture, size, ground, baking)
        val target = rememberCoverTarget(flight, HeroArtAlignment, bed, remember(look) { { look.value } })
        HeroLook(look.value, target, Modifier.fillMaxSize().then(target.modifier).testTag("detail:hero"))
        FlightBedLayer(bed)
    }
}

/**
 * The hero's [look], drawn as it was baked, pixel for pixel; nothing before it is. It fades in over `Arrives`, once,
 * unless a flyer is in its place or on its way there: then it is simply there under the flyer, which lands on it whole.
 */
@Composable
private fun HeroLook(look: ImageBitmap?, target: CoverTarget, modifier: Modifier = Modifier) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(look != null) {
        if (look == null) return@LaunchedEffect
        if (target.covered) alpha.snapTo(1f) else alpha.animateTo(1f, Arrives.fade())
    }
    Spacer(
        modifier.drawBehind {
            val image = look ?: return@drawBehind
            val shown = alpha.value.coerceIn(0f, 1f)
            if (shown <= 0f) return@drawBehind
            val own = IntSize(image.width, image.height)
            if (own == size.toIntSize()) drawImage(image, alpha = shown)
            else drawImage(image, dstSize = size.toIntSize(), alpha = shown)
        }
    )
}

/**
 * `.pt-words`: the eyebrow, the logo (light lettering where it would not show on its picture), the rating and facts,
 * and the quality tags, whose row keeps its place before they come and when none do, so nothing above moves for them.
 */
@Composable
private fun HeroWords(page: DetailUiState.Loaded, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val soft = colors.onScrim.copy(alpha = SOFT)
    Column(
        modifier.fillMaxWidth().padding(start = WordsSide, end = WordsSide, bottom = WordsFoot).testTag("detail:words")
    ) {
        BasicText(page.title.kicker.uppercase(), style = VelvetTheme.type.eyebrow, color = { soft }, maxLines = 1)
        Logo(page.title, Modifier.padding(top = LogoTop))
        TitleFacts(page.title, ink = soft, star = colors.onScrim, modifier = Modifier.padding(top = FactsTop))
        if (page.badgeRow) BadgeRow(page.badges, Modifier.padding(top = TagsTop))
    }
}

/** The title's logo, or its name where it has none or it cannot be loaded. */
@Composable
private fun Logo(title: TitleUi, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    // Drawn once it is known whether the logo needs its light lettering, so a dark logo never shows dark. A title with
    // no logo, or one that cannot be loaded, is known not to.
    HeroLogo(
        title.logo,
        title.logoIsDark == true,
        title.name,
        maxWidth = TitleLogoWidth,
        maxHeight = TitleLogoHeight,
        name = { BasicText(title.name, style = VelvetTheme.type.display, color = { colors.onScrim }) },
        modifier = modifier.alpha(if (title.logoIsDark == null) 0f else 1f),
    )
}

/**
 * The quality tags' row, which keeps its place before they come and when none do (a tag's height, unseen), so the words
 * above never move for them; they fade in as they land.
 */
@Composable
private fun BadgeRow(badges: ImmutableList<String>, modifier: Modifier = Modifier) {
    Box(modifier) {
        Spacer(Modifier.height(TagRow))
        SourceBadges(
            badges,
            Modifier.arrivesWhen(badges.isNotEmpty()).testTag("detail:badges"),
            ink = VelvetTheme.colors.onScrim,
        )
    }
}

/** A tag is 20 dp tall: the row keeps that much. */
private val TagRow = 20.dp
