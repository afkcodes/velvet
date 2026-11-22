package codes.afk.velvet.core.designsystem.component

import androidx.compose.ui.graphics.Color
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/** Which of the two button looks to use. */
public enum class ButtonStyle {
    /** The one action a screen is about: filled with the title's tint. */
    Primary,

    /** Everything else: a translucent white pill that fills white when focused. */
    Secondary,
}

/** The colours of one button in its two states. */
internal data class ButtonColors(
    val container: Color,
    val content: Color,
    val focusedContainer: Color,
    val focusedContent: Color,
)

/** Unfocused primary buttons step back: 72% brightness, 90% saturation, like the prototype's filter. */
private const val PRIMARY_REST_BRIGHTNESS = 0.72f
private const val PRIMARY_REST_SATURATION = 0.9f

// The luminance weights of CSS's saturate().
private const val LUMA_R = 0.213f
private const val LUMA_G = 0.715f
private const val LUMA_B = 0.072f

/** [tint] as an unfocused primary button shows it. */
internal fun restingTint(tint: Color): Color {
    val luma = LUMA_R * tint.red + LUMA_G * tint.green + LUMA_B * tint.blue
    fun channel(value: Float) =
        ((luma + PRIMARY_REST_SATURATION * (value - luma)) * PRIMARY_REST_BRIGHTNESS).coerceIn(0f, 1f)
    return Color(channel(tint.red), channel(tint.green), channel(tint.blue), tint.alpha)
}

/** Colours of a TV button: the primary steps back until focused, the secondary is white at 12%. */
internal fun tvButtonColors(style: ButtonStyle, tint: Color): ButtonColors =
    buttonColors(style, tint, primaryRest = restingTint(tint), secondaryAlpha = 0.12f)

/** Colours of a phone button: there is no focus to step back from, so the primary is always the full tint. */
internal fun phoneButtonColors(style: ButtonStyle, tint: Color): ButtonColors =
    buttonColors(style, tint, primaryRest = tint, secondaryAlpha = 0.14f)

private fun buttonColors(style: ButtonStyle, tint: Color, primaryRest: Color, secondaryAlpha: Float): ButtonColors =
    when (style) {
        ButtonStyle.Primary ->
            ButtonColors(
                container = primaryRest,
                content = VelvetColors.ink,
                focusedContainer = tint,
                focusedContent = VelvetColors.ink,
            )
        ButtonStyle.Secondary ->
            ButtonColors(
                container = Color.White.copy(alpha = secondaryAlpha),
                content = VelvetColors.fg,
                focusedContainer = VelvetColors.fg,
                focusedContent = VelvetColors.ground,
            )
    }
