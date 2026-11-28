package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.model.ReleaseIdentity
import java.security.MessageDigest

/**
 * The keys the storage buffer files a file's media under, set on the media item (Media3's custom cache key) and so on
 * every request the player makes for it.
 *
 * A release that names its file and its size is filed by its identity ([ReleaseIdentity]: add-on, file name, size and
 * info hash), so a recovered link reads what the expired one downloaded. Anything else is filed by its link without the
 * query, which carries the tokens that change. Both are hashed: the cache's index is a file on the device, and neither
 * a link nor a file name belongs in it. Adaptive streams (HLS, DASH) and ClearKey media get no key: they are never
 * stored.
 */
@OptIn(UnstableApi::class)
internal object StorageKeys {
    private const val PREFIX = "velvet."
    private const val RELEASE = "${PREFIX}release."
    private const val LINK = "${PREFIX}link."
    private const val HEX_DIGITS = "0123456789abcdef"
    private const val NIBBLE_BITS = 4
    private const val LOW_NIBBLE = 0x0F
    private const val BYTE_MASK = 0xFF

    /** The key [request]'s media is stored under; null when it is not stored. */
    fun of(request: PlaybackRequest): String? {
        val uri = request.url.toUri()
        val file = Util.inferContentTypeForUriAndMimeType(uri, null) == C.CONTENT_TYPE_OTHER
        if (request.clearKey != null || !file) return null
        val release = request.release?.takeIf { it.fileName != null && it.sizeBytes != null }
        return if (release != null) {
            RELEASE + hash(listOf(release.addon, release.fileName, release.sizeBytes, release.infoHash))
        } else {
            LINK + hash(listOf(uri.buildUpon().clearQuery().fragment(null).build().toString()))
        }
    }

    /** Whether a request with [key] reads through the storage buffer: only media keyed here does. */
    fun isStored(key: String?): Boolean = key?.startsWith(PREFIX) == true

    private fun hash(parts: List<Any?>): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(parts.joinToString("\n").toByteArray(Charsets.UTF_8))
        return buildString {
            for (byte in digest) {
                val code = byte.toInt() and BYTE_MASK
                append(HEX_DIGITS[code ushr NIBBLE_BITS]).append(HEX_DIGITS[code and LOW_NIBBLE])
            }
        }
    }
}
