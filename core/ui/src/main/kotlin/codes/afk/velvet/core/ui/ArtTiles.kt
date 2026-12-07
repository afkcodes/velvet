package codes.afk.velvet.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.HeroArtAlignment
import codes.afk.velvet.core.designsystem.flight.CoverOrigin
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberCoverOrigin
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.hanji.CardLines
import codes.afk.velvet.core.designsystem.hanji.artFrame
import codes.afk.velvet.core.designsystem.hanji.artGround
import codes.afk.velvet.core.designsystem.hanji.artRim
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.phoneHeight
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.MetaPreview

/** A grid's tile, three to a line on the phone: what its picture is decoded at. */
private val GridWidth = 112.dp

/** Search's top result (`.topres .im`): 104 x 156, beside its name. */
private val TopWidth = 104.dp
private val TopHeight = 156.dp

private const val TILE_ASPECT = 2f / 3f

/**
 * A title's tile in a row on the phone (`.vv-tile`, 128 x 192): its backdrop cut as its hero cuts it, under the shade
 * at its foot with its logo there, in Hanji's art; under it its name and [caption] ("2026 · Documentary" unless said
 * otherwise). Tap calls [onClick], which opens the title's page, and the picture flies into that page's hero; a long
 * press [onLongClick] (its menu).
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
        TilePicture(title.art, picture, origin, width, Modifier.fillMaxWidth().height(height))
        CardLines(title.name, caption)
    }
}

/**
 * A title's tile in a grid on the phone: as wide as its cell, 2:3, and under it its name and an optional [caption].
 * [content] draws over the picture (a tag). A tile that opens the title's page says which ([flight]): its picture flies
 * there.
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
    val picture = rememberAsyncArtwork(art.cover, GridWidth, GridWidth / TILE_ASPECT, arrives = true)
    val origin = rememberTileOrigin(flight, picture)
    Column(modifier.tapped(origin, art, onClick, onLongClick)) {
        TilePicture(art, picture, origin, GridWidth, Modifier.fillMaxWidth().aspectRatio(TILE_ASPECT), content)
        CardLines(art.name, caption)
    }
}

/**
 * Search's top result's picture (`.topres .im`, 104 x 156): the backdrop cut as the hero cuts it, with no logo (the
 * name is beside it), in Hanji's art. Tap calls [onClick] and the picture flies into the title page's hero; a long
 * press [onLongClick].
 */
@Composable
public fun PhoneTopArtTile(
    title: MetaPreview,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val picture = rememberAsyncArtwork(title.art.cover, TopWidth, TopHeight, arrives = true)
    val origin = rememberTileOrigin(title.flightKey, picture)
    Box(
        modifier
            .tapped(origin, title.art, onClick, onLongClick)
            .then(origin.cardModifier)
            .size(TopWidth, TopHeight)
            .artFrame(VelvetTheme.colors)
    ) {
        Box(
            Modifier.fillMaxSize()
                .then(origin.modifier)
                .artGround(VelvetTheme.colors)
                .paint(
                    picture,
                    sizeToIntrinsics = false,
                    alignment = HeroArtAlignment,
                    contentScale = ContentScale.Crop,
                )
        )
        // The hairline stands on the picture and flies as what stands on it does: no ghost of it rides the flyer.
        Spacer(Modifier.fillMaxSize().then(origin.overlayModifier).artRim(VelvetTheme.colors))
    }
}

/** A tile's side of its flight: its picture, cut as the hero cuts it, flies uncut. */
@Composable
private fun rememberTileOrigin(key: FlightKey?, picture: Painter): CoverOrigin {
    val aspect =
        remember(picture) {
            {
                val own = picture.intrinsicSize
                if (own.isSpecified && own.height > 0f) own.width / own.height else 0f
            }
        }
    return rememberCoverOrigin(key, radius = VelvetRadius.sm, crop = HeroArtAlignment, pictureAspect = aspect)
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
        source = rememberPrewarmingPress(art.cover, art.logo),
    )

/** A press that gets the hero of the title page opened with [cover] ready as the finger lands, and its [logo]. */
@Composable
internal fun rememberPrewarmingPress(cover: String?, logo: String?): PressSource {
    val prewarm = rememberHeroLookPrewarm(cover, logo)
    return remember(prewarm) { PressSource().apply { onPress = { down -> if (down) prewarm() } } }
}

/**
 * The picture of a tile, [width] wide, in Hanji's art: the backdrop cut as the hero cuts it, under the shade at its
 * foot with the logo there, or the poster with the name ([TileFoot]), and the hairline over them (`.vv-art::after`).
 * The picture flies ([CoverOrigin.modifier]), drawn uncut so the flyer opens from the tile's cut to the hero's, and
 * turns into the hero's look; the shade, the logo and the hairline fly with it ([CoverOrigin.overlayModifier]) and
 * leave it sooner, coming back as it nears the tile home: none of it pops in or out as the flyer leaves or lands, and
 * no ghost of the logo or of the tile's edge rides on the picture as it opens to the hero. [content] (a tag) stays
 * where it is.
 */
@Composable
private fun TilePicture(
    art: TitleArt,
    picture: Painter,
    origin: CoverOrigin,
    width: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val colors = VelvetTheme.colors
    // The ground flies with the picture and the hairline with what stands on it: nothing is left where the tile was.
    Box(modifier.artFrame(colors)) {
        Box(
            Modifier.fillMaxSize()
                .then(origin.modifier)
                .artGround(colors)
                .paint(
                    picture,
                    sizeToIntrinsics = false,
                    alignment = HeroArtAlignment,
                    contentScale = ContentScale.Crop,
                )
        )
        TileFoot(art, width, Modifier.fillMaxSize().then(origin.overlayModifier).artRim(colors))
        content()
    }
}
