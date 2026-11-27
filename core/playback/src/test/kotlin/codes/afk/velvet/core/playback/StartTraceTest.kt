package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.model.StartLead
import codes.afk.velvet.core.model.Subtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A start's steps, from the viewer's tap to the first frame, as the engine follows them and logs them. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class StartTraceTest {
    private var nowMs = 0L
    private val logger = RecordingLogger()
    private val trace = StartTrace(logger) { nowMs }
    private val link = "https://resolver.example/resolve/secret-config/film.mkv"
    private val subtitle = "https://subs.example/en.srt"
    private val lead = StartLead(choosingMs = 100, openingMs = 300, preparingMs = 40)
    private val request =
        PlaybackRequest(link, "Film", subtitles = listOf(Subtitle("en", subtitle, "eng")), lead = lead)

    private fun at(ms: Long) = EventTime(ms, Timeline.EMPTY, 0, null, 0, Timeline.EMPTY, 0, null, 0, 0)

    private val tracks =
        Tracks(
            listOf(
                Tracks.Group(
                    TrackGroup(Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H265).build()),
                    false,
                    intArrayOf(C.FORMAT_HANDLED),
                    booleanArrayOf(true),
                )
            )
        )

    private fun opened(uri: String, ms: Long, route: LinkRoute) =
        trace.opened(LinkOpened(Uri.parse(uri), ms, route, "resolver.example", "cdn.example"))

    /** Prepared at 10 s; the link answered after its redirect at 10.6 s; tracks at 10.8 s; the first frame at 11 s. */
    private fun startedFromTheLink() {
        trace.begin(request, atMs = 10_000)
        opened(link, 500, LinkRoute.Redirected)
        nowMs = 10_600
        trace.read(Uri.parse(link))
        trace.onTracksChanged(at(10_800), tracks)
        trace.onRenderedFirstFrame(at(11_000), Any(), 11_000)
    }

    @Test
    fun `the steps run from the tap to the first frame, each from the one before`() {
        startedFromTheLink()

        assertEquals(
            StartTimeline(
                totalMs = 1_440,
                lead = lead,
                answeredMs = 600,
                answer = LinkAnswer.FromLink(headersMs = 500, route = LinkRoute.Redirected),
                tracksMs = 200,
                frameMs = 200,
            ),
            trace.timeline,
        )
    }

    @Test
    fun `a first byte with no open of the link before it came from storage`() {
        trace.begin(request, atMs = 10_000)
        nowMs = 10_020
        trace.read(Uri.parse(link))
        opened(link, 400, LinkRoute.Direct)
        trace.onTracksChanged(at(10_100), tracks)
        trace.onRenderedFirstFrame(at(10_300), Any(), 10_300)

        assertEquals(LinkAnswer.FromStorage, trace.timeline?.answer)
        assertEquals(20L, trace.timeline?.answeredMs)
    }

    @Test
    fun `side-loaded subtitle files are not the media`() {
        trace.begin(request, atMs = 10_000)
        opened(subtitle, 90, LinkRoute.Direct)
        nowMs = 10_100
        trace.read(Uri.parse(subtitle))
        assertFalse(trace.hasAnswer)

        opened(link, 700, LinkRoute.Remembered)
        nowMs = 10_800
        trace.read(Uri.parse(link))

        assertTrue(trace.hasAnswer)
        trace.onRenderedFirstFrame(at(11_000), Any(), 11_000)
        assertEquals(LinkAnswer.FromLink(700, LinkRoute.Remembered), trace.timeline?.answer)
        assertEquals(800L, trace.timeline?.answeredMs)
    }

    @Test
    fun `a start mended without a lead is timed from prepare`() {
        trace.begin(request.copy(lead = null), atMs = 10_000)
        trace.onRenderedFirstFrame(at(10_900), Any(), 10_900)

        assertEquals(900L, trace.timeline?.totalMs)
        assertNull(trace.timeline?.lead)
        assertNull(trace.timeline?.answeredMs)
    }

    @Test
    fun `the first frame is counted once, and a new start forgets the last`() {
        startedFromTheLink()
        trace.onRenderedFirstFrame(at(20_000), Any(), 20_000)
        assertEquals(1_440L, trace.timeline?.totalMs)

        trace.begin(request, atMs = 30_000)
        assertNull(trace.timeline)
        assertFalse(trace.hasAnswer)
    }

    @Test
    fun `each start is logged in one line, by host alone`() {
        startedFromTheLink()

        val line = logger.lines.single { it.startsWith("Start:") }
        assertEquals(
            "Start: start: 1.4 s · release chosen 0.1 s · player opened 0.3 s · prepare called 0.0 s · link answered " +
                "0.6 s (redirected (resolver.example → cdn.example), headers in 0.5 s) · tracks known 0.2 s · " +
                "first frame 0.2 s",
            line,
        )
        assertFalse(line.contains("secret-config"))
    }

    @Test
    fun `steps seen out of order never count less than nothing`() {
        val timeline =
            startTimelineOf(
                lead = null,
                preparedAtMs = 1_000,
                answeredAtMs = 1_500,
                answer = LinkAnswer.FromStorage,
                tracksAtMs = 1_400,
                frameAtMs = 1_300,
            )

        assertEquals(StartTimeline(300, null, 500, LinkAnswer.FromStorage, 0, 0), timeline)
    }
}
