package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SoftArt
import codes.afk.velvet.core.designsystem.hanji.QualityTag
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.HeroLogo
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.player.ReleaseUi
import codes.afk.velvet.feature.player.StartingUi

// `.start`: the logo at most 260 x 72, the ring 26 below it (52 dp), the episode 16 below that and the release 6 below.
// A film has no episode line: its release stands where the episode would, 16 below the ring.
private val LogoWidth = 260.dp
private val LogoHeight = 72.dp
private val RingAbove = 26.dp
private val RingSize = 52.dp
private val WhatAbove = 16.dp
private val FromAbove = 6.dp
private const val LOGO_TAG = "player:starting:logo"
private const val RING_TAG = "player:starting:ring"
private const val RELEASE_TAG = "player:starting:release"
private val FromGap = 6.dp

/** The art is read about as small as `SoftArt` lays it out: an eighth of the screen and its bleed. */
private val ArtWidth = 120.dp
private val ArtHeight = 60.dp

/** While a video starts, the title's own art fills the screen, soft and dark (`.start .bg`), laid out small. */
@Composable
internal fun StartArt(url: String, modifier: Modifier = Modifier) {
    SoftArt(rememberArtwork(url, ArtWidth, ArtHeight, arrives = true), modifier.fillMaxSize())
}

/**
 * What is starting and from where (the mock's `pl-start`): the title's logo as a light silhouette (its name where it
 * has none or it cannot be loaded), the buffer's fill in a ring, the episode, and the release's badges and source.
 * [percent] is the buffer's fill.
 */
@Composable
internal fun StartWords(starting: StartingUi, title: String, percent: Int, modifier: Modifier = Modifier) {
    val type = VelvetTheme.type
    val colors = VelvetTheme.colors
    Column(modifier.testTag("player:starting"), horizontalAlignment = Alignment.CenterHorizontally) {
        HeroLogo(
            starting.logo,
            isDark = true,
            contentDescription = title,
            LogoWidth,
            LogoHeight,
            name = {
                BasicText(
                    title,
                    style = type.title,
                    color = { colors.onScrim },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            modifier = Modifier.testTag(LOGO_TAG),
        )
        Spacer(Modifier.height(RingAbove))
        Box(
            Modifier.testTag(RING_TAG).size(RingSize).ring(RingSpec.Start, colors) { percent / PERCENT },
            Alignment.Center,
        ) {
            BasicText("$percent%", style = type.mono, color = { colors.onScrim })
        }
        starting.what?.let {
            Spacer(Modifier.height(WhatAbove))
            BasicText(
                it,
                style = type.body.copy(textAlign = TextAlign.Center),
                color = { colors.onScrim },
                maxLines = 1,
            )
        }
        starting.release?.let {
            // Under the episode it is a caption (6); with no episode it takes the episode's place (16).
            Spacer(Modifier.height(if (starting.what != null) FromAbove else WhatAbove))
            ReleaseLine(it)
        }
    }
}

private const val PERCENT = 100f

/** The release's badges, then "· RealDebrid". */
@Composable
private fun ReleaseLine(release: ReleaseUi) {
    val colors = VelvetTheme.colors
    Row(
        Modifier.testTag(RELEASE_TAG),
        horizontalArrangement = Arrangement.spacedBy(FromGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        release.badges.forEach { QualityTag(it, ink = colors.onScrim) }
        release.source?.let { BasicText("· $it", style = VelvetTheme.type.caption, color = { colors.fgDim }) }
    }
}
