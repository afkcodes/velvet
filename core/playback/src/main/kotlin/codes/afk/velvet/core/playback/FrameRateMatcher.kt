package codes.afk.velvet.core.playback

import android.view.Window

/**
 * Switches the display to the video's frame rate while it plays, and up to the video's resolution when the video is
 * taller than the display's current mode (a 4K film on a 4K TV set to 1080p), and back afterwards. The TV's player
 * screen owns one for its window: call [match] once, when the video's frame rate and size are known (they are in
 * [PlaybackDiagnostics.video][VideoDiagnostics.frameRate]), and [restore] when the screen closes.
 *
 * It asks the system for a display mode through `preferredDisplayModeId`, which works on Fire OS 7 and up and on
 * Android 11+, where the mode switch may blank the screen for a moment, longer when the resolution changes too (see
 * [DisplayModeChooser] for how a mode is chosen). On Android 11+ Media3 additionally tells the surface the frame rate
 * (`Surface.setFrameRate`), which handles the seamless cases by itself.
 *
 * Only the TV's player uses it. The phone's asks for no mode, as other apps don't: there the surface's frame rate is a
 * vote the phone's own policy weighs against touches and the controls, so they draw faster than the film. Holding a
 * phone's mode kept the motorola signature at 24 Hz with the controls up, so they drew at 24 fps too, and that phone
 * caps a fullscreen video at 60 Hz, so no faster multiple helps (measured 2026-12-29).
 *
 * The frame rate is known before the first frame: MP4's as Media3 reads it, Matroska's and WebM's from the track's
 * DefaultDuration ([MatroskaChapterExtractor]) or, without one, from its first samples' times ([FrameRateTrackOutput]).
 */
public class FrameRateMatcher
internal constructor(private val window: Window, private val readDisplay: () -> DisplayModes?) {
    /** Where the window's preferred mode was before [match] changed it; null while nothing was changed. */
    private var originalModeId: Int? = null

    public constructor(window: Window) : this(window, { readDisplayModes(window.context) })

    /**
     * Asks for the display mode that suits a video of [frameRate] and, when known, [widthPx] by [heightPx] (0 when
     * unknown). Returns the mode requested, or null when the display has no suitable one or an unknown frame rate
     * (nothing changes then).
     */
    public fun match(frameRate: Float, widthPx: Int, heightPx: Int): DisplayModeInfo? =
        readDisplay()
            ?.let { display ->
                DisplayModeChooser.choose(
                    display.supported,
                    display.current,
                    ContentVideo(frameRate, widthPx, heightPx),
                )
            }
            ?.also { setPreferredMode(it.id) }

    /** Gives the display back to the system's own choice (or whatever the window preferred before [match]). */
    public fun restore() {
        val original = originalModeId ?: return
        originalModeId = null
        setPreferredModeId(original)
    }

    private fun setPreferredMode(modeId: Int) {
        if (originalModeId == null) originalModeId = window.attributes.preferredDisplayModeId
        setPreferredModeId(modeId)
    }

    private fun setPreferredModeId(modeId: Int) {
        val attributes = window.attributes
        attributes.preferredDisplayModeId = modeId
        window.attributes = attributes
    }
}
