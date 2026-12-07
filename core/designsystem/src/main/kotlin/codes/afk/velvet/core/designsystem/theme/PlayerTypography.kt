package codes.afk.velvet.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle

/**
 * The subtitles' type (ADR 0015's subtitle amendment, which ADR 0020 keeps): what is left of the player's Uta type,
 * whose other roles are Hanji's now (`VelvetType`). It goes when the subtitles' renderer moves to Hanji's type.
 */
@Immutable
public class PlayerTypography internal constructor() {
    /**
     * A subtitle (the subtitle style page's `.cue`): semibold on lines of 25 for 19; the size and colour are the
     * viewer's, set by the one renderer of subtitles.
     */
    public val cue: TextStyle = cut(SEMI_BOLD, 19f, VelvetColors.subtitleWhite, lineHeight = 25f / 19f)
}
