package codes.afk.velvet.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/** How wide a sheet may stand, where the window is wider than the sheet should be ([SheetHost]'s `widest`). */
public object SheetWidth {
    /**
     * The player's sheet over the film (the owner, 2026-11-28; ADR 0015): centred and at most this wide, so in
     * landscape the film shows on both sides of it. A window narrower than this (the phone upright) has it full width,
     * as the app's sheets are.
     */
    public val OverFilm: Dp = 600.dp
}

/**
 * The sheet's numbers, from the mock's `.sheet`, `.sheet2`, `.shd`, `.acts3` and `.pick`, and Uta's drag thresholds.
 */
internal object SheetDims {
    val Radius: Dp = 28.dp
    val PaddingTop: Dp = 8.dp
    val GrabWidth: Dp = 36.dp
    val GrabHeight: Dp = 5.dp

    /** The tallest a sheet stands: the mock's sources sheet on the POCO... */
    val MaxHeight: Dp = 652.dp

    /** ...and never more than this share of the window. */
    const val MOST_OF_WINDOW: Float = .75f

    /** Under the actions, over the system's navigation: the mock's 34 is its 24 dp home bar and 10 more. */
    val FootGap: Dp = 10.dp

    /** `.scrim`: the page under a sheet. */
    val Dim: Color = Color(0xFF050506)
    const val DIM: Float = .5f

    /** How long the sheet takes no touch after it shows something: a little over its rise, which is at rest by then. */
    const val SETTLE_MILLIS: Long = 300L

    /** A release past this far dismisses it. */
    val DismissDistance: Dp = 110.dp

    /** Or a flick at least this fast, downward, in dp per millisecond. */
    const val DISMISS_SPEED: Float = .5f

    /** Pulled upward it follows at this share of the finger. */
    const val UPWARD_RUBBER: Float = .2f

    // `.act`: the actions straight on the sheet's glass (the owner took away the card that grouped them, 2026-11-28),
    // their words as far in as the sheet's title, a hairline between rows from where the words start to as far from
    // the other side.
    val GroupTop: Dp = 2.dp
    val RowHeight: Dp = 52.dp
    val RowSide: Dp = 20.dp
    val RowGap: Dp = 14.dp
    val RowIcon: Dp = 21.dp
    val RowRuleStart: Dp = RowSide + RowIcon + RowGap
    val RowRule: Color = VelvetColors.rule

    // `.shd`: the head, a picture and its name.
    val HeadPaddingTop: Dp = 14.dp
    val HeadPaddingSide: Dp = 20.dp
    val HeadGap: Dp = 14.dp
    val HeadPoster: Pair<Dp, Dp> = 54.dp to 80.dp
    val HeadStill: Pair<Dp, Dp> = 96.dp to 54.dp
    val HeadArtRadius: Dp = 6.dp
    val HeadArtRim: Color = Color.White.copy(alpha = .12f)
    val HeadLineGap: Dp = 3.dp
    val HeadBarGap: Dp = 8.dp
    val HeadBarWidth: Dp = 120.dp
    val HeadBarHeight: Dp = 3.dp
    val HeadBarTrack: Color = Color(0xFFF5F3EE).copy(alpha = .26f)

    // `.sheet2 h3` and `.sub`: a setting's name, 14 under the grab and 20 in, and what it does under it.
    val TitleTop: Dp = 14.dp
    val TitleSide: Dp = 20.dp
    val TitleGap: Dp = 4.dp
    val TitleFoot: Dp = 12.dp

    // `.pick`: a choice, at least 62 tall, its words as far in as the actions' and 12 from the tick; a hairline over it
    // from where its words start.
    val PickMinHeight: Dp = 62.dp
    val PickPaddingVertical: Dp = 10.dp
    val PickGap: Dp = 12.dp
    val PickMeaningGap: Dp = 2.dp
    val PickTick: Dp = 22.dp

    // `.pick b em`: the "Default" tag, 18 tall, 6 in, radius 9, 8 after the name, on the chrome at 12 %.
    val TagHeight: Dp = 18.dp
    val TagPadding: Dp = 6.dp
    val TagGap: Dp = 8.dp
    val TagFill: Color = Color(0xFFF3EEE5).copy(alpha = .12f)
}
