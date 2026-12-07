package codes.afk.velvet.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The entry point of Velvet's design system: provides the type of [formFactor] and the colours of [paper] and
 * [accent] (ADR 0020), which the viewer chooses in Settings and the app root reads once and passes here. Changing
 * either restyles everything under it at once: the scheme is one object, made once per paper and accent.
 *
 * Wrap each app root once. A screen may wrap itself again for its form factor: the paper and the accent then default to
 * the ones around it, so they are never lost. Constant tokens ([VelvetShapes], [VelvetRadius], [VelvetSpacing],
 * [VelvetMotion]) need no provider; read them directly.
 */
@Composable
public fun VelvetTheme(
    formFactor: FormFactor,
    paper: Paper = LocalVelvetColors.current.paper,
    accent: Accent = LocalVelvetColors.current.accentChoice,
    content: @Composable () -> Unit,
) {
    val typography = remember(formFactor) { VelvetTypography(formFactor) }
    CompositionLocalProvider(
        LocalVelvetTypography provides typography,
        LocalVelvetType provides VelvetType.of(formFactor),
        LocalVelvetColors provides VelvetColorScheme.of(paper, accent),
        content = content,
    )
}

/**
 * A stage (Hanji's `data-stage`): pictures, the TV hero, the player and anything over a picture stay dark on every
 * paper. On Ink and Charcoal it changes nothing; on Paper, [content] is drawn with Ink and the same accent.
 */
@Composable
public fun StageTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalVelvetColors provides LocalVelvetColors.current.stage, content = content)
}

/** Reads the values [VelvetTheme] provides. */
public object VelvetTheme {
    /** Uta's type styles for the current form factor, until every screen has moved to [type]. */
    public val typography: VelvetTypography
        @Composable @ReadOnlyComposable get() = LocalVelvetTypography.current

    /** Hanji's type roles for the current form factor (ADR 0020). They carry no colour: words take the scheme's. */
    public val type: VelvetType
        @Composable @ReadOnlyComposable get() = LocalVelvetType.current

    /** The colours of the current paper and accent, or the stage's inside a [StageTheme]. */
    public val colors: VelvetColorScheme
        @Composable @ReadOnlyComposable get() = LocalVelvetColors.current
}

/** The colours of the current paper and accent; Ink and Scarlet outside a theme. */
internal val LocalVelvetColors = staticCompositionLocalOf { VelvetColorScheme.Default }
