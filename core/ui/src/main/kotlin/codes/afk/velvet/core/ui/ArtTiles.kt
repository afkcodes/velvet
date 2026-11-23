package codes.afk.velvet.core.ui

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.CardCaption
import codes.afk.velvet.core.designsystem.component.HeroArtAlignment
import codes.afk.velvet.core.designsystem.flight.CoverOrigin
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberCoverOrigin
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.motion.CoverShadow
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.PosterShadow
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.phoneHeight
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.phone.posterShadow
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.MetaPreview

/** A grid's tile, three to a line on the phone: what its picture is decoded at. */
private val GridWidth = 112.dp

/** Search's top result (`.topres .im`): 104 x 156, beside its name. */
private val TopWidth = 104.dp
private val TopHeight = 156.dp

private const val TILE_ASPECT = 2f / 3f

// `.vcard .lg`: centred at the foot, 10 dp in from the sides and the foot, at most 34 dp tall.
private val LogoInset = 10.dp
private val LogoMaxHeight = 34.dp
private const val NAME_LINES = 3

// `.vcard .im::after`: rgba(8, 8, 10) at .72 at the foot, .25 at 34 %, clear from 58 %.
private val ShadeInk = Color(0xFF08080A)
private const val SHADE_FOOT = .72f
private const val SHADE_MID = .25f
private const val SHADE_MID_AT = .34f
private const val SHADE_CLEAR_AT = .58f

/** `.grid3v .card .t`: the name 8 dp under the picture. */
private val GridNameTop = 8.dp

/**
 * A title's tile in a row on the phone (`.vcard`, 128 x 192): its backdrop cut as its hero cuts it, its logo at the
 * foot, and under it its name and [caption] ("2023 · Drama" unless said otherwise). Tap calls [onClick], which opens
 * the title's page, and the picture flies into that page's hero; a long press [onLongClick] (its menu).
 */
@Composable
public fun PhoneArtTile(
    title: MetaPreview,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = title.posterLine,
    onLongClick: (() -> Unit)? = null,
) {
    val width = CardKind.Poster.phoneWidth
    val height = CardKind.Poster.phoneHeight
    val picture = rememberAsyncArtwork(title.art.cover, width, height, arrives = true)
    val origin = rememberTileOrigin(title.flightKey, picture)
    Column(modifier.width(width).tapped(origin, title.art, onClick, onLongClick)) {
        TilePicture(title.art, picture, origin, width - LogoInset * 2, Modifier.fillMaxWidth().height(height))
        CardCaption(title.name, caption)
    }
}

/**
 * A title's tile in a grid on the phone (`.grid3v .vcard`): as wide as its cell, 2:3, and under it its name (13/17) and
 * an optional [caption] (12/17). [content] draws over the picture (a tag). A tile that opens the title's page says
 * which ([flight]): its picture flies there.
 */
@Composable
public fun PhoneGridArtTile(
    art: TitleArt,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
    onLongClick: (() -> Unit)? = null,
    flight: FlightKey? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val typography = VelvetTheme.typography
    val picture = rememberAsyncArtwork(art.cover, GridWidth, GridWidth / TILE_ASPECT, arrives = true)
    val origin = rememberTileOrigin(flight, picture)
    Column(modifier.tapped(origin, art, onClick, onLongClick)) {
        TilePicture(
            art,
            picture,
            origin,
            GridWidth - LogoInset * 2,
            Modifier.fillMaxWidth().aspectRatio(TILE_ASPECT),
            content,
        )
        BasicText(
            art.name,
            Modifier.padding(top = GridNameTop),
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
 * Search's top result's picture (`.topres .im`, 104 x 156): the backdrop cut as the hero cuts it, with no logo (the
 * name is beside it), under its soft shadow. Tap calls [onClick] and the picture flies into the title page's hero,
 * carrying its shadow; a long press [onLongClick].
 */
@Composable
public fun PhoneTopArtTile(
    title: MetaPreview,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val picture = rememberAsyncArtwork(title.art.cover, TopWidth, TopHeight, arrives = true)
    val origin = rememberTileOrigin(title.flightKey, picture, PosterShadow)
    Box(
        modifier
            .tapped(origin, title.art, onClick, onLongClick)
            .then(origin.cardModifier)
            .posterShadow()
            .size(TopWidth, TopHeight)
            .clip(VelvetShapes.art)
            .background(VelvetColors.card)
    ) {
        Box(
            Modifier.fillMaxSize()
                .then(origin.modifier)
                .paint(picture, alignment = HeroArtAlignment, contentScale = ContentScale.Crop)
        )
    }
}

/** A tile's side of its flight: its picture, cut as the hero cuts it, flies uncut. */
@Composable
private fun rememberTileOrigin(key: FlightKey?, picture: Painter, shadow: CoverShadow? = null): CoverOrigin {
    val aspect =
        remember(picture) {
            {
                val own = picture.intrinsicSize
                if (own.isSpecified && own.height > 0f) own.width / own.height else 0f
            }
        }
    return rememberCoverOrigin(key, shadow = shadow, crop = HeroArtAlignment, pictureAspect = aspect)
}

/**
 * Pressed as Uta's tiles are. As a finger lands, the title page's hero is made ready ([rememberHeroLookPrewarm]); a tap
 * takes the picture for its flight before it opens the page.
 */
@Composable
private fun Modifier.tapped(origin: CoverOrigin, art: TitleArt, onClick: () -> Unit, onLongClick: (() -> Unit)?) =
    pressable(
        onClick = {
            origin.take()
            onClick()
        },
        scale = PressScale.TILE,
        onLongClick = onLongClick,
        contentDescription = art.name,
        source = rememberPrewarmingPress(art),
    )

/** A press that gets the title page's hero ready as the finger lands. */
@Composable
private fun rememberPrewarmingPress(art: TitleArt): PressSource {
    val prewarm = rememberHeroLookPrewarm(art.cover, art.logo)
    return remember(prewarm) { PressSource().apply { onPress = { down -> if (down) prewarm() } } }
}

/**
 * The picture of a tile: the backdrop cut as the hero cuts it, under the tile's shade with the logo at its foot, or the
 * poster with the name. The picture flies ([CoverOrigin.modifier]), drawn uncut so the flyer opens from the tile's cut
 * to the hero's, and turns into the hero's look; the shade and the logo fly with it ([CoverOrigin.overlayModifier]) and
 * leave it sooner, coming back as it nears the tile home: none of it pops in or out as the flyer leaves or lands, and
 * no ghost of the logo follows the picture up. [content] (a tag) stays where it is.
 */
@Composable
private fun TilePicture(
    art: TitleArt,
    picture: Painter,
    origin: CoverOrigin,
    logoWidth: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier.clip(VelvetShapes.art)) {
        Box(
            Modifier.fillMaxSize()
                .then(origin.modifier)
                .background(VelvetColors.card)
                .paint(picture, alignment = HeroArtAlignment, contentScale = ContentScale.Crop)
        )
        Box(Modifier.fillMaxSize().then(origin.overlayModifier).tileShade()) {
            val logo = art.logo
            if (art.background != null && logo != null) {
                TileLogo(logo, art.name, logoWidth)
            } else {
                BasicText(
                    art.name,
                    Modifier.align(Alignment.BottomCenter).padding(LogoInset),
                    style =
                        VelvetTheme.typography.cardTitle.copy(color = VelvetColors.fg, textAlign = TextAlign.Center),
                    maxLines = NAME_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        content()
    }
}

/** The logo, centred at the tile's foot, 10 dp in, at most [width] wide and 34 dp tall. */
@Composable
private fun BoxScope.TileLogo(logo: String, name: String, width: Dp) {
    CardLogo(
        logo,
        width,
        LogoMaxHeight,
        name,
        Modifier.align(Alignment.BottomCenter)
            .offset(y = CardLogoRoom - LogoInset)
            .width(width + CardLogoRoom * 2)
            .height(LogoMaxHeight + CardLogoRoom * 2),
    )
}

/** The tile's shade from its foot, so its logo or name reads on any picture. */
private fun Modifier.tileShade(): Modifier = drawWithCache {
    val shade =
        Brush.verticalGradient(
            0f to ShadeInk.copy(alpha = 0f),
            (1f - SHADE_CLEAR_AT) to ShadeInk.copy(alpha = 0f),
            (1f - SHADE_MID_AT) to ShadeInk.copy(alpha = SHADE_MID),
            1f to ShadeInk.copy(alpha = SHADE_FOOT),
        )
    onDrawBehind { drawRect(shade) }
}
