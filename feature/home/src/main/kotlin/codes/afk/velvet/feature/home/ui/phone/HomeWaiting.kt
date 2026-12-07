package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.EmptyState
import codes.afk.velvet.core.designsystem.phone.GlassPillButton
import codes.afk.velvet.core.designsystem.phone.PageGlow
import codes.afk.velvet.core.designsystem.phone.Placeholder
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.feature.home.CinemetaAdd
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.Notices
import kotlinx.collections.immutable.persistentListOf

// `m-loading.html`: still blocks where the hero's words and buttons will land, at the foot of its 540 dp, 66 dp up;
// the kicker 150 x 11, the logo 200 x 60 (radius 10), the meta 210 x 14, 12 dp apart; the buttons 28 dp under them,
// 14 apart: two 48 dp circles round a 156 x 48 pill.
private val KickerBlock = DpSize(150.dp, 11.dp)
private val LogoBlock = DpSize(200.dp, 60.dp)
private val LogoShape = RoundedCornerShape(10.dp)
private val MetaBlock = DpSize(210.dp, 14.dp)
private val BlockGap = 12.dp
private val ButtonsTop = 28.dp
private val ButtonGap = 14.dp
private val CircleBlock = 48.dp
private val PillBlock = DpSize(156.dp, 48.dp)

// Then the sections, as `.sec` and `.rail` put them: a 190 x 22 heading, two stills, their captions (120 and 100 wide,
// 10 dp under), a 160 x 22 heading and three posters.
private val Gutter = 16.dp
private val RailTop = 14.dp
private val CardGap = 12.dp
private val FirstHeading = DpSize(190.dp, 22.dp)
private val SecondHeading = DpSize(160.dp, 22.dp)
private val StillBlock = DpSize(236.dp, 133.dp)
private val CaptionsTop = 10.dp
private val CaptionBlock = DpSize(120.dp, 13.dp)
private val CaptionSpace = 116.dp
private val SecondCaptionBlock = DpSize(100.dp, 13.dp)
private val PosterBlock = DpSize(128.dp, 192.dp)
private const val POSTER_BLOCKS = 3
private const val STILL_BLOCKS = 2

/**
 * Home while nothing has arrived: still blocks where the hero and the first two sections will land (no shimmer, as
 * Uta's; what arrives fades in over them), and the top row, its mark at half strength. It says "loading" to a screen
 * reader once.
 */
@Composable
internal fun PhoneLoading(actions: HomeActions, modifier: Modifier = Modifier) {
    val loading = stringResource(R.string.home_loading)
    Box(modifier.fillMaxSize().semantics { contentDescription = loading }.testTag("home:loading")) {
        HeroBlocks()
        Column(Modifier.padding(top = HeroItemHeight + SectionTop)) {
            Placeholder(Modifier.padding(start = Gutter).size(FirstHeading))
            Row(
                Modifier.padding(start = Gutter, top = RailTop),
                horizontalArrangement = Arrangement.spacedBy(CardGap),
            ) {
                repeat(STILL_BLOCKS) { Placeholder(Modifier.size(StillBlock), VelvetShapes.art) }
            }
            Row(
                Modifier.padding(start = Gutter, top = CaptionsTop),
                horizontalArrangement = Arrangement.spacedBy(CardGap),
            ) {
                Placeholder(Modifier.size(CaptionBlock))
                Spacer(Modifier.width(CaptionSpace))
                Placeholder(Modifier.size(SecondCaptionBlock))
            }
            Placeholder(Modifier.padding(start = Gutter, top = SectionTop).size(SecondHeading))
            Row(
                Modifier.padding(start = Gutter, top = RailTop),
                horizontalArrangement = Arrangement.spacedBy(CardGap),
            ) {
                repeat(POSTER_BLOCKS) { Placeholder(Modifier.size(PosterBlock), VelvetShapes.art) }
            }
        }
        PhoneTopRow(actions, null, waiting = true)
    }
}

@Composable
private fun HeroBlocks() {
    Column(
        Modifier.fillMaxWidth().height(HeroHeight).padding(bottom = CopyFoot),
        verticalArrangement = Arrangement.spacedBy(BlockGap, Alignment.Bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Placeholder(Modifier.size(KickerBlock))
        Placeholder(Modifier.size(LogoBlock), LogoShape)
        Placeholder(Modifier.size(MetaBlock))
        Row(
            Modifier.padding(top = ButtonsTop - BlockGap),
            horizontalArrangement = Arrangement.spacedBy(ButtonGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Placeholder(Modifier.size(CircleBlock), VelvetShapes.circle)
            Placeholder(Modifier.size(PillBlock), VelvetShapes.pill)
            Placeholder(Modifier.size(CircleBlock), VelvetShapes.circle)
        }
    }
}

/**
 * Home with one thing to say (`m-offline.html`): offline with nothing remembered, no add-on yet, add-ons without a
 * catalog (the offer of Cinemeta), or add-ons that gave nothing, each under the same top row (Settings is always
 * there); a badge of frost, one calm sentence and the one way on, over the page's glow.
 */
@Composable
internal fun PhoneMessage(content: HomeContent, actions: HomeActions, modifier: Modifier = Modifier) {
    val stage = rememberBackdrop()
    Box(modifier.fillMaxSize()) {
        PageGlow(Modifier.backdropSource(stage))
        when (content) {
            HomeContent.Offline ->
                EmptyState(
                    VelvetGlyph.Offline,
                    stringResource(R.string.home_offline_title),
                    stringResource(R.string.home_offline_body),
                    stage,
                    Modifier.testTag("home:offline"),
                ) {
                    GlassPillButton(
                        stringResource(R.string.home_retry),
                        VelvetGlyph.Refresh,
                        actions::onRetry,
                        stage,
                        Modifier.testTag("home:retry"),
                    )
                }
            is HomeContent.Empty ->
                EmptyState(
                    VelvetGlyph.Movies,
                    stringResource(R.string.home_empty_title),
                    stringResource(R.string.home_empty_body),
                    stage,
                    Modifier.testTag("home:empty"),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GlassPillButton(
                            stringResource(R.string.home_retry),
                            VelvetGlyph.Refresh,
                            actions::onRetry,
                            stage,
                            Modifier.testTag("home:retry"),
                        )
                        Notices(content.notices, Modifier.padding(top = SectionTop))
                    }
                }
            is HomeContent.NoCatalogs -> NoCatalogs(content, actions, stage)
            else ->
                EmptyState(
                    VelvetGlyph.Addons,
                    stringResource(R.string.home_no_addons_title),
                    stringResource(R.string.home_no_addons_body),
                    stage,
                    Modifier.testTag("home:no-addons"),
                ) {
                    GlassPillButton(
                        stringResource(R.string.home_add_addon),
                        VelvetGlyph.Plus,
                        actions::onAddAddon,
                        stage,
                        Modifier.testTag("home:add"),
                    )
                }
        }
        PhoneTopRow(actions, stage, Modifier.align(Alignment.TopStart))
    }
}

/** The add-ons give streams but no catalogs: says so, and offers the usual one. */
@Composable
private fun NoCatalogs(content: HomeContent.NoCatalogs, actions: HomeActions, stage: Backdrop) {
    EmptyState(
        VelvetGlyph.Addons,
        stringResource(R.string.home_no_catalogs_title),
        stringResource(R.string.home_no_catalogs_body),
        stage,
        Modifier.testTag("home:no-catalogs"),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlassPillButton(
                stringResource(
                    if (content.add == CinemetaAdd.Adding) R.string.home_adding_cinemeta else R.string.home_add_cinemeta
                ),
                VelvetGlyph.Plus,
                actions::onAddCinemeta,
                stage,
                Modifier.testTag("home:add-cinemeta"),
            )
            if (content.add == CinemetaAdd.Failed) {
                Notices(
                    persistentListOf(stringResource(R.string.home_add_cinemeta_failed)),
                    Modifier.padding(top = SectionTop),
                )
            }
        }
    }
}
