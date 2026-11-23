package codes.afk.velvet.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/** The sheet's numbers, from the mock's `.sheet`, `.sheet2`, `.shd` and `.acts3`, and Uta's drag thresholds. */
internal object SheetDims {
    val Radius: Dp = 28.dp
    val PaddingTop: Dp = 8.dp
    val GrabWidth: Dp = 36.dp
    val GrabHeight: Dp = 5.dp

    /** Under the actions, over the system's navigation: the mock's 34 is its 24 dp home bar and 10 more. */
    val FootGap: Dp = 10.dp

    /** `.scrim`: the page under a sheet. */
    val Dim: Color = Color(0xFF050506)
    const val DIM: Float = .5f

    /** A release past this far dismisses it. */
    val DismissDistance: Dp = 110.dp

    /** Or a flick at least this fast, downward, in dp per millisecond. */
    const val DISMISS_SPEED: Float = .5f

    /** Pulled upward it follows at this share of the finger. */
    const val UPWARD_RUBBER: Float = .2f

    // `.acts3` and `.act`: the actions in one rounded group.
    val GroupSide: Dp = 12.dp
    val GroupTop: Dp = 2.dp
    val GroupRadius: Dp = 18.dp
    val GroupFill: Color = Color.White.copy(alpha = .04f)
    val GroupRim: Color = Color.White.copy(alpha = .05f)
    val RowHeight: Dp = 52.dp
    val RowPadding: Dp = 16.dp
    val RowGap: Dp = 14.dp
    val RowIcon: Dp = 21.dp
    val RowRuleStart: Dp = 50.dp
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
}
