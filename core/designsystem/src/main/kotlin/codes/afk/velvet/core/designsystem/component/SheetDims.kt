package codes.afk.velvet.core.designsystem.component

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetRadius

/** How wide a sheet stands where it is not as wide as the window. */
public object SheetWidth {
    /**
     * The sheet as a panel at the window's end ([SheetPlacement.Side]: the player's menus in landscape, the owner's
     * direction of 2026-11-28, ADR 0015), not counting the system's insets on that side. 360 dp holds a choice's long
     * name on one line: "English · Dolby Digital Plus 5.1 · Atmos" needs 265 dp in the choice's type, and a choice's
     * words have 286 here (its sides 20 each, 12 to the tick and the tick's 22), where 340 left them 266, one to spare.
     * It leaves the POCO's landscape 513 dp of film, 59 % of the width, its middle (436) still clear of the panel; 380
     * would take 20 dp more of the film for nothing a row needs.
     */
    public val Side: Dp = 360.dp
}

/**
 * The sheet's numbers: Hanji's Sheet as the phone mocks draw it (`.pu-sheet`, `.grab`, `.sh-title`, ADR 0020), and
 * Uta's drag thresholds, which stand.
 */
internal object SheetDims {
    /** It floats this far in from the window's sides and foot; a panel at the side, from its top, end and foot. */
    val Inset: Dp = 8.dp

    /** Its corners: Hanji's large radius, all four, as it floats. */
    val Radius: Dp = VelvetRadius.lg
    val PaddingTop: Dp = 8.dp

    /** `.grab`: 36 by 4, the ink at 30 %, 14 over what the sheet shows. */
    val GrabWidth: Dp = 36.dp
    val GrabHeight: Dp = 4.dp
    const val GRAB_INK: Float = .3f

    /** A sheet is as tall as what is on it, and never more than this share of the window (the mock's 686 of 915). */
    const val MOST_OF_WINDOW: Float = .75f

    /** Under the last row, over the system's navigation: the mock's 34 is its 24 dp home bar and 10 more. */
    val FootGap: Dp = 10.dp

    /**
     * The scrim under a sheet or a panel (`.pu-dim`): black at 55 %, over the pages and over the film alike. The
     * sheet's surface is opaque, so nothing under it needs to be dimmed more or less for its words.
     */
    const val DIM: Float = .55f

    /** How long the sheet takes no touch after it shows something: a little over its rise, which is at rest by then. */
    const val SETTLE_MILLIS: Long = 300L

    /** A release past this far dismisses it. */
    val DismissDistance: Dp = 110.dp

    /** Or a flick at least this fast, downward, in dp per millisecond. */
    const val DISMISS_SPEED: Float = .5f

    /** Pulled upward it follows at this share of the finger. */
    const val UPWARD_RUBBER: Float = .2f

    // The actions straight on the sheet (Hanji's List rows), their words as far in as the sheet's title, a hairline
    // between rows from where the words start to as far from the other side.
    val GroupTop: Dp = 2.dp
    val RowHeight: Dp = 52.dp
    val RowSide: Dp = 20.dp
    val RowGap: Dp = 14.dp
    val RowIcon: Dp = 21.dp
    val RowRuleStart: Dp = RowSide + RowIcon + RowGap

    // A head with a picture: the picture and its name, a line and a progress bar under it.
    val HeadPaddingTop: Dp = 14.dp
    val HeadPaddingSide: Dp = 20.dp
    val HeadGap: Dp = 14.dp
    val HeadPoster: Pair<Dp, Dp> = 54.dp to 80.dp
    val HeadStill: Pair<Dp, Dp> = 96.dp to 54.dp
    val HeadLineGap: Dp = 3.dp
    val HeadBarGap: Dp = 8.dp
    val HeadBarWidth: Dp = 120.dp

    // `.sh-title` and `.sh-sub`: the sheet's name 14 under the grab and 20 in, what it shows 3 under it, and 14 to what
    // follows (`.sh-seg`'s margin).
    val TitleTop: Dp = 14.dp
    val TitleSide: Dp = 20.dp
    val TitleGap: Dp = 3.dp
    val TitleFoot: Dp = 14.dp

    // The way back of a sheet shown in another's place: a 36 dp circle, its 20 dp glyph over the rows' glyphs, and the
    // title then as far in as the rows' words.
    val BackSize: Dp = 36.dp
    val BackGlyph: Dp = 20.dp
    val BackStart: Dp = RowSide + RowIcon / 2 - BackSize / 2
    val BackTitleGap: Dp = RowRuleStart - BackStart - BackSize

    // A choice, at least 62 tall, its words as far in as the actions' and 12 from the tick; a hairline over it from
    // where its words start.
    val PickMinHeight: Dp = 62.dp
    val PickPaddingVertical: Dp = 10.dp
    val PickGap: Dp = 12.dp
    val PickMeaningGap: Dp = 2.dp
    val PickMarkGap = 8.dp
    val PickTick: Dp = 22.dp

    // A word beside a choice's name ("Default"): 18 tall, 6 in, fully round, 8 after the name.
    val TagHeight: Dp = 18.dp
    val TagPadding: Dp = 6.dp
    val TagGap: Dp = 8.dp
}
