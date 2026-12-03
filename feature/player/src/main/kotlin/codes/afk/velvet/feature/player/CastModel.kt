package codes.afk.velvet.feature.player

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CastRepository
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.ContentType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The cast of the film or the episode playing, for More's "Cast" panel. */
@Immutable
internal sealed interface PlayerCastUi {
    /** Not looked up yet, or being looked up. */
    data object Looking : PlayerCastUi

    /** Nobody is listed. */
    data object Nobody : PlayerCastUi

    /** They could not be looked up; opening the panel again asks again. */
    data object Failed : PlayerCastUi

    data class People(val members: ImmutableList<CastMember>) : PlayerCastUi
}

/** The ids TMDB can look a title up by are IMDb's. */
private const val IMDB_PREFIX = "tt"

/**
 * Who is in what plays ([playing], its video id), for More's "Cast". The panel is offered while there is a TMDB token
 * and the video goes by an IMDb id; nobody is looked up until it is opened, and then once for each video.
 */
internal class CastModel(
    private val type: ContentType,
    private val casts: CastRepository,
    private val playing: Flow<String?>,
    private val local: MutableStateFlow<Local>,
) {
    suspend fun run() {
        combine(casts.available, playing) { available, id ->
                id?.takeIf { available && it.startsWith(IMDB_PREFIX) }
            }
            .distinctUntilChanged()
            .collectLatest { videoId ->
                show(PlayerCastUi.Looking.takeIf { videoId != null })
                if (videoId != null) lookUpWhenOpened(videoId)
            }
    }

    private suspend fun lookUpWhenOpened(videoId: String) {
        local
            .map { it.panel == PlayerPanel.Cast }
            .distinctUntilChanged()
            .collectLatest { open ->
                if (open && local.value.cast !is PlayerCastUi.People) {
                    show(PlayerCastUi.Looking)
                    show(lookUp(videoId))
                }
            }
    }

    private suspend fun lookUp(videoId: String): PlayerCastUi =
        when (val found = casts.videoCast(type, videoId)) {
            is Outcome.Failure -> PlayerCastUi.Failed
            is Outcome.Success ->
                if (found.value.isEmpty()) PlayerCastUi.Nobody else PlayerCastUi.People(found.value.toImmutableList())
        }

    private fun show(cast: PlayerCastUi?) = local.update { it.copy(cast = cast) }
}
