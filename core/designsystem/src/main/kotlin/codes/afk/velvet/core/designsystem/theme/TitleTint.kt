package codes.afk.velvet.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The accent of one title, sampled from its artwork by the data layer (never computed while composing).
 *
 * It is spent only on the focus glow, the primary button and progress. [deep] is the darker companion used for the
 * spill behind hero text.
 */
@Immutable
public data class TitleTint(public val tint: Color, public val deep: Color) {
    public companion object {
        /** Used until a title's own tint is known, and on screens that have no title. */
        public val Default: TitleTint = TitleTint(tint = Color(0xFFE8E8EA), deep = Color(0xFF2A2A2E))
    }
}

/** The tint of the title the screen is about; set it with [VelvetTheme] and read it with `VelvetTheme.tint`. */
internal val LocalTitleTint = compositionLocalOf { TitleTint.Default }
