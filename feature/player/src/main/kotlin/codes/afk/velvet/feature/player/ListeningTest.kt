package codes.afk.velvet.feature.player

import androidx.compose.runtime.Immutable
import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * A listening test the audio panel offers on the profile build only: `app/src/profile` binds one, a release binds none,
 * so a release shows nothing and never sets it. A switch named [name], saying what it does in [line], that hands
 * decoded 5.1 and 7.1 to the system as they are (`PlaybackAdjustments.handMultichannelToSystem`), so the owner can hear
 * whether the device's own downmix renders them better than Velvet's mix. A measuring aid, removed once the rule is
 * set.
 */
public interface SoundListeningTest {
    public val name: String
    public val line: String
}

/** The listening test the panel offers, if the build binds one. */
@Module
@InstallIn(SingletonComponent::class)
internal interface ListeningTestModule {
    @BindsOptionalOf fun soundListeningTest(): SoundListeningTest
}

/**
 * The listening test as the Audio panel shows it: its words, and whether it is on. Never kept: each player starts off.
 */
@Immutable internal data class ListeningTestUi(val name: String, val line: String, val on: Boolean = false)
