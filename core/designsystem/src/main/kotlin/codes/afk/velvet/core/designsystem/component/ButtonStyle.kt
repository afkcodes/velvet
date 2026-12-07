package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.fog.VideoGlassFill
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** Which button look to use. */
public enum class ButtonStyle {
    /** The one action a screen is about: white, with page-coloured text. */
    Primary,

    /** Everything else: white at 14 %. */
    Secondary,

    /**
     * A secondary button over a film, which can be any colour, pure white included: the secondary's white at 14 % over
     * the fog glass's ink at 74 % (`glassOverVideo`), so it looks as [Secondary] does over a dark frame and its words
     * keep AA over a white one on the fill alone.
     */
    OverVideo,
}

private val OverVideoFill = VelvetColors.secondary.compositeOver(VideoGlassFill)

/** The fill of a button of [style]. */
internal fun ButtonStyle.container(): Color =
    when (this) {
        ButtonStyle.Primary -> VelvetColors.action
        ButtonStyle.Secondary -> VelvetColors.secondary
        ButtonStyle.OverVideo -> OverVideoFill
    }

/** The text and icon colour of a button of [style]. */
internal fun ButtonStyle.content(): Color =
    when (this) {
        ButtonStyle.Primary -> VelvetColors.onAction
        ButtonStyle.Secondary,
        ButtonStyle.OverVideo -> VelvetColors.fg
    }

/** The label style of a button of [style]: 600 on the primary, 500 on secondaries. */
@Composable
internal fun ButtonStyle.labelStyle(): TextStyle =
    when (this) {
        ButtonStyle.Primary -> VelvetTheme.typography.button
        ButtonStyle.Secondary,
        ButtonStyle.OverVideo -> VelvetTheme.typography.buttonSecondary
    }

/**
 * What is inside a button: an optional [icon], then [text] with an optional [detail] under it ("31 min left"). The icon
 * is the fill while the button is [active] (on, pressed or focused), the line otherwise. Shared by the phone and TV
 * buttons, which differ only in size and in how they react to touch and focus.
 */
@Composable
internal fun ButtonLabel(
    text: String,
    style: ButtonStyle,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    icon: VelvetGlyph? = null,
    detail: String? = null,
    active: Boolean = false,
    busy: Boolean = false,
) {
    val color = style.content()
    val line: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(IconGap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (busy) {
                Spinner(size = iconSize, color = color)
            } else if (icon != null) {
                VelvetIcon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    active = active,
                    tint = color,
                )
            }
            BasicText(text, style = style.labelStyle(), color = { color })
        }
    }
    // The action and its icon on one centred line; the detail ("14 min left") centred under it.
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        line()
        if (detail != null) {
            BasicText(
                detail,
                style = VelvetTheme.typography.buttonDetail,
                color = { color.copy(alpha = DETAIL_ALPHA) },
            )
        }
    }
}

private const val DETAIL_ALPHA = 0.7f
private val IconGap = 9.dp
