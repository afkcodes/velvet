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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A phone tile lacking its art asks for it once it has stayed on screen this long, so a fling past asks nothing. */
internal const val ART_REST_MILLIS = 300L

/**
 * What the phone's Home says is on screen: the rows, which load the catalogs near them, and the tiles lacking their
 * art, which ask for it. (On TV, focus says which row the viewer is at, and its cards show only posters.)
 */
@Stable
internal interface PhoneScreenControls {
    /** The phone tile of [title], which lacks its backdrop or logo, is on screen: its art is wanted. */
    fun onArtShown(title: MetaPreview)

    /** The phone tile of [title], shown by [onArtShown], has left the screen. */
    fun onArtHidden(title: MetaPreview)

    /** The phone's row [rowKey] (a [RowItem.key]) is on screen, or about to be. */
    fun onRowShown(rowKey: String)

    /** The phone's row [rowKey], shown by [onRowShown], has left the screen. */
    fun onRowHidden(rowKey: String)
}

/**
 * What is on the phone's screen. The rows on it ([rowsOnScreen]) say which catalogs to load. A tile lacking its art
 * that stays on it [ART_REST_MILLIS] asks its add-on for the art, and stops asking when it leaves first: only what is
 * on screen is ever asked for, never a whole row.
 */
internal class PhoneScreen(private val art: TitleArtRepository) : PhoneScreenControls {
    /** The tiles lacking their art that are on screen, by [artKey]. */
    private val tiles = MutableStateFlow<Map<String, MetaPreview>>(emptyMap())

    private val rows = MutableStateFlow<Set<String>>(emptySet())

    /** The keys of the rows on screen (or about to be), as [RowItem.key]s. */
    val rowsOnScreen: StateFlow<Set<String>> = rows.asStateFlow()

    override fun onArtShown(title: MetaPreview) {
        tiles.update { it + (title.artKey to title) }
    }

    override fun onArtHidden(title: MetaPreview) {
        tiles.update { it - title.artKey }
    }

    override fun onRowShown(rowKey: String) {
        rows.update { it + rowKey }
    }

    override fun onRowHidden(rowKey: String) {
        rows.update { it - rowKey }
    }

    /** [rows] with the art their tiles lack: what is known at once, then what the tiles on screen ask for. */
    fun fill(rows: Flow<HomeRows>): Flow<HomeRows> = channelFlow {
        val found = MutableStateFlow<Map<String, CardArt>>(emptyMap())
        val asking = mutableMapOf<String, Job>()
        launch {
            tiles.collect { shown ->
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
