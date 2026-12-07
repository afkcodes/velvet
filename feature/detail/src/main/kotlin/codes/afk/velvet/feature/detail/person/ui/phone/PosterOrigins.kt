package codes.afk.velvet.feature.detail.person.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import codes.afk.velvet.core.designsystem.flight.CoverOrigin
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberLateCoverOrigin
import codes.afk.velvet.core.model.PersonTitle
import codes.afk.velvet.feature.detail.person.OpenTitle
import codes.afk.velvet.feature.detail.person.key

/**
 * The person's posters as flights' ends, by title, while they are composed. A poster learns which page it opens only
 * once its title's id has been looked up, after the tap: the page opening it takes its picture through this ([take])
 * just before it opens, and it flies into that page's hero.
 */
@Stable
internal class PosterOrigins {
    private val origins = HashMap<String, CoverOrigin>()

    fun put(key: String, origin: CoverOrigin) {
        origins[key] = origin
    }

    fun remove(key: String, origin: CoverOrigin) {
        if (origins[key] === origin) origins.remove(key)
    }

    /** [open]'s page opens: the poster it was tapped on flies into its hero. */
    fun take(open: OpenTitle) {
        origins[open.from]?.take(FlightKey(open.type.value, open.id))
    }
}

/** [title]'s poster as the start of a flight to the page it opens, kept in [posters] while it is composed. */
@Composable
internal fun rememberPosterOrigin(title: PersonTitle, posters: PosterOrigins): CoverOrigin {
    val origin = rememberLateCoverOrigin()
    DisposableEffect(posters, title.key, origin) {
        posters.put(title.key, origin)
        onDispose { posters.remove(title.key, origin) }
    }
    return origin
}
