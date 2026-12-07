package codes.afk.velvet.core.ui

import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.PaperChoice

/** The design system's paper for what the viewer chose in Settings (ADR 0020). */
public val PaperChoice.paper: Paper
    get() =
        when (this) {
            PaperChoice.Ink -> Paper.Ink
            PaperChoice.Charcoal -> Paper.Charcoal
            PaperChoice.Paper -> Paper.Paper
        }

/** The design system's accent for what the viewer chose in Settings (ADR 0020). */
public val AccentChoice.accent: Accent
    get() =
        when (this) {
            AccentChoice.Scarlet -> Accent.Scarlet
            AccentChoice.Rose -> Accent.Rose
            AccentChoice.Ember -> Accent.Ember
            AccentChoice.Amber -> Accent.Amber
            AccentChoice.Lime -> Accent.Lime
            AccentChoice.Moss -> Accent.Moss
            AccentChoice.Teal -> Accent.Teal
            AccentChoice.Azure -> Accent.Azure
            AccentChoice.Cobalt -> Accent.Cobalt
            AccentChoice.Iris -> Accent.Iris
            AccentChoice.Violet -> Accent.Violet
            AccentChoice.Mono -> Accent.Mono
        }
