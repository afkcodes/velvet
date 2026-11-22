package codes.afk.velvet.core.designsystem.icon

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Every icon Velvet draws: the Phosphor (MIT) glyphs, all in the Fill (solid) weight (the owner's rule: solid icons).
 *
 * Show one with [VelvetIcon]. The set is closed on purpose: a new icon is a new entry here plus a run of
 * `tools/generate-phosphor-icons.py`, which reads the Phosphor names from this list.
 */
public enum class PhosphorIcon(internal val phosphorName: String) {
    Search("magnifying-glass"),
    Home("house"),
    Movies("film-strip"),
    Series("television-simple"),
    Library("bookmark-simple"),
    Settings("gear-six"),
    Play("play"),
    Pause("pause"),
    Next("skip-forward"),
    SeekBack("rewind"),
    SeekForward("fast-forward"),
    Wifi("wifi-high"),
    Battery("battery-full"),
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

    /** The solid drawing, built on first use and cached for the life of the process. */
    public val vector: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) { phosphorVector(this, PhosphorFillPaths) }
}
