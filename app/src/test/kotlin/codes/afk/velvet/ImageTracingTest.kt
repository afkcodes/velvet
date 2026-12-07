package codes.afk.velvet

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.common.Tracer
import codes.afk.velvet.core.common.Tracing
import coil3.EventListener
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The image loader's requests in a trace: nothing while none is recorded, and every section closed however it ends. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ImageTracingTest {
    private val before = Tracing.current
    private val events = mutableListOf<String>()
    private val request = ImageRequest.Builder(ApplicationProvider.getApplicationContext()).data("art").build()

    private fun record(enabled: Boolean) =
        Tracing.install(
            object : Tracer {
                override val isEnabled = enabled

                override fun beginSection(label: String) = Unit

                override fun endSection() = Unit

                override fun beginAsyncSection(label: String, cookie: Int) {
                    events += "begin $label"
                }

                override fun endAsyncSection(label: String, cookie: Int) {
                    events += "end $label"
                }
            }
        )

    @After fun restore() = Tracing.install(before)

    @Test
    fun `a request made while no trace is recorded gets no listener`() {
        record(enabled = false)

        assertSame(EventListener.NONE, ImageTracing.create(request))
    }

    @Test
    fun `a request that fails mid-fetch closes the fetch and itself`() {
        record(enabled = true)
        val listener = ImageTracing.create(request)

        listener.onStart(request)
        listener.fetchStart(request, { null }, coil3.request.Options(ApplicationProvider.getApplicationContext()))
        listener.onError(request, ErrorResult(null, request, IllegalStateException("no picture")))

        assertEquals(
            listOf("begin image.request", "begin image.fetch", "end image.fetch", "end image.request"),
            events,
        )
    }
}
