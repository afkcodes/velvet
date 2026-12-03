package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.PersonPage
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.feature.detail.DetailNavigation
import codes.afk.velvet.feature.detail.person.PersonNavigation

// A title's page and a person's: how they are reached, and where they lead.

/**
 * A title's page opens over whatever led to it; Back returns there. [cover] is the picture of the card tapped, which
 * the page's hero shows until the title's own art comes.
 */
internal fun AppNavigator.openDetail(type: ContentType, id: String, cover: String? = null) {
    push(Detail(type.value, id, cover = cover))
}

/**
 * A title's page opens the player for one of its videos over itself; the release is already in the holder. [resume]
 * when the viewer tapped Resume.
 */
internal fun AppNavigator.openPlayer(type: String, videoId: String, title: String, resume: Boolean = false) {
    push(Player(type, videoId, title, resume))
}

/**
 * What a title's page does: Play, an episode or a source opens the player over it (the page has handed the release to
 * the holder), "More" opens another title's page, someone in the cast opens theirs, the trailer opens outside the app,
 * and Back leaves. Where the app has the See all page ([seeAll], the phone), "More Drama" opens the catalog on that
 * genre.
 */
@Composable
internal fun rememberDetailNavigation(navigator: AppNavigator, seeAll: Boolean = false): DetailNavigation {
    val context = LocalContext.current
    return remember(navigator, context, seeAll) {
        DetailNavigation(
            onOpenPlayer = { type: String, videoId: String, title: String, resume: Boolean ->
                navigator.openPlayer(type, videoId, title, resume)
            },
            onOpenTitle = { type: ContentType, id: String, cover: String? -> navigator.openDetail(type, id, cover) },
            onOpenPerson = { person: CastMember ->
                navigator.push(PersonPage(person.personId, person.name, person.photo))
            },
            onOpenTrailer = { youtubeId: String -> context.openTrailer(youtubeId) },
            onBack = { navigator.back() },
            onSeeAll =
                if (seeAll) { catalog: CatalogKey, genre: String -> navigator.openSeeAll(catalog, genre) } else null,
        )
    }
}

/** What a person's page does: a film or show they were in opens its title's page, and Back leaves. */
@Composable
internal fun rememberPersonNavigation(navigator: AppNavigator): PersonNavigation =
    remember(navigator) {
        PersonNavigation(
            onOpenTitle = { type: ContentType, id: String, cover: String? -> navigator.openDetail(type, id, cover) },
            onBack = { navigator.back() },
        )
    }
