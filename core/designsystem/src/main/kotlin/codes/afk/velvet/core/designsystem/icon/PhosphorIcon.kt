package codes.afk.velvet.core.designsystem.icon

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Every icon Velvet draws: the Phosphor (MIT) glyphs the prototype uses, each in a Regular (outline) and a Fill weight.
 *
 * Show one with [VelvetIcon]. The set is closed on purpose: a new icon is a new entry here plus a run of
 * `tools/generate-phosphor-icons.py`, which reads the Phosphor names from this list.
 *
 * Transport and status icons ([alwaysFill]) are solid in every state; all others are outlined at rest and filled when
 * the element they sit on is focused, selected, current or on.
 */
public enum class PhosphorIcon(internal val phosphorName: String, public val alwaysFill: Boolean = false) {
    Search("magnifying-glass"),
    Home("house"),
    Movies("film-strip"),
    Series("television-simple"),
    Library("bookmark-simple"),
    Settings("gear-six"),
    Play("play", alwaysFill = true),
    Pause("pause", alwaysFill = true),
    Next("skip-forward", alwaysFill = true),
    SeekBack("rewind", alwaysFill = true),
    SeekForward("fast-forward", alwaysFill = true),
    Wifi("wifi-high", alwaysFill = true),
    Battery("battery-full", alwaysFill = true),
    Captions("closed-captioning"),
    Audio("speaker-high"),
    Check("check-fat"),
    Plus("plus"),
    ChevronRight("caret-right"),
    ChevronDown("caret-down"),
    ChevronLeft("caret-left"),
    Microphone("microphone"),
    Close("x"),
    Layers("stack"),
    Trailer("monitor-play"),
    Bolt("lightning"),
    Addons("puzzle-piece"),
    Sliders("sliders-horizontal"),
    User("user"),
    Info("info"),
    Clock("clock"),
    Sort("arrows-down-up"),
    Grip("dots-six-vertical"),
    Backspace("backspace"),
    Speed("gauge"),
    More("dots-three"),
    Sync("arrows-clockwise"),
    Lock("lock-simple"),
    LockOpen("lock-simple-open"),
    Brightness("sun"),
    Restart("arrow-counter-clockwise"),
    Stats("chart-bar"),
    Warning("warning");

    /** The Regular weight, built on first use and cached for the life of the process. */
    public val outline: ImageVector by
        lazy(LazyThreadSafetyMode.PUBLICATION) {
            phosphorVector(this, PhosphorRegularPaths)
        }

    /** The Fill weight, built on first use and cached for the life of the process. */
    public val fill: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) { phosphorVector(this, PhosphorFillPaths) }

    /** The weight to draw: always [fill] for transport and status icons, otherwise [fill] only when [active]. */
    public fun vector(active: Boolean): ImageVector = if (alwaysFill || active) fill else outline
}
