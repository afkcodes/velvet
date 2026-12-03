package codes.afk.velvet.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Every icon Velvet draws: Remix Icon (Apache-2.0) glyphs. An icon is drawn in Remix's line style at rest ([restName],
 * `<remixName>-line`) and as its [activeName] glyph, the fill style by default, when the element it sits on is active:
 * the current page, an on or selected toggle, a pressed button, a focused TV control. [solid] icons (the transport
 * glyphs, and the marks that state a fact: a rating's star, a ready release's bolt, a watched episode's check) are
 * always the active glyph. [Search] is the one exception to line and fill: Remix's search fills are a solid blob, so
 * the active Search is Velvet's own glyph, `search-line` drawn 1.35 times as thick ([VelvetSearchBold]); its
 * [activeName] is the line it is drawn from.
 *
 * Show one with [VelvetIcon]. The set is closed on purpose: a new icon is a new entry here plus a run of
 * `tools/generate-remix-icons.py`, which reads the Remix names (and any `activeName`) from this list.
 */
public enum class RemixIcon(
    internal val remixName: String,
    internal val solid: Boolean = false,
    internal val activeName: String = "$remixName-fill",
) {
    Search("search", activeName = "search-line"),
    Home("home-5"),
    Movies("film"),
    Series("tv-2"),
    Library("bookmark"),
    Settings("settings-3"),
    Play("play", solid = true),
    Pause("pause", solid = true),
    SeekBack("rewind", solid = true),
    SeekForward("speed", solid = true),
    Captions("closed-captioning"),
    Audio("volume-up"),
    Check("check"),
    Plus("add"),
    ChevronRight("arrow-right-s"),
    ChevronLeft("arrow-left-s"),
    Close("close"),
    Layers("stack"),
    Trailer("movie"),
    Info("information"),
    Clock("time"),
    Sort("arrow-up-down"),
    Backspace("delete-back-2"),
    More("more"),
    Lock("lock"),
    LockOpen("lock-unlock"),
    Brightness("sun"),
    Star("star", solid = true),
    Bolt("flashlight", solid = true),
    Watched("checkbox-circle", solid = true),
    History("history"),
    EyeOff("eye-off"),
    ClearField("close-circle"),
    ChevronDown("arrow-down-s"),
    Addons("puzzle"),
    Hd("hd"),
    // A gauge: playback speed in the player, frame-rate matching in Settings.
    Speed("speed-up"),
    Language("global"),
    Shield("shield-keyhole"),
    Link("links"),
    Offline("wifi-off"),
    Refresh("refresh"),
    Delete("delete-bin"),
    ArrowUp("arrow-up"),
    ArrowDown("arrow-down"),

    // The phone player (its mock): the 10-second jumps are line at rest and fill under the finger, as its other glass.
    Replay10("replay-10"),
    Forward10("forward-10"),
    Episodes("play-list"),
    NextEpisode("skip-forward"),
    PictureFit("aspect-ratio"),
    Timer("timer"),
    Warning("error-warning"),
    Stats("bar-chart-box"),
    Minus("subtract"),

    // The backup (its mock): Settings' row, making one, and the passphrase shown (fill) or hidden (line).
    Archive("archive"),
    Download("download"),
    Eye("eye"),

    // The phone player's top row: picture-in-picture.
    PictureInPicture("picture-in-picture-2"),

    // The subtitle style page (its mock): the colour row.
    Palette("palette"),

    // The player's chapters: More's row on the phone, the list's button on TV.
    Chapters("book-open"),

    // The cast: More's row in the player and Settings' row, and someone with no picture.
    Cast("group"),
    Person("user-3");

    /** The Remix symbol drawn at rest: always the line style. */
    internal val restName: String = "$remixName-line"

    /** The glyph at rest, built on first use and cached for the life of the process. */
    public val restVector: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) { remixVector(restName) }

    /** The glyph when active, built on first use and cached for the life of the process. */
    public val activeVector: ImageVector by
        lazy(LazyThreadSafetyMode.PUBLICATION) { if (this == Search) VelvetSearchBold else remixVector(activeName) }

    /** The glyph to draw: [activeVector] when [active] or for a [solid] icon, otherwise [restVector]. */
    public fun vector(active: Boolean): ImageVector = if (active || solid) activeVector else restVector
}

/** Remix draws on a 24 x 24 grid, which is also an icon's intrinsic size; callers size it with a modifier. */
private const val GRID = 24f

/** Builds the vector of the generated Remix [symbol] (`home-5-line`); the colour is applied at draw time. */
private fun remixVector(symbol: String): ImageVector {
    val path = checkNotNull(RemixPaths[symbol]) { "No path data for $symbol" }
    return ImageVector.Builder(
            name = symbol,
            defaultWidth = GRID.dp,
            defaultHeight = GRID.dp,
            viewportWidth = GRID,
            viewportHeight = GRID,
        )
        .addPath(PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black))
        .build()
}
