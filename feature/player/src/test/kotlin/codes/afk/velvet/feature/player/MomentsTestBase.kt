package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.searchResult
import codes.afk.velvet.core.testing.stream
import kotlinx.coroutines.ExperimentalCoroutinesApi

/** What the moment tests share: a release chosen from RealDebrid, and the add-on the other releases come from. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher
internal abstract class MomentsTestBase : PlayerViewModelTestBase() {
    val streamsAddon = addon("AIOStreams")

    val dune4k = "https://cdn.example.net/secret/dune.2160p.mkv"

    fun chooseWithOrigin(videoId: String = "tt1", url: String = dune4k, bingeGroup: String? = null) {
        val stream = stream("Dune 2160p DV Atmos", url = url, bingeGroup = bingeGroup)
        val details =
            searchResult().copy(service = "realdebrid", visualTags = listOf("DV"), audioTags = listOf("Atmos"))
        holder.set(
            ChosenStream(
                videoId = videoId,
                title = "Dune",
                stream = stream,
                subtitles = emptyList(),
                preferredAudioLanguages = listOf("eng"),
                preferredSubtitleLanguages = listOf("eng"),
                release = releaseOf(streamsAddon, 0, stream, details),
            )
        )
    }
}
