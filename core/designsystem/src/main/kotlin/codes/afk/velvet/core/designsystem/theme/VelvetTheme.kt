package codes.afk.velvet.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import codes.afk.velvet.core.designsystem.focus.FocusStyle
import codes.afk.velvet.core.designsystem.focus.LocalFocusStyle
import codes.afk.velvet.core.designsystem.focus.LocalSpotlight
import codes.afk.velvet.core.designsystem.focus.ProjectorFocusStyle
import codes.afk.velvet.core.designsystem.focus.Spotlight

/**
 * The entry point of Velvet's design system: provides the typography of [formFactor], the [titleTint] of the title on
 * screen and the [focusStyle] every card uses.
 *
 * Constant tokens ([VelvetColors], [VelvetShapes], [VelvetSpacing], [VelvetMotion]) need no provider; read them
 * directly. Wrap each app root once and a screen's content again when its title (and so its tint) changes.
 */
@Composable
public fun VelvetTheme(
    formFactor: FormFactor,
    titleTint: TitleTint = TitleTint.Default,
    focusStyle: FocusStyle = ProjectorFocusStyle,
    content: @Composable () -> Unit,
) {
    val typography = remember(formFactor) { VelvetTypography(formFactor) }
    // One spotlight per theme: all cards on screen dim together while one of them is focused.
    val spotlight = remember { Spotlight() }
    CompositionLocalProvider(
        LocalVelvetTypography provides typography,
        LocalTitleTint provides titleTint,
        LocalFocusStyle provides focusStyle,
        LocalSpotlight provides spotlight,
        content = content,
    )
}

/** Reads the values [VelvetTheme] provides. */
public object VelvetTheme {
    /** Type styles for the current form factor. */
    public val typography: VelvetTypography
        @Composable @ReadOnlyComposable get() = LocalVelvetTypography.current

    /** The accent of the title on screen. */
    public val tint: TitleTint
        @Composable @ReadOnlyComposable get() = LocalTitleTint.current

    /** How focused cards look. */
    public val focusStyle: FocusStyle
        @Composable @ReadOnlyComposable get() = LocalFocusStyle.current
}
