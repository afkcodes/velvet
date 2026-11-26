package codes.afk.velvet.feature.settings.ui

import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.feature.settings.R

// "When the connection can't keep up" (the player's step down, S4): its row, last of Playback on phone and TV, and its
// choices' words.

/**
 * The row of the step down's choice for [playback]: its name and its value, opening its choice. [icon] is the phone's
 * glyph (another release of the film); TV rows have none.
 */
internal fun stepDownRow(
    playback: PlaybackPreferences,
    texts: SettingsTexts,
    open: (Choice) -> Unit,
    icon: RemixIcon? = null,
): SettingsRow =
    SettingsRow.Value(
        "step-down",
        texts.string(R.string.settings_step_down),
        null,
        playback.stepDown.value(texts),
        onClick = { open(Choice.StepDown) },
        icon = icon,
    )

/** A step-down choice by its name, as its choice lists it: "Switch automatically", "Ask", "Never". */
internal fun StepDownMode.label(texts: SettingsTexts): String =
    texts.string(
        when (this) {
            StepDownMode.Automatic -> R.string.settings_step_down_automatic
            StepDownMode.Ask -> R.string.settings_step_down_ask
            StepDownMode.Never -> R.string.settings_step_down_never
        }
    )

/** A step-down choice as its row says it: Switch automatically is "Automatically", the others their names. */
internal fun StepDownMode.value(texts: SettingsTexts): String =
    if (this == StepDownMode.Automatic) texts.string(R.string.settings_step_down_automatic_value) else label(texts)

/** What a step-down choice means, in one line under its name. */
internal fun StepDownMode.meaning(texts: SettingsTexts): String =
    texts.string(
        when (this) {
            StepDownMode.Automatic -> R.string.settings_step_down_automatic_meaning
            StepDownMode.Ask -> R.string.settings_step_down_ask_meaning
            StepDownMode.Never -> R.string.settings_step_down_never_meaning
        }
    )
