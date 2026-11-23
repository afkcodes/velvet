package codes.afk.velvet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.feature.detail.DetailNavigation

// A title's page: where it leads. Nothing opens it yet: until its designed layouts land, a plain stand-in is registered
// and Home's posters lead nowhere, as before.

/** A title's page opens over whatever led to it; Back returns there. */
internal fun AppNavigator.openDetail(type: ContentType, id: String) {
    push(Detail(type.value, id))
}

/** A title's page opens the player for one of its videos over itself; the release is already in the holder. */
internal fun AppNavigator.openPlayer(type: String, videoId: String, title: String) {
    push(Player(type, videoId, title))
}

/**
 * What a title's page does: Play, an episode or a source opens the player over it (the page has handed the release to
 * the holder), "More" opens another title's page, and Back leaves.
 */
@Composable
internal fun rememberDetailNavigation(navigator: AppNavigator): DetailNavigation =
    remember(navigator) {
        DetailNavigation(
            onOpenPlayer = { type: String, videoId: String, title: String ->
                navigator.openPlayer(type, videoId, title)
            },
            onOpenTitle = { type: ContentType, id: String -> navigator.openDetail(type, id) },
            onBack = { navigator.back() },
        )
    }
