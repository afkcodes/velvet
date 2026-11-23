package codes.afk.velvet.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.CardCaption
import codes.afk.velvet.core.designsystem.flight.CoverOrigin
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberCoverOrigin
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.phoneHeight
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.MetaPreview

/**
 * What a card of a title shows (the owner's art cards, 2026-11-23): the backdrop its title page opens on, with its
 * logo, so the picture tapped is the picture the page opens on. A title with no backdrop shows its [poster] cropped to
 * its top, with its [name] in words.
 */
@Immutable
public data class TitleArt(val name: String, val background: String?, val logo: String?, val poster: String?) {
    /** What the card shows and hands its title page: the backdrop, else the poster. */
    val cover: String?
        get() = background ?: poster
}

/** This title's art, as its card shows it. */
public val MetaPreview.art: TitleArt
    get() = TitleArt(name, background, logo, poster)

/** Where an art card lays its logo: in from the left, up from the foot, and at most this share wide and this tall. */
private class LogoPlace(val start: Dp, val bottom: Dp, val widthShare: Float, val maxHeight: Dp)

// `.artcard .lg`, `.grid2 .artcard .lg` and `.topres2 .artcard .lg`.
private val RowLogo = LogoPlace(12.dp, 11.dp, .58f, 38.dp)
private val GridLogo = LogoPlace(9.dp, 8.dp, .58f, 28.dp)
private val WideLogo = LogoPlace(14.dp, 14.dp, .62f, 52.dp)

private const val WIDE_ASPECT = 16f / 9f

/** A grid's card, two to a row on the phone: what its picture is decoded at. */
private val GridWidth = 175.dp

/** A full-width card on the phone (Search's top result). */
private val WideWidth = 361.dp
private const val NAME_LINES = 2

// `.artcard .im::after`: rgba(8, 8, 10) at .62 at the foot, .18 at 46 %, clear from 70 %.
private val ShadeInk = Color(0xFF08080A)
private const val SHADE_FOOT = .62f
private const val SHADE_MID = .18f
private const val SHADE_MID_AT = .46f
private const val SHADE_CLEAR_AT = .70f

/** `.grid2 .card .t`: the name 8 dp under the picture. */
private val GridNameTop = 8.dp

/**
 * A title's card in a row on the phone (`.artcard`, 236 x 133): its backdrop and logo, and under it its name and
 * [caption] ("2023 · Drama" unless said otherwise). Tap calls [onClick], which opens the title's page, and the picture
 * flies into that page's hero; a long press [onLongClick] (its menu).
 */
@Composable
public fun PhoneArtCard(
    title: MetaPreview,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = title.posterLine,
    onLongClick: (() -> Unit)? = null,
) {
    val origin = rememberCoverOrigin(title.flightKey)
    val width = CardKind.Wide.phoneWidth
    val height = CardKind.Wide.phoneHeight
    Column(modifier.width(width).tappedCard(origin, onClick, onLongClick, title.name)) {
        ArtPicture(title.art, origin, RowLogo, width, height, Modifier.fillMaxWidth().height(height))
        CardCaption(title.name, caption)
    }
}

/**
 * A title's card in a grid on the phone (`.grid2 .artcard`): as wide as its cell, 16:9, its logo smaller, and under it
 * its name (13/17) and an optional [caption]. [content] draws over the picture (a tag). A card that opens the title's
 * page says which ([flight]): its picture flies there.
 */
@Composable
public fun PhoneGridArtCard(
    art: TitleArt,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
    onLongClick: (() -> Unit)? = null,
    flight: FlightKey? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val origin = rememberCoverOrigin(flight)
    val typography = VelvetTheme.typography
    Column(modifier.tappedCard(origin, onClick, onLongClick, art.name)) {
        ArtPicture(
            art,
            origin,
            GridLogo,
            GridWidth,
            GridWidth / WIDE_ASPECT,
            Modifier.fillMaxWidth().aspectRatio(WIDE_ASPECT),
            content,
        )
        BasicText(
            art.name,
            Modifier.padding(top = GridNameTop),
            style = typography.gridTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (caption != null) BasicText(caption, style = typography.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A title's art across the page (`.topres2 .artcard`: Search's top result), 16:9 with a larger logo and no words under
 * it. Tap calls [onClick] and the picture flies into the title page's hero; a long press [onLongClick].
 */
@Composable
public fun PhoneWideArt(
    title: MetaPreview,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val origin = rememberCoverOrigin(title.flightKey)
    ArtPicture(
        title.art,
        origin,
        WideLogo,
        WideWidth,
        WideWidth / WIDE_ASPECT,
        modifier.fillMaxWidth().aspectRatio(WIDE_ASPECT).tappedCard(origin, onClick, onLongClick, title.name),
    )
}

/** Pressed as Uta's tiles are; a tap takes the picture for its flight before it opens the page. */
@Composable
private fun Modifier.tappedCard(
    origin: CoverOrigin,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    name: String,
): Modifier =
    pressable(
        onClick = {
            origin.take()
            onClick()
        },
        scale = PressScale.TILE,
        onLongClick = onLongClick,
        contentDescription = name,
    )

/**
 * The picture of an art card, decoded at [width] by [height]: the backdrop under the card's shade with the logo at
 * [place], or the poster's top with the name. Only the picture itself flies ([CoverOrigin.modifier]); the shade, the
 * logo and [content] go with the card while it is away ([CoverOrigin.cardModifier]).
 */
@Composable
private fun ArtPicture(
    art: TitleArt,
    origin: CoverOrigin,
    place: LogoPlace,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val backdrop = art.background
    val picture = rememberAsyncArtwork(art.cover, width, height, arrives = true)
    Box(modifier.then(origin.cardModifier).clip(VelvetShapes.art).background(VelvetColors.card)) {
        Image(
            picture,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().then(origin.modifier),
            alignment = if (backdrop == null) Alignment.TopCenter else Alignment.Center,
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.fillMaxSize().cardShade())
        val logo = art.logo
        if (backdrop != null && logo != null) {
            CardLogo(
                logo,
                width * place.widthShare,
                place.maxHeight,
                art.name,
                Modifier.align(Alignment.BottomStart)
                    .offset(place.start - CardLogoRoom, CardLogoRoom - place.bottom)
                    .width(width * place.widthShare + CardLogoRoom * 2)
                    .height(place.maxHeight + CardLogoRoom * 2),
            )
        } else {
            NameOnArt(art.name, place)
        }
        content()
    }
}

/** The name in words where a logo would be, for a title that has none. */
@Composable
private fun BoxScope.NameOnArt(name: String, place: LogoPlace) {
    BasicText(
        name,
        Modifier.align(Alignment.BottomStart).padding(start = place.start, end = place.start, bottom = place.bottom),
        style = VelvetTheme.typography.cardTitle.copy(color = VelvetColors.fg),
        maxLines = NAME_LINES,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The card's shade from its foot, so its logo or name reads on any picture. */
private fun Modifier.cardShade(): Modifier = drawWithCache {
    val shade =
        Brush.verticalGradient(
            0f to ShadeInk.copy(alpha = 0f),
            (1f - SHADE_CLEAR_AT) to ShadeInk.copy(alpha = 0f),
            (1f - SHADE_MID_AT) to ShadeInk.copy(alpha = SHADE_MID),
            1f to ShadeInk.copy(alpha = SHADE_FOOT),
        )
    onDrawBehind { drawRect(shade) }
}
