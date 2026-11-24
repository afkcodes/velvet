package codes.afk.velvet.feature.settings.subtitles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.model.WatchProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * The subtitle style page: the viewer's style as the preferences hold it, every choice saved as it is made, and the
 * frame the preview stands on, the title watched last (an episode's still, else the title's backdrop, from the cached
 * detail), else Velvet's neutral frame.
 */
@HiltViewModel
internal class SubtitleStyleViewModel
@Inject
constructor(
    private val preferences: PreferencesRepository,
    progress: ProgressRepository,
    private val meta: MetaRepository,
) : ViewModel() {
    private val couldNotSave = MutableStateFlow(false)

    private val frame: Flow<PreviewFrame> =
        combine(progress.continueWatching(limit = 1), progress.watched()) { going, done ->
                (going.take(1) + done.take(1)).maxByOrNull { it.updatedAt }
            }
            .distinctUntilChangedBy { it?.videoId }
            .map { last -> last?.let { frameOf(it) } ?: PreviewFrame.Neutral }
            .onStart { emit(PreviewFrame.Finding) }

    val state: StateFlow<SubtitleStyleUiState> =
        combine(
                preferences.preferences.map { it.subtitleStyle }.distinctUntilChanged(),
                frame,
                couldNotSave,
                ::SubtitleStyleUiState,
            )
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SubtitleStyleUiState())

    /** Changes the style to what [change] makes of it, and saves it; the page says so if it could not be saved. */
    fun onChange(change: (SubtitleStyle) -> SubtitleStyle) {
        viewModelScope.launch {
            if (preferences.updateSubtitleStyle(change) is Outcome.Failure) couldNotSave.value = true
        }
    }

    fun onReset() = onChange { SubtitleStyle() }

    fun onProblemShown() {
        couldNotSave.value = false
    }

    /** The picture of [last]: its episode's still, else its title's backdrop; null when the detail has neither. */
    private suspend fun frameOf(last: WatchProgress): PreviewFrame? {
        val detail = (meta.meta(last.title.type, last.title.id).firstOrNull() as? Outcome.Success)?.value ?: return null
        val still = detail.videos.firstOrNull { it.id == last.videoId }?.thumbnail
        return (still ?: detail.background)?.let(PreviewFrame::Art)
    }
}
