package codes.afk.velvet.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.flight.CoverOrigin
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberCoverOrigin
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvLiftSurface

private const val POSTER_ASPECT = 2f / 3f
private val DecodeHeight = 198.dp

/** `.grid3 .card .t`: the title 8 dp under the picture. */
private val GridTitleTop = 8.dp
private const val FALLBACK_LINES = 4

/**
 * A poster in a grid on the phone (`.grid3 .card`): it fills the width its cell gives it and is [height] tall, radius
 * 8, with the title's [name] on the card when there is no picture; under it the [name] (13/17) and an optional
 * [caption] (a year, 12/17). [content] draws over the picture (a tag, the progress bar, the watched tick). Tap calls
 * [onClick], a long press [onLongClick]; it goes down to 96.5 % as Uta's tiles do. A poster that opens a title's page
 * says which ([flight]): tapped, its picture flies into that page's hero, and back on Back.
 */
@Composable
public fun PhoneGridPoster(
    poster: String?,
    name: String,
    caption: String?,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    flight: FlightKey? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val typography = VelvetTheme.typography
    val origin = rememberCoverOrigin(flight)
    val tapped = {
        origin.take()
        onClick()
    }
    Column(modifier.pressable(tapped, PressScale.TILE, onLongClick = onLongClick, contentDescription = name)) {
        PosterArt(
            poster,
            name,
            Modifier.fillMaxWidth().height(height),
            decodeHeight = height,
            arrives = true,
            origin = origin,
            content = content,
        )
        BasicText(
            name,
            Modifier.padding(top = GridTitleTop),
            style = typography.gridTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (caption != null) {
            BasicText(caption, style = typography.gridMeta, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * A poster in a grid on TV: the same card, focused by size and shadow (1.07, soft shadow; never a border. OK calls
 * [onClick], hold OK [onLongClick].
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
    Column(modifier.semantics { contentDescription = name }) {
        TvLiftSurface(onClick, VelvetShapes.art, Modifier.fillMaxWidth(), onLongClick) {
            PosterArt(poster, name, Modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT), content = content)
        }
        if (caption != null) PosterCaption(caption)
    }
}

@Composable
private fun PosterArt(
    poster: String?,
    name: String,
    modifier: Modifier = Modifier,
    decodeHeight: Dp = DecodeHeight,
    arrives: Boolean = false,
    origin: CoverOrigin? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val artwork = rememberAsyncArtwork(poster, decodeHeight * POSTER_ASPECT, decodeHeight, arrives = arrives)
    val flies = origin?.modifier ?: Modifier
    Box(modifier.clip(VelvetShapes.art).then(flies).background(VelvetColors.card)) {
        Image(artwork, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (poster == null || artwork.isMissing()) {
            BasicText(
                name,
                modifier = Modifier.align(Alignment.Center).padding(VelvetSpacing.sm),
                style = VelvetTheme.typography.cardTitle.copy(color = VelvetColors.fg2, textAlign = TextAlign.Center),
                maxLines = FALLBACK_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        content()
    }
}

@Composable
private fun PosterCaption(text: String) {
    BasicText(
        text,
        modifier = Modifier.padding(top = 6.dp),
        style = VelvetTheme.typography.meta,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * A small white tag at the top left of a poster ("New episode"): page-coloured text on white, radius 5. Put it inside
 * the `content` of a grid poster.
 */
@Composable
public fun BoxScope.PosterTag(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier =
            modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .background(VelvetColors.action, RoundedCornerShape(5.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp),
        style = VelvetTheme.typography.chip.copy(color = VelvetColors.onAction),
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
    val typography = VelvetTheme.typography
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        BasicText(title, style = typography.sectionTitle)
        BasicText(body, style = typography.body)
        action()
    }
}

/** A poster-shaped placeholder in the card colour, for a grid whose titles have not arrived. */
@Composable
public fun PosterSkeleton(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT).background(VelvetColors.card, VelvetShapes.art))
}
