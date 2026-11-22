package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi

/** How Velvet's audio is described to the system; the player and the capability probe must agree on it. */
@OptIn(UnstableApi::class)
internal object PlaybackAudio {
    val attributes: AudioAttributes =
        AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()
}
