package codes.afk.velvet.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.flight.CoverOrigin
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.hanji.CardLines
import codes.afk.velvet.core.designsystem.hanji.artFrame
import codes.afk.velvet.core.designsystem.hanji.artGround
import codes.afk.velvet.core.designsystem.hanji.artRim
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard

private const val POSTER_ASPECT = 2f / 3f

/** Three to a line on a phone 393 dp wide. */
private val PhoneDecodeHeight = 168.dp

/** `.vv-tag` at a poster's corner: 6 dp in. */
private val TagInset = 6.dp
private val TagSide = 7.dp
private val TagRise = 3.dp
private const val FALLBACK_LINES = 4

/**
 * A poster in a grid on TV, as wide as the grid makes it ([modifier]): a `TvCard` with the one TV focus (it grows under
 * its own picture's light), and under it an optional [caption] (its name, mostly), which turns the exact accent as the
 * poster takes focus. OK calls [onClick], hold OK [onLongClick]. A poster that is missing or fails shows [name] in its
 * place.
 */
@Composable
public fun TvGridPoster(
    poster: String?,
    name: String,
    caption: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    // Cut at the size the grid gives the card, which only its layout knows: asked for once it has been laid out.
    var width by remember { mutableIntStateOf(0) }
    val size =
        if (width > 0) with(LocalDensity.current) { DpSize(width.toDp(), (width / POSTER_ASPECT).toDp()) } else null
    val artwork = rememberCardArtwork(poster, size)
    val missing = poster == null || size != null && artwork.isMissing()
    TvCard(
        artwork = artwork,
        contentDescription = name,
        onClick = onClick,
        modifier = modifier.onSizeChanged { width = it.width },
        kind = CardKind.Poster,
        onLongClick = onLongClick,
        halo = rememberHaloArt(poster),
        width = Dp.Unspecified,
        label =
            caption?.let {
                {
                    val fg = VelvetTheme.colors.fg
                    val words = remember(this, fg) { nameInk(fg) }
                    CardLines(it, line = null, titleInk = words)
                }
            },
    ) {
        if (missing) NameInPlaceOfPicture(name)
        content()
    }
}

/**
 * A poster in a grid on the phone, for a title known only by its poster (a person's films): as wide as its cell, 2:3,
 * in Hanji's art, and under it its name and an optional [caption]. Tap calls [onClick]; [busy] shows the spinner over
 * it, while what the tap opens is looked up. The page it opens is learnt only then, so [origin]
 * (`rememberLateCoverOrigin`) is taken with it, and the poster flies into that page's hero; the hairline flies with
 * what stands on the picture, so no ghost of the poster's edge rides on it. As a finger lands, the hero is made ready.
 */
@Composable
public fun PhoneGridPoster(
    poster: String?,
    name: String,
    caption: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    origin: CoverOrigin? = null,
) {
    val artwork = rememberAsyncArtwork(poster, PhoneDecodeHeight * POSTER_ASPECT, PhoneDecodeHeight, arrives = true)
    val missing = poster == null || artwork.isMissing()
    val colors = VelvetTheme.colors
    val press = rememberPrewarmingPress(poster, logo = null)
    Column(modifier.pressable(onClick, scale = PressScale.TILE, contentDescription = name, source = press)) {
        Box(Modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT).artFrame(colors)) {
            Box(
                Modifier.fillMaxSize()
                    .then(origin?.modifier ?: Modifier)
                    .artGround(colors)
                    .paint(artwork, sizeToIntrinsics = false, contentScale = ContentScale.Crop)
            ) {
                if (missing) NameInPlaceOfPicture(name)
            }
            if (busy) {
                Box(Modifier.fillMaxSize().drawBehind { drawRect(colors.over) }, contentAlignment = Alignment.Center) {
                    Spinner(Modifier.testTag("poster:busy"))
                }
            }
            Spacer(Modifier.fillMaxSize().then(origin?.overlayModifier ?: Modifier).artRim(colors))
        }
        CardLines(name, caption)
    }
}

/** A title's name where its poster is missing, in the dim ink of the art's ground. */
@Composable
private fun BoxScope.NameInPlaceOfPicture(name: String) {
    val ink = VelvetTheme.colors.fgDim
    BasicText(
        name,
        modifier = Modifier.align(Alignment.Center).padding(VelvetSpacing.s2),
        style = VelvetTheme.type.cardTitle.copy(textAlign = TextAlign.Center),
        color = { ink },
        maxLines = FALLBACK_LINES,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * A small tag at the top left of a poster ("New episode"): the ground's words on the ink, round-ended (Hanji's tag
 * shape). Put it inside the `content` of a grid poster.
 */
@Composable
public fun BoxScope.PosterTag(text: String, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    BasicText(
        text,
        modifier =
            modifier
                .align(Alignment.TopStart)
                .padding(TagInset)
                .drawBehind { drawRoundRect(colors.fg, cornerRadius = CornerRadius(VelvetRadius.xs.toPx())) }
                .padding(horizontal = TagSide, vertical = TagRise),
        style = VelvetTheme.type.status,
        color = { colors.bg },
    )
}

/** What to say when a page has nothing to show: a title, a sentence, and (below, from the caller) what to do. */
@Composable
public fun PageMessage(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.s3)) {
        BasicText(title, style = type.title, color = { colors.fg })
        BasicText(body, style = type.story, color = { colors.fgDim })
        action()
    }
}

/** A poster-shaped placeholder in the art's ground, for a grid whose titles have not arrived. */
@Composable
public fun PosterSkeleton(modifier: Modifier = Modifier) {
    val ground = VelvetTheme.colors.surface2
    Box(
        modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT).drawBehind {
            drawRoundRect(ground, cornerRadius = CornerRadius(VelvetRadius.sm.toPx()))
        }
    )
}
