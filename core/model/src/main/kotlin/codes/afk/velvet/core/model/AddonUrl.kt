package codes.afk.velvet.core.model

import java.net.URI
import java.net.URISyntaxException

private const val MANIFEST_SUFFIX = "/manifest.json"
private const val STREMIO_SCHEME = "stremio://"

private fun parseUri(url: String): URI? =
    try {
        URI(url)
    } catch (_: URISyntaxException) {
        null
    }

/**
 * The address of an add-on, taken from its manifest URL. Everything before `/manifest.json` usually embeds the user's
 * configuration and credentials, so this type is a secret: [toString] prints nothing (a host can identify the owner's
 * network), and the full address is available only through the explicit [reveal]. [host] is for the UI to show.
 */
public class AddonUrl private constructor(private val base: String, public val host: String) {
    /** The base URL (no trailing slash, no query) that resource paths such as `/stream/movie/tt1.json` follow. */
    public fun reveal(): String = base

    override fun equals(other: Any?): Boolean = other is AddonUrl && other.base == base

    override fun hashCode(): Int = base.hashCode()

    override fun toString(): String = "AddonUrl(redacted)"

    public companion object {
        /**
         * Reads a manifest URL, accepting the `stremio://` form that add-on pages hand out. Returns null when [raw] is
         * not an http(s) URL with a host that ends in `/manifest.json`.
         */
        public fun parse(raw: String): AddonUrl? {
            val uri = parseUri(raw.trim().replaceFirst(STREMIO_SCHEME, "https://")) ?: return null
            val host = uri.host
            val path = uri.rawPath.orEmpty()
            val valid = uri.scheme in setOf("http", "https") && path.endsWith(MANIFEST_SUFFIX)
            return if (valid && !host.isNullOrEmpty()) {
                AddonUrl("${uri.scheme}://${uri.rawAuthority}${path.removeSuffix(MANIFEST_SUFFIX)}", host)
            } else {
                null
            }
        }
    }
}
