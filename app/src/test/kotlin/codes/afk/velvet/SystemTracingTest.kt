package codes.afk.velvet

import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.common.Tracing
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.common.tracedAsync
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTrace

/**
 * The app's start sends Velvet's sections to the system trace, and only while a trace is recorded. On Android 35, the
 * version every library module's Robolectric tests run on (`config/robolectric`), where the platform has async
 * sections.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = VelvetApplication::class, sdk = [35])
class SystemTracingTest {
    @After
    fun reset() {
        ShadowTrace.setEnabled(true)
        ShadowTrace.reset()
    }

    @Test
    fun `the app's start installs the system tracer`() {
        ApplicationProvider.getApplicationContext<VelvetApplication>()

        assertSame(SystemTracer, Tracing.current)
    }

    @Test
    fun `a section reaches the system trace while one is recorded`() {
        ApplicationProvider.getApplicationContext<VelvetApplication>()

        val open = traced("title.page") { ShadowTrace.getCurrentSections().toList() }
        tracedAsync("title.meta") { assertEquals(1, ShadowTrace.getCurrentAsyncSections().size) }

        assertEquals(listOf("title.page"), open)
        assertTrue(ShadowTrace.getCurrentSections().isEmpty())
        assertTrue(ShadowTrace.getCurrentAsyncSections().isEmpty())
        assertEquals("title.meta", ShadowTrace.getPreviousAsyncSections().single().sectionName)
    }

    @Test
    fun `nothing reaches it, and no label is made, while no trace is recorded`() {
        ApplicationProvider.getApplicationContext<VelvetApplication>()
        ShadowTrace.setEnabled(false)

        traced({ throw AssertionError("a label was made while no trace is recorded") }) {}

        assertTrue(ShadowTrace.getPreviousSections().isEmpty())
    }
}
