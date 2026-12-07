package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.designsystem.component.PreparedText
import codes.afk.velvet.core.designsystem.component.TextPreparer
import codes.afk.velvet.core.designsystem.component.prepared
import codes.afk.velvet.core.designsystem.component.rememberTextPreparer
import codes.afk.velvet.core.designsystem.theme.VelvetType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvCircleButton
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.BackdropBaker
import codes.afk.velvet.core.ui.factsText
import codes.afk.velvet.core.ui.HomeLogo
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.eyebrowOrResume

// `.th-words`: 48 in, 80 down, 440 wide. Its eyebrow (14), the logo's box 12 under it (52, at most 300 wide), the
// facts 10 under that (18), two lines of plot 8 under those (40): a fixed height, so the buttons 14 under it never
// move.
private val WordsTop = 80.dp
private val WordsWidth = 440.dp
private val EyebrowHeight = 14.dp
private val LogoTop = 12.dp
private val LogoWidth = 300.dp
private val LogoHeight = 52.dp
private val FactsTop = 10.dp
private val FactsHeight = 18.dp
private val PlotTop = 8.dp
private val PlotHeight = 40.dp
private val WordsHeight = EyebrowHeight + LogoTop + LogoHeight + FactsTop + FactsHeight + PlotTop + PlotHeight
private val ActionsTop = 14.dp
private val ActionGap = 12.dp
private val CircleGlyph = 22.dp
private const val PLOT_LINES = 2
private const val NAME_LINES = 2

/** Words over the picture that are not the title are its ink at 80 % (`.on-art .soft`). */
private const val SOFT = .8f

/** A button's words and the buttons' own dark do not overlap a neighbour's: they fade with no buffer of their own. */
private val NoBuffer = CompositingStrategy.ModulateAlpha

/**
 * The hero of the TV's Home (`.th-words`): the title's eyebrow, logo, facts and two lines of plot at the left of the
 * stage, and Play (Resume), Details and My List under them. The words cross-fade as the hero follows the card focus
 * rests on; the buttons stay put (they take focus through [play]: it is where focus starts, where Up from the first row
 * goes, and where Down from the top bar goes). While the viewer is [browsing] the rows, the buttons step aside (the
 * mock's `.th-follow`) and nothing else moves. [hero] null leaves the space empty.
 */
@Composable
internal fun TvHero(
    hero: HeroUi?,
    actions: HomeActions,
    play: FocusRequester,
    rows: FocusRequester,
    browsing: Boolean,
    baker: BackdropBaker,
    modifier: Modifier = Modifier,
) {
    val words by rememberHeroWords(hero, baker)
    val shown =
        animateFloatAsState(
            targetValue = if (browsing) 0f else 1f,
            animationSpec = tween(VelvetMotion.DimMillis, easing = VelvetMotion.standardEasing),
            label = "heroActions",
        )
    Column(modifier.padding(start = VelvetSpacing.tvEdge, top = WordsTop).width(WordsWidth)) {
        WordsFade(words, Modifier.height(WordsHeight)) { laidOut -> if (laidOut != null) HeroWords(laidOut) }
        if (hero != null) {
            Actions(
                hero,
                actions,
                play,
                rows,
                Modifier.padding(top = ActionsTop).graphicsLayer {
                    alpha = shown.value
                    compositingStrategy = NoBuffer
                },
            )
        }
    }
}

/** What the hero's words say: when it changes, they are laid out again and cross-fade to the new. */
@Immutable
private data class HeroWordsOf(
    val eyebrow: String,
    val logo: String?,
    val name: String,
    val facts: ImmutableList<String>,
    val plot: String,
)

/**
 * A hero's words laid out and drawn off the main thread ([TextPreparer]), in [ink]: the frame they come in on only
 * draws them. Two are the same when they say the same in the same ink, whatever pictures they were drawn into.
 */
@Stable
private class LaidOutWords(
    val words: HeroWordsOf,
    val ink: Color,
    val eyebrow: PreparedText,
    val facts: PreparedText,
    val plot: PreparedText,
) {
    override fun equals(other: Any?): Boolean = other is LaidOutWords && other.words == words && other.ink == ink

    override fun hashCode(): Int = 31 * words.hashCode() + ink.hashCode()
}

/**
 * [hero]'s eyebrow, facts and plot, laid out and drawn by [baker] (off the main thread) in their rooms; the words before
 * stay until they are ready, a frame or two later, and null is no hero. Traced as `home.heroWords`.
 */
@Composable
private fun rememberHeroWords(hero: HeroUi?, baker: BackdropBaker): State<LaidOutWords?> {
    val preparer = rememberTextPreparer()
    val type = VelvetTheme.type
    val ink = VelvetTheme.colors.onScrim.copy(alpha = SOFT)
    val eyebrow = hero?.eyebrowOrResume()?.uppercase().orEmpty()
    val words = hero?.let { HeroWordsOf(eyebrow, it.logo, it.name, it.facts, it.overview.orEmpty()) }
    val density = LocalDensity.current
    val rooms =
        remember(density) {
            with(density) {
                WordRooms(
                    WordsWidth.roundToPx(),
                    EyebrowHeight.roundToPx(),
                    FactsHeight.roundToPx(),
                    PlotHeight.roundToPx(),
                )
            }
        }
    return produceState<LaidOutWords?>(null, words, ink, type, preparer, rooms, baker) {
        value =
            words?.let {
                withContext(baker.context) { traced("home.heroWords") { preparer.layOut(it, type, ink, rooms) } }
            }
    }
}

/** The pixels of the words' rooms: as wide as the words' column, each as tall as its lines. */
@Immutable private data class WordRooms(val width: Int, val eyebrow: Int, val facts: Int, val plot: Int)

private fun TextPreparer.layOut(words: HeroWordsOf, type: VelvetType, ink: Color, rooms: WordRooms) =
    LaidOutWords(
        words,
        ink,
        eyebrow = prepare(AnnotatedString(words.eyebrow), type.eyebrow, ink, rooms.width, rooms.eyebrow),
        facts = prepare(factsText(words.facts, ink), type.meta, ink, rooms.width, rooms.facts),
        plot = prepare(AnnotatedString(words.plot), type.story, ink, rooms.width, rooms.plot, maxLines = PLOT_LINES),
    )

/** The title's eyebrow, logo (or name), facts and plot, each in its own fixed room. */
@Composable
private fun HeroWords(laidOut: LaidOutWords) {
    val words = laidOut.words
    val title = VelvetTheme.colors.onScrim
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.fillMaxWidth().height(EyebrowHeight).prepared(laidOut.eyebrow))
        HomeLogo(
            words.logo,
            words.name,
            LogoWidth,
            LogoHeight,
            name = {
                BasicText(
                    words.name,
                    style = VelvetTheme.type.title,
                    color = { title },
                    maxLines = NAME_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            modifier = Modifier.padding(top = LogoTop).testTag("home:logo"),
        )
        Spacer(Modifier.padding(top = FactsTop).fillMaxWidth().height(FactsHeight).prepared(laidOut.facts))
        Spacer(Modifier.padding(top = PlotTop).fillMaxWidth().height(PlotHeight).prepared(laidOut.plot))
    }
}

@Composable
private fun Actions(
    hero: HeroUi,
    actions: HomeActions,
    play: FocusRequester,
    rows: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.onPreviewKeyEvent { event -> event.isDown() && rows.requestFocus() },
        horizontalArrangement = Arrangement.spacedBy(ActionGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvPillButton(
            text = hero.resumeLabel ?: stringResource(R.string.home_play),
            onClick = {
                if (hero.resumeVideoId != null) actions.onResume(hero.type, hero.resumeVideoId)
                else actions.onPlayTitle(hero.type, hero.titleId)
            },
            modifier = Modifier.focusRequester(play).testTag("home:play"),
            kind = ButtonKind.Over,
            icon = VelvetGlyph.Play,
            value = hero.resumeCode ?: hero.timeLeft,
        )
        TvPillButton(
            text = stringResource(R.string.home_details),
            onClick = { actions.onOpenTitle(hero.type, hero.titleId) },
            modifier = Modifier.testTag("home:details"),
            kind = ButtonKind.Over,
            icon = VelvetGlyph.Info,
        )
        actions.onToggleWatchlist?.let { toggle ->
            TvCircleButton(
                if (hero.onWatchlist) VelvetGlyph.Check else VelvetGlyph.Plus,
                stringResource(
                    if (hero.onWatchlist) R.string.home_remove_from_watchlist else R.string.home_add_to_watchlist
                ),
                { toggle(hero.type, hero.titleId) },
                Modifier.testTag("home:watchlist"),
                glyph = CircleGlyph,
                active = hero.onWatchlist,
            )
        }
    }
}

private fun KeyEvent.isDown(): Boolean = type == KeyEventType.KeyDown && key == Key.DirectionDown
