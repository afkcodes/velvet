package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.hanji.QualityTag
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.arrivesWhen
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.FactsLine
import codes.afk.velvet.core.ui.HomeLogo
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.eyebrowOrResume

// `.ph-words`, 20 dp in from each side: the eyebrow; the logo 10 under it (286 wide, at most 78 tall); the facts 12
// under that; the tags 10 under those (20 tall, 6 apart); the buttons 18 under them (52 tall, 10 apart).
private val LogoTop = 10.dp
private val LogoWidth = 286.dp
private val LogoHeight = 78.dp
private val FactsTop = 12.dp
private val TagsTop = 10.dp
private val TagsHeight = 20.dp
private val TagGap = 6.dp
private val ActionsTop = 18.dp
private val ActionGap = 10.dp
private val ActionCircle = 52.dp
private val ActionGlyph = 24.dp
private const val NAME_LINES = 2

/** Facts over the picture are its ink at 80 % (`.on-art .soft`). */
private const val SOFT = .8f

/**
 * A hero's words and buttons at its foot (`.ph-words`): the eyebrow, the logo (or the name), the facts, the quality
 * tags, then Play (Resume), My List and Details. [open] opens the title, its art flying to its page. All of it is on
 * the picture, in the scrim's ink.
 */
@Composable
internal fun HeroCopy(hero: HeroUi, actions: HomeActions, open: () -> Unit, modifier: Modifier = Modifier) {
    val type = VelvetTheme.type
    val ink = VelvetTheme.colors.onScrim
    Column(modifier.fillMaxWidth().padding(horizontal = VelvetSpacing.gutter)) {
        hero.eyebrowOrResume()?.let {
            BasicText(it.uppercase(), style = type.eyebrow, color = { ink }, maxLines = 1)
        }
        HomeLogo(
            hero.logo,
            hero.name,
            LogoWidth,
            LogoHeight,
            name = {
                BasicText(
                    hero.name,
                    style = type.display,
                    color = { ink },
                    maxLines = NAME_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            modifier = Modifier.padding(top = LogoTop).testTag("home:logo"),
        )
        FactsLine(hero.facts, Modifier.padding(top = FactsTop).testTag("home:meta"), type.meta, ink.copy(alpha = SOFT))
        Tags(hero, Modifier.padding(top = TagsTop))
        Actions(hero, actions, open, Modifier.padding(top = ActionsTop))
    }
}

/**
 * What the best releases carry ("4K", "Dolby Vision", "Atmos", "CC"). The words above stand on the copy's foot, so the
 * row never changes height while its page is on screen (the owner, 2026-11-23: nothing on the hero moves once shown).
 * It keeps its place while the tags are being asked about, and they fade in when they land; answered with none, it
 * stays an empty row until the page is next shown, which lays it out without one.
 */
@Composable
private fun Tags(hero: HeroUi, modifier: Modifier = Modifier) {
    // Read once, when the page is shown: an answer that comes while it is on screen changes what the row holds, never
    // whether it is there.
    val none = remember { hero.badgesKnown && hero.badges.isEmpty() }
    if (none) return
    val ink = VelvetTheme.colors.onScrim
    Row(
        modifier.height(TagsHeight).arrivesWhen(hero.badges.isNotEmpty()).testTag("home:badges"),
        horizontalArrangement = Arrangement.spacedBy(TagGap),
    ) {
        hero.badges.forEach { QualityTag(it, ink = ink) }
    }
}

/**
 * Play (or Resume, with the episode), Hanji's ink pill as wide as the row lets it be; My List, a circle that carries
 * its own dark and is on once saved; Details, the same.
 */
@Composable
private fun Actions(hero: HeroUi, actions: HomeActions, open: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ActionGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillButton(
            text = hero.resumeLabel ?: stringResource(R.string.home_play),
            onClick = {
                if (hero.resumeVideoId != null) actions.onResume(hero.type, hero.resumeVideoId)
                else actions.onPlayTitle(hero.type, hero.titleId)
            },
            modifier = Modifier.weight(1f).testTag("home:play"),
            kind = ButtonKind.Primary,
            size = ButtonSize.Large,
            icon = VelvetGlyph.Play,
            value = hero.resumeCode ?: hero.timeLeft,
            haptic = true,
        )
        actions.onToggleWatchlist?.let { toggle ->
            CircleButton(
                if (hero.onWatchlist) VelvetGlyph.Check else VelvetGlyph.Plus,
                stringResource(
                    if (hero.onWatchlist) R.string.home_remove_from_watchlist else R.string.home_add_to_watchlist
                ),
                { toggle(hero.type, hero.titleId) },
                Modifier.testTag("home:watchlist").semantics { toggleableState = ToggleableState(hero.onWatchlist) },
                diameter = ActionCircle,
                glyph = ActionGlyph,
                active = hero.onWatchlist,
            )
        }
        CircleButton(
            VelvetGlyph.Info,
            stringResource(R.string.home_details),
            open,
            Modifier.testTag("home:details"),
            diameter = ActionCircle,
            glyph = ActionGlyph,
        )
    }
}
