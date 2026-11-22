package codes.afk.velvet.feature.streams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.data.StreamRepository
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.data.audioLanguageCodes
import codes.afk.velvet.core.data.label
import codes.afk.velvet.core.data.subtitleLanguageCodes
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.Stream
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The video the list is for. [title] is what the screen that opened it called the title; it is shown at once. */
internal data class StreamsRequest(val type: ContentType, val videoId: String, val title: String)

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: a new attempt replaces the one in flight
@HiltViewModel(assistedFactory = StreamsViewModel.Factory::class)
internal class StreamsViewModel
@AssistedInject
constructor(
    @Assisted private val request: StreamsRequest,
    private val streams: StreamRepository,
    videoInfo: VideoInfoLoader,
    private val chosen: ChosenStreamHolder,
    preferences: PreferencesRepository,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(request: StreamsRequest): StreamsViewModel
    }

    private val attempt = MutableStateFlow(0)

    /** The viewer's playback choices (Settings), kept current so a tap never waits for the file. */
    private val playback: StateFlow<PlaybackPreferences> =
        preferences.preferences
            .map { it.playback }
            .stateIn(viewModelScope, SharingStarted.Eagerly, PlaybackPreferences())

    /** The streams the rows stand for. They stay here: a link is a secret and the state is drawn, logged and saved. */
    @Volatile private var playable: Map<String, Stream> = emptyMap()

    private val view: Flow<StreamsView> =
        attempt
            .flatMapLatest {
                combine(streams.streams(request.type, request.videoId), playback.map { it.quality }) { results, quality
                        ->
                        streamsView(results, quality)
                    }
                    .onStart { emit(streamsView(null)) }
            }
            .onEach { playable = it.playable }

    private val info = flow {
        emit(null)
        emit(videoInfo.info(request.type, request.videoId))
    }

    val state: StateFlow<StreamsUiState> =
        combine(view, info) { view, info ->
                StreamsUiState(
                    title = request.title,
                    episode = info?.episode?.label,
                    backdrop = info?.backdrop ?: info?.poster,
                    content = view.content,
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StreamsUiState(request.title))

    /**
     * Hands the release of row [key] to the player. Call it right before navigating to the player; returns false when
     * the row is no longer in the list (then nothing happens).
     */
    fun choose(key: String): Boolean {
        val stream = playable[key] ?: return false
        val choices = playback.value
        chosen.set(
            ChosenStream(
                videoId = request.videoId,
                title = request.title,
                stream = stream,
                subtitles = stream.subtitles,
                preferredAudioLanguages = choices.audioLanguageCodes(),
                preferredSubtitleLanguages = choices.subtitleLanguageCodes(),
            )
        )
        return true
    }

    /** Asks the add-ons again, after they all failed or none had anything. */
    fun retry() {
        attempt.value++
    }
}
