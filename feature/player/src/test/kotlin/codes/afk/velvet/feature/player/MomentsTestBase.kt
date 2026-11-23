package codes.afk.velvet.feature.player

import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.ReleaseOrigin
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.searchResult
import codes.afk.velvet.core.testing.stream
import kotlinx.coroutines.ExperimentalCoroutinesApi

/** What the moment tests share: a release chosen from RealDebrid, and the add-on the other releases come from. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher
internal abstract class MomentsTestBase : PlayerViewModelTestBase() {
    val streamsAddon = addon("AIOStreams")

    val realDebrid = ReleaseOrigin("AIOStreams", searchResult().copy(service = "realdebrid"))
    val dune4k = "https://cdn.example.net/secret/dune.2160p.mkv"

    fun chooseWithOrigin(videoId: String = "tt1", url: String = dune4k, bingeGroup: String? = null) {
        holder.set(
            ChosenStream(
                videoId = videoId,
                title = "Dune",
                stream = stream("Dune 2160p DV Atmos", url = url, bingeGroup = bingeGroup),
                subtitles = emptyList(),
                preferredAudioLanguages = listOf("eng"),
                preferredSubtitleLanguages = listOf("eng"),
                origin = realDebrid,
            )
        )
    }
}
