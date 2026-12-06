package codes.afk.velvet.feature.home

import androidx.compose.runtime.Stable
import codes.afk.velvet.core.data.CardArt
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.data.TitleArtRepository
import codes.afk.velvet.core.data.artKey
import codes.afk.velvet.core.model.MetaPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A phone tile lacking its art asks for it once it has stayed on screen this long, so a fling past asks nothing. */
internal const val ART_REST_MILLIS = 300L

/** What the phone's tiles say about the art they lack while they are on screen (a TV card shows only its poster). */
@Stable
internal interface TileArtControls {
    /** A phone tile whose [title] lacks its backdrop or logo is on screen: its art is wanted. */
    fun onArtShown(title: MetaPreview)

    /** The phone tile of [title], shown by [onArtShown], has left the screen. */
    fun onArtHidden(title: MetaPreview)
}

/**
 * The art the phone's tiles lack: what is known of each title without asking anyone at once, and for a tile on screen
 * ([onArtShown]) that stays there [ART_REST_MILLIS], from its add-on; a tile that leaves before its answer stops being
 * asked about. Only what is on screen is ever asked for, never a whole row.
 */
internal class PhoneTileArt(private val art: TitleArtRepository) : TileArtControls {
    /** The tiles lacking their art that are on screen, by [artKey]. */
    private val onScreen = MutableStateFlow<Map<String, MetaPreview>>(emptyMap())

    override fun onArtShown(title: MetaPreview) {
        onScreen.update { it + (title.artKey to title) }
    }

    override fun onArtHidden(title: MetaPreview) {
        onScreen.update { it - title.artKey }
    }

    /** [rows] with the art their tiles lack: what is known at once, then what the tiles on screen ask for. */
    fun fill(rows: Flow<HomeRows>): Flow<HomeRows> = channelFlow {
        val found = MutableStateFlow<Map<String, CardArt>>(emptyMap())
        val asking = mutableMapOf<String, Job>()
        launch {
            onScreen.collect { shown ->
                (asking.keys - shown.keys).forEach { key -> asking.remove(key)?.cancel() }
                shown
                    .filterKeys { it !in asking && it !in found.value }
                    .forEach { (key, title) ->
                        asking[key] = launch {
                            delay(ART_REST_MILLIS)
                            art.artOf(title)?.let { got -> found.update { it + (key to got) } }
                        }
                    }
            }
        }
        val withKnown = rows.onEach { home ->
            val known = art.knownArt(home.rows.flatMap { it.items })
            found.update { known + it }
        }
        combine(withKnown, found) { home, filled -> home.filledWith(filled) }.collect(::send)
    }
}
