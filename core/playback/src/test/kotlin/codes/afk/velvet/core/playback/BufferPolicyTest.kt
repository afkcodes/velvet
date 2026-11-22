package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.PlayerId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(UnstableApi::class)
class BufferPolicyTest {
    private val mib = 1024L * 1024L

    @Test
    fun `a Fire TV Stick heap gets a third of it as buffer`() {
        assertEquals((64 * mib).toInt(), BufferPolicy.targetBytes(192 * mib))
    }

    @Test
    fun `the buffer never shrinks below 48 MiB`() {
        assertEquals((48 * mib).toInt(), BufferPolicy.targetBytes(64 * mib))
        assertEquals((48 * mib).toInt(), BufferPolicy.targetBytes(0))
    }

    @Test
    fun `the buffer never grows beyond 160 MiB`() {
        assertEquals((160 * mib).toInt(), BufferPolicy.targetBytes(512 * mib))
        assertEquals((160 * mib).toInt(), BufferPolicy.targetBytes(8192 * mib))
    }

    @Test
    fun `playback starts quickly and a rebuffer asks for more, inside the window`() {
        assertEquals(2_000, BufferPolicy.START_BUFFER_MS)
        assertEquals(5_000, BufferPolicy.REBUFFER_MS)
        assertTrue(BufferPolicy.START_BUFFER_MS < BufferPolicy.REBUFFER_MS)
        assertTrue(BufferPolicy.REBUFFER_MS <= BufferPolicy.MIN_BUFFER_MS)
        assertTrue(BufferPolicy.MIN_BUFFER_MS < BufferPolicy.MAX_BUFFER_MS)
    }

    @Test
    fun `no back buffer is kept, so a remux does not spend memory on the past`() {
        assertEquals(0L, BufferPolicy.loadControl(192 * mib).getBackBufferDurationUs(PlayerId.UNSET))
    }
}
