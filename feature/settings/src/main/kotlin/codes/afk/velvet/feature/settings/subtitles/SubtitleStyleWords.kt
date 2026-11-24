package codes.afk.velvet.feature.settings.subtitles

import androidx.annotation.StringRes
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleHeight
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.feature.settings.R

// What each subtitle choice is called, on the style page and in the Settings row that opens it.

@get:StringRes
internal val SubtitleSize.label: Int
    get() =
        when (this) {
            SubtitleSize.Small -> R.string.subtitle_style_size_small
            SubtitleSize.Medium -> R.string.subtitle_style_size_medium
            SubtitleSize.Large -> R.string.subtitle_style_size_large
            SubtitleSize.Huge -> R.string.subtitle_style_size_huge
        }

@get:StringRes
internal val SubtitleColor.label: Int
    get() =
        when (this) {
            SubtitleColor.White -> R.string.subtitle_style_color_white
            SubtitleColor.WarmWhite -> R.string.subtitle_style_color_warm_white
            SubtitleColor.Yellow -> R.string.subtitle_style_color_yellow
            SubtitleColor.Cyan -> R.string.subtitle_style_color_cyan
            SubtitleColor.Green -> R.string.subtitle_style_color_green
        }

@get:StringRes
internal val SubtitleEdge.label: Int
    get() =
        when (this) {
            SubtitleEdge.Shadow -> R.string.subtitle_style_edge_shadow
            SubtitleEdge.Outline -> R.string.subtitle_style_edge_outline
            SubtitleEdge.Box -> R.string.subtitle_style_edge_box
            SubtitleEdge.None -> R.string.subtitle_style_edge_none
        }

@get:StringRes
internal val SubtitleHeight.label: Int
    get() =
        when (this) {
            SubtitleHeight.Low -> R.string.subtitle_style_height_low
            SubtitleHeight.Standard -> R.string.subtitle_style_height_standard
            SubtitleHeight.Raised -> R.string.subtitle_style_height_raised
        }
