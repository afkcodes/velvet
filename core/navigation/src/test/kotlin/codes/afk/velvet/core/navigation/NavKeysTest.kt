package codes.afk.velvet.core.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import kotlinx.serialization.PolymorphicSerializer
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Saves and restores keys the way the back stack does: through a `Bundle`, with [NavKeysConfiguration]. */
@RunWith(RobolectricTestRunner::class)
class NavKeysTest {
    private val serializer = PolymorphicSerializer(NavKey::class)

    private val everyKey: List<NavKey> =
        listOf(
            Setup(),
            Setup(another = true),
            Home,
            Detail(type = "series", id = "tt0903747"),
            Detail(
                type = "series",
                id = "tt0903747",
                cover = "https://images.metahub.space/poster/small/tt0903747/img",
                sources = "tt0903747:1:1",
            ),
            PersonPage(id = 7, name = "An Actor", photo = "https://image.tmdb.org/t/p/w185/seven.jpg"),
            PersonPage(id = 8, name = "Another Actor"),
            Search,
            Library,
            Settings,
            Backup(),
            Backup(restore = true),
            SeeAll(addon = "9f86d081884c7d65", type = "movie", catalogId = "top"),
            AddonPage(addon = "9f86d081884c7d65"),
            SubtitleStylePage,
            AppearancePage,
            AddonsPage,
            Player(type = "movie", videoId = "tt0111161", title = "The Shawshank Redemption"),
        )

    @Test
    fun everyKeyIsSavedAndRestoredAsItself() {
        everyKey.forEach { key ->
            val saved = encodeToSavedState(serializer, key, NavKeysConfiguration)
            assertEquals(key, decodeFromSavedState(serializer, saved, NavKeysConfiguration))
        }
    }
}
