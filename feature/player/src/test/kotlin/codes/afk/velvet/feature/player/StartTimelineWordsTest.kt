package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.StartLead
import codes.afk.velvet.core.playback.LinkAnswer
import codes.afk.velvet.core.playback.LinkRoute
import codes.afk.velvet.core.playback.NetworkDiagnostics
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.StartTimeline
import org.junit.Assert.assertEquals
import org.junit.Test

/** The stats say how the start went, from the viewer's tap to the first frame, step by step. */
class StartTimelineWordsTest {
    private fun network(start: StartTimeline) =
        statsOf(PlaybackDiagnostics(network = NetworkDiagnostics(startupMs = 900, start = start))).section("Network")

    @Test
    fun `a start from the title page says how long from the tap and each step`() {
        val rows =
            network(
                StartTimeline(
                    totalMs = 1_430,
                    lead = StartLead(choosingMs = 120, openingMs = 310, preparingMs = 40),
                    answeredMs = 620,
                    answer = LinkAnswer.FromLink(headersMs = 540, route = LinkRoute.Redirected),
                    tracksMs = 180,
                    frameMs = 160,
                )
            )

        assertEquals("Started in 1.4 s", rows["Startup"])
        assertEquals(
            "release chosen 0.1 s · player opened 0.3 s · prepare called 0.0 s · " +
                "link answered 0.6 s (redirected, headers in 0.5 s) · tracks known 0.2 s · first frame 0.2 s",
            rows["Start"],
        )
    }

    @Test
    fun `the next episode got ready ahead says it came from storage, with no choosing or opening`() {
        val rows =
            network(
                StartTimeline(
                    totalMs = 410,
                    lead = StartLead(choosingMs = 0, openingMs = null, preparingMs = 30),
                    answeredMs = 20,
                    answer = LinkAnswer.FromStorage,
                    tracksMs = 110,
                    frameMs = 260,
                )
            )

        assertEquals("Started in 0.4 s", rows["Startup"])
        assertEquals(
            "release chosen 0.0 s · prepare called 0.0 s · link answered 0.0 s (from storage) · tracks known 0.1 s · " +
                "first frame 0.3 s",
            rows["Start"],
        )
    }

    @Test
    fun `a link that went straight to where it led says so`() {
        val rows =
            network(
                StartTimeline(
                    totalMs = 700,
                    lead = null,
                    answeredMs = 300,
                    answer = LinkAnswer.FromLink(headersMs = 120, route = LinkRoute.Remembered),
                    tracksMs = null,
                    frameMs = 400,
                )
            )

        assertEquals("link answered 0.3 s (where it last led, headers in 0.1 s) · first frame 0.4 s", rows["Start"])
    }
}
