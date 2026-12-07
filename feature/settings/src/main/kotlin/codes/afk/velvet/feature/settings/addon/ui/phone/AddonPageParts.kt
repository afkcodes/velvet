package codes.afk.velvet.feature.settings.addon.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.core.designsystem.hanji.StatusPill
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.ChipLabel
import codes.afk.velvet.core.designsystem.phone.TitleUnderTopBar
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.addon.AddonConnection
import codes.afk.velvet.feature.settings.addon.AddonOffer
import codes.afk.velvet.feature.settings.addon.AddonPage
import java.util.Locale
import kotlin.time.Duration

// The head: under the top bar where a page's title stands; a 64 dp tile, 16 dp to the name; the status 6 dp under it.
private val TileSize = 64.dp
private val HeadGap = 16.dp
private val StatusTop = 6.dp

// What it provides and what it says of itself: 16 dp under what is above, 8 dp between chips.
private val BlockTop = 16.dp
private val ChipGap = 8.dp

/** The tile, the add-on's name and how it is answering. */
@Composable
internal fun AddonHead(page: AddonPage, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Row(
        modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = VelvetSpacing.gutter, end = VelvetSpacing.gutter, top = TitleUnderTopBar),
        horizontalArrangement = Arrangement.spacedBy(HeadGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The name's first letter, in the ground's ink on the page's: add-ons' own logos vary too much to stand here.
        Box(
            Modifier.size(TileSize).drawBehind {
                drawRoundRect(colors.fg, cornerRadius = CornerRadius(VelvetRadius.md.toPx()))
            },
            contentAlignment = Alignment.Center,
        ) {
            BasicText(page.name.take(1).uppercase(), style = type.title, color = { colors.bg })
        }
        Column {
            BasicText(
                page.name,
                Modifier.cssLineBox(type.title),
                style = type.title,
                color = { colors.fg },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            StatusLine(page, Modifier.padding(top = StatusTop).testTag("addon:status"))
        }
    }
}

/** How it is answering: a status pill while it is connected, not answering or being checked; else plain words. */
@Composable
private fun StatusLine(page: AddonPage, modifier: Modifier = Modifier) {
    val words = page.statusWords()
    val status =
        when {
            page.isChecking -> Status.Waiting
            page.connection == AddonConnection.Connected -> Status.Ready
            page.connection == AddonConnection.NotAnswering -> Status.Warning
            else -> null
        }
    if (status == null) {
        val ink = VelvetTheme.colors.fgDim
        BasicText(words, modifier, style = VelvetTheme.type.sub, color = { ink }, maxLines = 1)
        return
    }
    val glyph =
        when (status) {
            Status.Ready -> VelvetGlyph.Check
            Status.Waiting -> VelvetGlyph.Hourglass
            Status.Warning -> VelvetGlyph.Warning
        }
    StatusPill(words, status, modifier, icon = glyph)
}

/** "Connected · answered in 0.4 s", "Not answering", "Checking…", as much as is known. */
@Composable
private fun AddonPage.statusWords(): String =
    when {
        isChecking -> stringResource(R.string.addon_checking)
        connection == AddonConnection.Connected && lastAnswerTook != null ->
            stringResource(R.string.addon_connected_in, secondsLabel(lastAnswerTook))
        connection == AddonConnection.Connected -> stringResource(R.string.settings_status_connected)
        connection == AddonConnection.NotAnswering -> stringResource(R.string.settings_status_not_answering)
        connection == AddonConnection.Off -> stringResource(R.string.settings_status_off)
        else -> stringResource(R.string.addon_not_checked)
    }

/** What the add-on provides, as chips that only say so; then what it says of itself. */
@Composable
internal fun AddonOffers(page: AddonPage, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column(modifier) {
        if (page.offers.isNotEmpty()) {
            FlowRow(
                Modifier.padding(start = VelvetSpacing.gutter, end = VelvetSpacing.gutter, top = BlockTop),
                horizontalArrangement = Arrangement.spacedBy(ChipGap),
                verticalArrangement = Arrangement.spacedBy(ChipGap),
            ) {
                page.offers.forEach { offer -> ChipLabel(stringResource(offer.label), icon = offer.icon) }
            }
        }
        val description = remember(page.description) { page.description?.takeIf { it.isNotBlank() } }
        if (description != null) {
            BasicText(
                description,
                Modifier.padding(start = VelvetSpacing.gutter, end = VelvetSpacing.gutter, top = BlockTop),
                style = type.story,
                color = { colors.fgDim },
            )
        }
    }
}

private val AddonOffer.label: Int
    get() =
        when (this) {
            AddonOffer.Streams -> R.string.settings_offers_streams
            AddonOffer.Catalogs -> R.string.settings_offers_catalogs
            AddonOffer.Details -> R.string.settings_offers_details
            AddonOffer.Subtitles -> R.string.settings_offers_subtitles
            AddonOffer.Search -> R.string.addon_offers_search
        }

private val AddonOffer.icon: VelvetGlyph
    get() =
        when (this) {
            AddonOffer.Streams -> VelvetGlyph.Play
            AddonOffer.Catalogs -> VelvetGlyph.Movies
            AddonOffer.Details -> VelvetGlyph.Info
            AddonOffer.Subtitles -> VelvetGlyph.Captions
            AddonOffer.Search -> VelvetGlyph.Search
        }

private const val TENTHS_UNDER_SECONDS = 10

/** "0.4 s" under ten seconds, "12 s" from ten up: how long an add-on took to answer. Pure. */
internal fun secondsLabel(duration: Duration): String {
    val seconds = duration.inWholeMilliseconds / MILLIS_PER_SECOND
    return if (seconds < TENTHS_UNDER_SECONDS) String.format(Locale.US, "%.1f s", seconds) else "${seconds.toInt()} s"
}

private const val MILLIS_PER_SECOND = 1_000.0
