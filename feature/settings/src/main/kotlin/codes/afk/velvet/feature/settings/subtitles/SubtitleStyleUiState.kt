package codes.afk.velvet.feature.settings.subtitles

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import codes.afk.velvet.core.model.BoxDarkness
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleHeight
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle

/** The picture the preview's subtitles stand on. */
@Immutable
internal sealed interface PreviewFrame {
    /** Still finding out what was watched last: the preview waits on the card's colour. */
    data object Finding : PreviewFrame

    /** A still or the backdrop of the title watched last, at [url] (the image loader's cache has it, as a rule). */
    data class Art(val url: String) : PreviewFrame

    /** Nothing watched yet, or nothing to show of it: Velvet's own neutral frame. */
    data object Neutral : PreviewFrame
}

/** The subtitle style page: the viewer's [style], the [frame] its preview shows, and whether a choice was not saved. */
@Immutable
internal data class SubtitleStyleUiState(
    val style: SubtitleStyle = SubtitleStyle(),
    val frame: PreviewFrame = PreviewFrame.Finding,
    val couldNotSave: Boolean = false,
)

/** Everything the viewer can do on the page. The route implements it with the ViewModel; a test records it. */
@Stable
internal interface SubtitleStyleActions {
    fun onSize(size: SubtitleSize)

    fun onColor(color: SubtitleColor)

    fun onEdge(edge: SubtitleEdge)

    fun onBoxDarkness(darkness: BoxDarkness)

    fun onHeight(height: SubtitleHeight)

    fun onKeepClear(on: Boolean)

    /** Every choice back as it was before the viewer made any. */
    fun onReset()

    /** The page has said that a choice was not saved. */
    fun onProblemShown()

    fun onBack()
}

/** Where the viewer can go from the page, supplied by the app: it owns the back stack. */
public class SubtitleStyleNavigation(public val onBack: () -> Unit)
