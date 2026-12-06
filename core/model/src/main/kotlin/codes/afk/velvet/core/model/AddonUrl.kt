package codes.afk.velvet.core.model

import java.net.URI
import java.net.URISyntaxException

private const val MANIFEST_SUFFIX = "/manifest.json"
private const val STREMIO_SCHEME = "stremio://"

private const val MASK = "\u2022"
private const val MASK_LENGTH = 9
private const val TAILSCALE_DOMAIN = ".ts.net"

/** An address, a name with one label, or a Tailscale name: showing any part of it would name the owner's network. */
private fun String.revealsNetwork(): Boolean =
    !contains('.') || contains(':') || endsWith(TAILSCALE_DOMAIN) || all { it.isDigit() || it == '.' }

private const val LAST_CONTROL = 0x20
private const val DELETE = 0x7F
private const val ILLEGAL_IN_URI = "\"<>^`{|}\\"

private fun Char.isIllegalInUri(): Boolean = this.code <= LAST_CONTROL || this.code == DELETE || this in ILLEGAL_IN_URI

/**
 * Percent-encodes what a browser would encode and `java.net.URI` rejects: spaces, controls and `"<>^`{|}\`. Torrentio
 * puts `|` between the options in the path. An existing `%XX` is left alone, so a link is never encoded twice.
 */
private fun String.encodeIllegalUriChars(): String = buildString {
    for (char in this@encodeIllegalUriChars) {
        if (char.isIllegalInUri()) append("%%%02X".format(char.code)) else append(char)
    }
}

private fun parseUri(url: String): URI? =
    try {
        URI(url.encodeIllegalUriChars())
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

    /** Its [AddonKey], worked out the first time it is asked for. */
    internal val key: AddonKey by lazy { AddonKey.digestOf(base) }

    /**
     * The only form of the link a screen may show: the scheme, the host's first label, bullets and `/manifest.json`
     * (`https://aio.•••••••••/manifest.json`). The bullets are always the same number, so the length of the secret is
     * not given away, and a host that identifies the owner's network (an address, a Tailscale name, one label) shows no
     * label at all.
     */
    public fun masked(): String {
        val scheme = base.substringBefore("://")
        val label = host.substringBefore('.').takeIf { it.isNotEmpty() && !host.revealsNetwork() }
        return "$scheme://${label?.let { "$it." }.orEmpty()}${MASK.repeat(MASK_LENGTH)}$MANIFEST_SUFFIX"
    }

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
