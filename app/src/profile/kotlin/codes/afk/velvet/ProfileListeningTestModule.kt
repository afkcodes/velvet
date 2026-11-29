package codes.afk.velvet

import android.content.Context
import codes.afk.velvet.feature.player.SoundListeningTest
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/**
 * The profile build's listening test: the player's audio panel offers a switch that hands decoded 5.1 and 7.1 to the
 * system as they are, so the owner can hear whether the device's own downmix (a Dolby device's) renders them better
 * than Velvet's mix. Only this build type's source set binds it, so a release has neither the switch nor its words.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ProfileListeningTestModule {
    @Provides
    fun soundListeningTest(@ApplicationContext context: Context): SoundListeningTest =
        object : SoundListeningTest {
            override val name = context.getString(R.string.listening_test_name)
            override val line = context.getString(R.string.listening_test_line)
        }
}
