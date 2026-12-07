package codes.afk.velvet.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.hanji.TvFocusCircle
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.CastMember
import kotlinx.coroutines.launch

// No mock has a cast row: the picture is a circle, the name under it a card's title and the character its line.
private val TileWidth = 92.dp
private val TilePhoto = 76.dp
private val TvTileWidth = 116.dp
private val TvTilePhoto = 96.dp
private val WordsTop = 8.dp
private const val WORD_LINES = 3
private const val GLYPH_SHARE = .42f

/**
 * A person's picture as a circle [size] across, or a quiet person's glyph where there is no picture or it did not load.
 * [arrives]: it fades in when it comes from the disk or the network (the phone).
 */
@Composable
public fun PersonPhoto(photo: String?, size: Dp, modifier: Modifier = Modifier, arrives: Boolean = false) {
    val picture = rememberAsyncArtwork(photo, size, size, arrives = arrives)
    Box(
        modifier.size(size).clip(VelvetShapes.circle).background(VelvetTheme.colors.surface),
        contentAlignment = Alignment.Center,
    ) {
        if (photo == null || picture.isMissing()) {
            VelvetIcon(VelvetGlyph.Person, null, Modifier.size(size * GLYPH_SHARE), tint = VelvetTheme.colors.fgDim)
        }
        Image(
            picture,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            // A portrait's face is in its upper half.
            alignment = Alignment.TopCenter,
        )
    }
}

/** Someone in the cast on the phone: their picture, their name and the character. Tap calls [onClick]. */
@Composable
public fun PhoneCastTile(member: CastMember, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .width(tileWidth())
            .pressable(onClick, scale = PressScale.TILE, contentDescription = member.spoken)
            .clearAndSetSemantics {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PersonPhoto(member.photo, TilePhoto, arrives = true)
        val colors = VelvetTheme.colors
        CastWords(member, tileWidth(), remember(colors) { ColorProducer { colors.fg } })
    }
}

/** A still block in the shape of a [PhoneCastTile], as tall as one, while the cast is looked up. */
@Composable
public fun PhoneCastPlaceholder(modifier: Modifier = Modifier) {
    Column(modifier.width(tileWidth()), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.size(TilePhoto).background(VelvetTheme.colors.surface, VelvetShapes.circle))
        BasicText("", Modifier.padding(top = WordsTop), style = VelvetTheme.type.cardTitle, minLines = WORD_LINES)
    }
}

/**
 * Someone in the cast on TV: the circle takes focus and grows, and the name under it turns the exact accent. OK calls
 * [onClick].
 */
@Composable
public fun TvCastTile(member: CastMember, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // The circle alone takes focus, so the page is asked to show the words under it too.
    val whole = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    val name = remember(colors, progress) { progress.ink(colors.fg, colors.accent) }
    Column(
        modifier
            .width(TvTileWidth)
            .bringIntoViewRequester(whole)
            .onFocusChanged { if (it.hasFocus) scope.launch { whole.bringIntoView() } }
            .semantics { contentDescription = member.spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TvFocusCircle(onClick, progress = progress) { PersonPhoto(member.photo, TvTilePhoto) }
        CastWords(member, TvTileWidth, name, Modifier.clearAndSetSemantics {})
    }
}

/** A tile grows with the font, so a larger one keeps its words whole. */
@Composable private fun tileWidth(): Dp = TileWidth * LocalDensity.current.fontScale.coerceAtLeast(1f)

/** How a screen reader says who this is. */
private val CastMember.spoken: String
    get() = listOfNotNull(name, character).joinToString(", ")

/**
 * The name in [name], then the character in the quiet ink, in [WORD_LINES] lines whatever they need: a long name leaves
 * the character less, and every tile of a row is as tall as the next. No line breaks inside a word: one too long for a
 * line of [width] ends with an ellipsis ([wholeWords]).
 */
@Composable
private fun CastWords(member: CastMember, width: Dp, name: ColorProducer, modifier: Modifier = Modifier) {
    val type = VelvetTheme.type
    val colors = VelvetTheme.colors
    val measurer = rememberTextMeasurer()
    val line = with(LocalDensity.current) { width.toPx() }
    val words =
        remember(member, type, colors, measurer, line) {
            fun fitted(text: String, style: TextStyle) =
                text.wholeWords(line) { measurer.measure(it, style, softWrap = false).size.width.toFloat() }
            buildAnnotatedString {
                append(fitted(member.name, type.cardTitle))
                member.character?.let { character ->
                    append('\n')
                    withStyle(type.sub.toSpanStyle().copy(color = colors.fgDim)) {
                        append(fitted(character, type.sub))
                    }
                }
            }
        }
    val style = remember(type) { type.cardTitle.copy(textAlign = TextAlign.Center) }
    BasicText(
        words,
        modifier.padding(top = WordsTop).fillMaxWidth(),
        style = style,
        color = name,
        minLines = WORD_LINES,
        maxLines = WORD_LINES,
        overflow = TextOverflow.Ellipsis,
    )
}
