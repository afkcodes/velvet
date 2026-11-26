package codes.afk.velvet.core.playback

import android.util.Base64
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import codes.afk.velvet.core.model.ClearKeyInfo

/**
 * ClearKey DRM: the add-on sends `behaviorHints.clearKey` with a hex-encoded key id and key; the player needs them as a
 * W3C ClearKey license in JSON, with base64url-encoded values.
 *
 * The provider reads the current request's [ClearKeyInfo] from [scope] (set by the controller before each media item)
 * and returns a session manager that answers the license request locally, with no network call.
 */
@OptIn(UnstableApi::class)
internal class ClearKeyDrmProvider : DrmSessionManagerProvider {
    @Volatile var scope: ClearKeyInfo? = null

    override fun get(mediaItem: androidx.media3.common.MediaItem): DrmSessionManager {
        // Called where the media is created, on the thread that set it: keys it can't read give no DRM (the player then
        // fails on the encrypted samples, as any unplayable release does) rather than a crash there.
        val license = scope?.let(::licenseOrNull) ?: return DrmSessionManager.DRM_UNSUPPORTED
        return DefaultDrmSessionManager.Builder()
            .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
            .build(LocalMediaDrmCallback(license))
    }

    private fun licenseOrNull(info: ClearKeyInfo): ByteArray? =
        try {
            ClearKeyDrm.licenseJson(info)
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
}

/** Hex-to-base64url conversion and W3C ClearKey license JSON generation. */
internal object ClearKeyDrm {
    private const val BITS_PER_NIBBLE = 4

    /** The W3C ClearKey license JSON that ExoPlayer's ClearKey DRM handler expects. */
    fun licenseJson(info: ClearKeyInfo): ByteArray {
        val kid = hexToBase64Url(info.keyId)
        val k = hexToBase64Url(info.key)
        return """{"keys":[{"kty":"oct","kid":"$kid","k":"$k"}],"type":"temporary"}""".toByteArray()
    }

    /** Hex string to base64url (no padding), as the W3C ClearKey spec requires. */
    fun hexToBase64Url(hex: String): String {
        val bytes = hexToBytes(hex)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun hexToBytes(hex: String): ByteArray {
        check(hex.length % 2 == 0) { "Hex string must have an even number of characters" }
        return ByteArray(hex.length / 2) { i ->
            val high = hex[i * 2].digitToInt(16)
            val low = hex[i * 2 + 1].digitToInt(16)
            ((high shl BITS_PER_NIBBLE) or low).toByte()
        }
    }
}
