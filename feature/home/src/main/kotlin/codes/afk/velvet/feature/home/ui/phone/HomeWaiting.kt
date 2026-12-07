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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.phoneHeight
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.home.CinemetaAdd
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.Notices
import kotlinx.collections.immutable.persistentListOf

// Still blocks where the hero's words and buttons will land, at the foot of its 540 dp: the eyebrow 150 x 12, the logo
// 200 x 60, the facts 210 x 18, the buttons 18 under them (a pill as wide as the row lets it be beside two circles).
private val EyebrowBlock = DpSize(150.dp, 12.dp)
private val LogoBlock = DpSize(200.dp, 60.dp)
private val FactsBlock = DpSize(210.dp, 18.dp)
private val BlockGap = 12.dp
private val ButtonsTop = 18.dp
private val ButtonBlock = 52.dp
private val ButtonGap = 10.dp

// Then the first two sections: a 190 x 24 heading and two stills, a 160 x 24 heading and three tiles.
private val FirstHeading = DpSize(190.dp, 24.dp)
private val SecondHeading = DpSize(160.dp, 24.dp)
private val RailTop = 14.dp
private val CardGap = 12.dp
private val StillTail = 60.dp
private const val TILE_BLOCKS = 3
private const val STILL_BLOCKS = 2

private val MessageGlyph = 32.dp
private val MessageWidth = 320.dp

/**
 * Home while nothing has arrived: still blocks of the art's ground where the hero's words and the first two sections
 * will land (nothing moves; what arrives fades in over them), and the top row, its wordmark at half strength. It says
 * "loading" to a screen reader once.
 */
@Composable
internal fun PhoneLoading(actions: HomeActions, modifier: Modifier = Modifier) {
    val loading = stringResource(R.string.home_loading)
    val ground = VelvetTheme.colors.surface2
    Box(modifier.fillMaxSize().semantics { contentDescription = loading }.testTag("home:loading")) {
        HeroBlocks(ground)
        Column(Modifier.padding(top = HeroHeight + SectionTop, start = VelvetSpacing.gutter)) {
            Block(ground, FirstHeading)
            Row(Modifier.padding(top = RailTop), horizontalArrangement = Arrangement.spacedBy(CardGap)) {
                repeat(STILL_BLOCKS) {
                    Block(ground, DpSize(CardKind.Wide.phoneWidth, CardKind.Wide.phoneHeight), VelvetRadius.sm)
                }
            }
            Spacer(Modifier.height(StillTail + SectionTop))
            Block(ground, SecondHeading)
            Row(Modifier.padding(top = RailTop), horizontalArrangement = Arrangement.spacedBy(CardGap)) {
                repeat(TILE_BLOCKS) {
                    Block(ground, DpSize(CardKind.Poster.phoneWidth, CardKind.Poster.phoneHeight), VelvetRadius.sm)
                }
            }
        }
        PhoneTopRow(actions, onPicture = false, waiting = true)
    }
}

@Composable
private fun HeroBlocks(ground: Color) {
    Column(
        Modifier.fillMaxWidth()
            .height(HeroHeight)
            .padding(horizontal = VelvetSpacing.gutter)
            .padding(bottom = DotsGap * 2),
        verticalArrangement = Arrangement.spacedBy(BlockGap, Alignment.Bottom),
    ) {
        Block(ground, EyebrowBlock)
        Block(ground, LogoBlock, VelvetRadius.xs)
        Block(ground, FactsBlock)
        Row(Modifier.padding(top = ButtonsTop - BlockGap), horizontalArrangement = Arrangement.spacedBy(ButtonGap)) {
            Spacer(Modifier.weight(1f).height(ButtonBlock).drawBehind { drawPill(ground) })
            repeat(2) { Spacer(Modifier.size(ButtonBlock).drawBehind { drawPill(ground) }) }
        }
    }
}

/** A still block of [size] in [ground], its corners [radius] (round-ended when none). */
@Composable
private fun Block(ground: Color, size: DpSize, radius: Dp? = null) {
    Spacer(
        Modifier.size(size).drawBehind {
            val corner = radius?.toPx() ?: (this.size.height / 2f)
            drawRoundRect(ground, cornerRadius = CornerRadius(corner))
        }
    )
}

private fun DrawScope.drawPill(color: Color) =
    drawRoundRect(color, cornerRadius = CornerRadius(size.height / 2f))

/**
 * Home with one thing to say: offline with nothing remembered, no add-on yet, add-ons without a catalog (the offer of
 * Cinemeta), or add-ons that gave nothing, each under the same top row (Settings is always there): a glyph, one calm
 * sentence and the one way on, on the paper.
 */
@Composable
internal fun PhoneMessage(content: HomeContent, actions: HomeActions, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        when (content) {
            HomeContent.Offline ->
<<<<<<< HEAD
                Message(VelvetGlyph.Offline, R.string.home_offline_title, R.string.home_offline_body, "home:offline") {
                    Way(R.string.home_retry, VelvetGlyph.Refresh, actions::onRetry, "home:retry")
||||||| 549b8b6a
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
=======
                EmptyState(
                    VelvetGlyph.Offline,
                    stringResource(R.string.home_offline_title),
                    stringResource(R.string.home_offline_body),
                    Modifier.testTag("home:offline"),
                ) {
                    GlassPillButton(
                        stringResource(R.string.home_retry),
                        VelvetGlyph.Refresh,
                        actions::onRetry,
                        stage,
                        Modifier.testTag("home:retry"),
                    )
>>>>>>> origin/main
                }
            is HomeContent.Empty ->
<<<<<<< HEAD
                Message(VelvetGlyph.Movies, R.string.home_empty_title, R.string.home_empty_body, "home:empty") {
                    Way(R.string.home_retry, VelvetGlyph.Refresh, actions::onRetry, "home:retry")
                    Notices(content.notices, Modifier.padding(top = SectionTop))
                }
            is HomeContent.NoCatalogs ->
                Message(
                    VelvetGlyph.Addons,
                    R.string.home_no_catalogs_title,
                    R.string.home_no_catalogs_body,
                    "home:no-catalogs",
||||||| 549b8b6a
                EmptyState(
                    VelvetGlyph.Movies,
                    stringResource(R.string.home_empty_title),
                    stringResource(R.string.home_empty_body),
                    stage,
                    Modifier.testTag("home:empty"),
=======
                EmptyState(
                    VelvetGlyph.Movies,
                    stringResource(R.string.home_empty_title),
                    stringResource(R.string.home_empty_body),
                    Modifier.testTag("home:empty"),
>>>>>>> origin/main
                ) {
                    val adding = content.add == CinemetaAdd.Adding
                    val label = if (adding) R.string.home_adding_cinemeta else R.string.home_add_cinemeta
                    Way(label, VelvetGlyph.Plus, actions::onAddCinemeta, "home:add-cinemeta")
                    if (content.add == CinemetaAdd.Failed) {
                        Notices(
                            persistentListOf(stringResource(R.string.home_add_cinemeta_failed)),
                            Modifier.padding(top = SectionTop),
                        )
                    }
                }
            else ->
<<<<<<< HEAD
                Message(VelvetGlyph.Addons, R.string.home_no_addons_title, R.string.home_no_addons_body, "home:no-addons") {
                    Way(R.string.home_add_addon, VelvetGlyph.Plus, actions::onAddAddon, "home:add")
||||||| 549b8b6a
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
=======
                EmptyState(
                    VelvetGlyph.Addons,
                    stringResource(R.string.home_no_addons_title),
                    stringResource(R.string.home_no_addons_body),
                    Modifier.testTag("home:no-addons"),
                ) {
                    GlassPillButton(
                        stringResource(R.string.home_add_addon),
                        VelvetGlyph.Plus,
                        actions::onAddAddon,
                        stage,
                        Modifier.testTag("home:add"),
                    )
>>>>>>> origin/main
                }
        }
        PhoneTopRow(actions, Modifier.align(Alignment.TopStart), onPicture = false)
    }
}

/** One message, a little above the middle of the page: its [glyph], [title], [body] and what to do about it. */
@Composable
<<<<<<< HEAD
private fun Message(glyph: VelvetGlyph, title: Int, body: Int, tag: String, way: @Composable () -> Unit) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Box(Modifier.fillMaxSize().padding(horizontal = VelvetSpacing.gutter), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = MessageWidth).testTag(tag),
            verticalArrangement = Arrangement.spacedBy(BlockGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VelvetIcon(glyph, contentDescription = null, modifier = Modifier.size(MessageGlyph), tint = colors.fgDim)
            BasicText(
                stringResource(title),
                style = type.title.copy(textAlign = TextAlign.Center),
                color = { colors.fg },
||||||| 549b8b6a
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
=======
private fun NoCatalogs(content: HomeContent.NoCatalogs, actions: HomeActions, stage: Backdrop) {
    EmptyState(
        VelvetGlyph.Addons,
        stringResource(R.string.home_no_catalogs_title),
        stringResource(R.string.home_no_catalogs_body),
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
>>>>>>> origin/main
            )
            BasicText(
                stringResource(body),
                style = type.story.copy(textAlign = TextAlign.Center),
                color = { colors.fgDim },
            )
            Column(Modifier.padding(top = BlockGap), horizontalAlignment = Alignment.CenterHorizontally) { way() }
        }
    }
}

/** A message's one way on: Hanji's ink pill. */
@Composable
private fun Way(label: Int, glyph: VelvetGlyph, onClick: () -> Unit, tag: String) {
    PillButton(
        stringResource(label),
        onClick,
        Modifier.testTag(tag),
        kind = ButtonKind.Primary,
        size = ButtonSize.Regular,
        icon = glyph,
    )
}
