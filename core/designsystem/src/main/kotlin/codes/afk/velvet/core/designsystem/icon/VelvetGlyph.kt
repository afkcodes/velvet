package codes.afk.velvet.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Every glyph Velvet draws: Hanji's icons (ADR 0020; reshaped from Solar by 480 Design, CC BY 4.0), each named by what
 * it means in Velvet and drawn from Hanji's icon [hanjiName]. A glyph is Hanji's outline at rest and its solid when the
 * element it sits on is active: the current page, an on or selected toggle, a pressed button, a focused TV control.
 * [solid] glyphs (Play and Pause, and the marks that state a fact: a rating's star, a ready release's bolt, a watched
 * episode's check) are always the solid. Search is the one exception to outline and solid ([activeIsBolder]): Hanji's
 * solid magnifier is a filled disc, which reads as a dot, so the active Search is its outline drawn [BOLDER] times as
 * thick, the way Hanji's own tab bar thickens a chosen tab's outline.
 *
 * Show one with [VelvetIcon]. The set is closed on purpose: a new glyph is a new entry here plus a run of
 * `tools/generate-hanji-icons.py`, which reads the Hanji names (and `activeIsBolder`) from this list.
 */
public enum class VelvetGlyph(
    internal val hanjiName: String,
    internal val solid: Boolean = false,
    internal val activeIsBolder: Boolean = false,
) {
    Search("minimalistic-magnifier", activeIsBolder = true),
    Home("home-2"),
    Movies("video-frame"),
    Series("tv"),
    Library("bookmark"),
    Settings("settings"),
    Play("play", solid = true),
    Pause("pause", solid = true),
    Captions("subtitles"),
    Audio("soundwave"),
    Check("check"),
    Plus("add"),
    ChevronRight("alt-arrow-right"),
    ChevronLeft("alt-arrow-left"),
    Close("close"),
    Layers("layers"),
    Trailer("video-frame-play-horizontal"),
    Info("info-circle"),
    Clock("clock-circle"),
    Backspace("backspace"),
    More("menu-dots"),
    Lock("lock-keyhole-minimalistic"),
    LockOpen("lock-keyhole-minimalistic-unlocked"),
    Brightness("sun"),
    Star("star", solid = true),
    Bolt("bolt", solid = true),
    Watched("check-circle", solid = true),
    History("history"),
    EyeOff("eye-off"),
    ClearField("close-circle"),
    ChevronDown("alt-arrow-down"),
    // Hanji has no puzzle piece: add-ons are tiles with one being added.
    Addons("widget-add"),
    Hd("high-definition"),
    // Playback speed in the player, frame-rate matching in Settings.
    Speed("playback-speed"),
    Language("global"),
    Shield("shield-keyhole"),
    Link("link"),
    Offline("wi-fi-off"),
    Refresh("refresh"),
    Delete("trash-bin-minimalistic"),
    ArrowUp("arrow-up"),
    ArrowDown("arrow-down"),

    // The 10-second jumps, the phone's and the TV's: the outline at rest and the solid under the finger or in focus,
    // as the player mocks draw them.
    Replay10("rewind-10-seconds-back"),
    Forward10("rewind-10-seconds-forward"),
    // Chapters take Hanji's playlist (the TV player mock), so episodes are a library of videos.
    Episodes("video-library"),
    NextEpisode("skip-next"),
    PictureFit("full-screen-square"),
    Timer("stopwatch"),
    Warning("danger-triangle"),
    Stats("chart-square"),
    Minus("minus"),

    // The backup (its mock): Settings' row, making one, and the passphrase shown (solid) or hidden (outline).
    Archive("archive"),
    Download("download-minimalistic"),
    Eye("eye"),

    // The phone player's top row: picture-in-picture.
    PictureInPicture("pip"),

    // The subtitle style page (its mock): the colour row.
    Palette("palette-2"),

    // The player's chapters: More's row on the phone, the list's button on TV (the TV player mock).
    Chapters("playlist"),

    // The cast: More's row in the player and Settings' row, and someone with no picture.
    Cast("users-group-rounded"),
    Person("user"),

    // The player's volume gesture (Audio, a sound wave, is the audio track).
    Volume("volume-loud"),

    // A source that downloads before it plays (the Sources mocks' "Downloads first").
    Hourglass("hourglass");

    /** The glyph at rest, Hanji's outline, built on first use and cached for the life of the process. */
    public val restVector: ImageVector by
        lazy(LazyThreadSafetyMode.PUBLICATION) { drawingVector("$hanjiName-outline", outline()) }

    /**
     * The glyph when active, Hanji's solid (or, [activeIsBolder], the outline drawn [BOLDER] times as thick), built on
     * first use and cached for the life of the process.
     */
    public val activeVector: ImageVector by
        lazy(LazyThreadSafetyMode.PUBLICATION) {
            if (activeIsBolder) drawingVector("$hanjiName-bolder", outline(), weight = BOLDER)
            else drawingVector("$hanjiName-solid", checkNotNull(HanjiSolids[hanjiName]) { "No solid for $hanjiName" })
        }

    /** The glyph to draw: [activeVector] when [active] or for a [solid] glyph, otherwise [restVector]. */
    public fun vector(active: Boolean): ImageVector = if (active || solid) activeVector else restVector

    private fun outline(): List<Mark> = checkNotNull(HanjiOutlines[hanjiName]) { "No outline for $hanjiName" }
}

/** How much thicker than its outline the active Search is drawn: the weight Velvet's bold Search has had since 0015. */
internal const val BOLDER = 1.35f

/** Hanji draws on a 24 x 24 grid, which is also a glyph's intrinsic size; callers size it with a modifier. */
private const val GRID = 24f

/** The colour a glyph is drawn in; [VelvetIcon] tints it at draw time. */
private val Ink = SolidColor(Color.Black)

/**
 * The vector of a Hanji drawing: its lines stroked with round caps and joins, as Hanji draws them, [weight] times as
 * thick as drawn; its fills filled.
 */
private fun drawingVector(name: String, marks: List<Mark>, weight: Float = 1f): ImageVector {
    val builder = ImageVector.Builder(name, GRID.dp, GRID.dp, GRID, GRID)
    marks.forEach { mark ->
        val nodes = PathParser().parsePathString(mark.path).toNodes()
        when (mark) {
            is Mark.Stroke ->
                builder.addPath(
                    nodes,
                    stroke = Ink,
                    strokeLineWidth = mark.width * weight,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            is Mark.Fill -> builder.addPath(nodes, fill = Ink)
            is Mark.EvenOdd -> builder.addPath(nodes, pathFillType = PathFillType.EvenOdd, fill = Ink)
        }
    }
    return builder.build()
}
