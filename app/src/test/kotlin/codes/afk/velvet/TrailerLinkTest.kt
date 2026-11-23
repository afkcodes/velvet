package codes.afk.velvet

import android.app.Application
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A trailer opens on YouTube's own address, with the id as its one parameter. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TrailerLinkTest {
    @Test
    fun `a trailer is a view of YouTube's watch page for its id`() {
        val intent = trailerIntent("dQw4w9WgXcQ")

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", intent.data.toString())
    }

    @Test
    fun `whatever the id holds stays inside the one parameter`() {
        val uri = checkNotNull(trailerIntent("a&b=c/../x").data)

        assertEquals("www.youtube.com", uri.host)
        assertEquals("/watch", uri.path)
        assertEquals("a&b=c/../x", uri.getQueryParameter("v"))
    }
}
