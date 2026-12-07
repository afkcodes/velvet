package codes.afk.velvet.feature.settings.addon.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.GlassTag
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.addon.AddonConnection
import codes.afk.velvet.feature.settings.addon.AddonOffer
import codes.afk.velvet.feature.settings.addon.AddonPage
import java.util.Locale
import kotlin.time.Duration

// `.ahead`: 58 dp under the status bar (the mock's 92 under its 34 dp bar), 20 dp in; a 64 dp tile, 16 dp to the
// name; the status line 4 dp under the name.
private val HeadTop = 58.dp
internal val PageSide = 20.dp
private val TileSize = 64.dp
private val TileShape = RoundedCornerShape(18.dp)
private val TileLetter = 26.sp
private val HeadGap = 16.dp
private val StatusTop = 4.dp
private val StatusGap = 7.dp
private val DotSize = 7.dp

// `.gives` and `.about2`: 16 dp under what is above, 8 dp between tags.
private val BlockTop = 16.dp
private val TagGap = 8.dp

/** The tile, the add-on's name and how it is answering. */
@Composable
internal fun AddonHead(page: AddonPage, modifier: Modifier = Modifier) {
    Row(
        modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = PageSide, end = PageSide, top = HeadTop),
        horizontalArrangement = Arrangement.spacedBy(HeadGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // `.tile`: the name's first letter on Bone. Add-ons' own logos vary too much to stand here.
        Box(Modifier.size(TileSize).background(VelvetColors.action, TileShape), contentAlignment = Alignment.Center) {
            BasicText(
                page.name.take(1).uppercase(),
                style =
                    VelvetTheme.typography.addonTitle.copy(
                        color = VelvetColors.onAction,
                        fontSize = TileLetter,
                        fontWeight = FontWeight.Bold,
                    ),
            )
        }
        Column {
            BasicText(
                page.name,
                Modifier.cssLineBox(VelvetTheme.typography.addonTitle),
                style = VelvetTheme.typography.addonTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            StatusLine(page, Modifier.padding(top = StatusTop).testTag("addon:status"))
        }
    }
}

@Composable
private fun StatusLine(page: AddonPage, modifier: Modifier = Modifier) {
    val dot =
        when (page.connection) {
            AddonConnection.Connected -> VelvetColors.ok
            AddonConnection.NotAnswering -> VelvetColors.warn
            AddonConnection.NotChecked,
            AddonConnection.Off -> null
        }
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(StatusGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) Spacer(Modifier.size(DotSize).background(dot, VelvetShapes.circle))
        BasicText(page.statusWords(), style = VelvetTheme.typography.detail, maxLines = 1)
    }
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

/** What the add-on provides, as tags of frost over [stage]; then what it says of itself. */
@Composable
internal fun AddonOffers(page: AddonPage, stage: Backdrop, modifier: Modifier = Modifier) {
    Column(modifier) {
        if (page.offers.isNotEmpty()) {
            FlowRow(
                Modifier.padding(start = PageSide, end = PageSide, top = BlockTop),
                horizontalArrangement = Arrangement.spacedBy(TagGap),
                verticalArrangement = Arrangement.spacedBy(TagGap),
            ) {
                page.offers.forEach { offer -> GlassTag(stringResource(offer.label), offer.icon, stage) }
            }
        }
        page.description
            ?.takeIf { it.isNotBlank() }
            ?.let {
                BasicText(
                    it,
                    Modifier.padding(start = PageSide, end = PageSide, top = BlockTop),
                    style = VelvetTheme.typography.paragraph,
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
