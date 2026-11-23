package codes.afk.velvet.feature.library

import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.TitleArt

// The tiles of the Library's grid: what each title's art is, asked for once for every title the lists hold.

/** Every title the lists hold, once each, as a card would ask for its art. */
internal fun LibraryData.titles(): List<MetaPreview> {
    val saved = watchlist.map { MetaPreview(it.id, it.type, it.name, it.poster, null, null, emptyList()) }
    val played =
        (continueWatching + watched).map {
            MetaPreview(it.title.id, it.title.type, it.title.name, it.title.poster, null, null, emptyList())
        }
    return (saved + played).distinctBy { titleKey(it.type, it.id) }
}

/** [this] poster with the backdrop and logo of its title in [art] (by [titleKey]), when there is any. */
internal fun LibraryPoster.withArtFrom(art: Map<String, MetaPreview>): LibraryPoster {
    val known = art[titleKey(type, id)] ?: return this
    return copy(background = known.background, logo = known.logo)
}

/** What this poster's card shows. */
internal val LibraryPoster.art: TitleArt
    get() = TitleArt(name, background, logo, poster)
