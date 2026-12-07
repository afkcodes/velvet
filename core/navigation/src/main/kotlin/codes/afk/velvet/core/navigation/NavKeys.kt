package codes.afk.velvet.core.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

/**
 * How the back stack is saved and restored. Every key is listed here, so saving never depends on reflection (which R8
 * would strip from a release build) and a key that is not listed fails in a test instead of on a user's device.
 */
public val NavKeysConfiguration: SavedStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Setup::class)
            subclass(Home::class)
            subclass(Detail::class)
            subclass(PersonPage::class)
            subclass(Search::class)
            subclass(Library::class)
            subclass(Settings::class)
            subclass(Backup::class)
            subclass(SeeAll::class)
            subclass(AddonPage::class)
            subclass(SubtitleStylePage::class)
            subclass(AppearancePage::class)
            subclass(AddonsPage::class)
            subclass(Player::class)
        }
    }
}
