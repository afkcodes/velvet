package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.ContentType

private const val ASCII_LIMIT = 0x80
private const val UNRESERVED = "-._~"

internal fun manifestUrl(addon: AddonUrl): String = "${addon.reveal()}/manifest.json"

internal fun catalogUrl(addon: AddonUrl, type: ContentType, catalogId: String, extras: Map<String, String>): String =
    resourceUrl(addon, "catalog", type, catalogId, extras)

internal fun metaUrl(addon: AddonUrl, type: ContentType, id: String): String =
    resourceUrl(addon, "meta", type, id, emptyMap())

/** [videoId] is a movie id (`tt1160419`) or an episode id (`tt0903747:1:1`). */
internal fun streamUrl(addon: AddonUrl, type: ContentType, videoId: String): String =
    resourceUrl(addon, "stream", type, videoId, emptyMap())

internal fun subtitlesUrl(addon: AddonUrl, type: ContentType, videoId: String, extras: Map<String, String>): String =
    resourceUrl(addon, "subtitles", type, videoId, extras)

/** `{base}/{resource}/{type}/{id}[/{extras}].json`, the shape every add-on resource shares. */
private fun resourceUrl(
    addon: AddonUrl,
    resource: String,
    type: ContentType,
    id: String,
    extras: Map<String, String>,
): String {
    val extraSegment = if (extras.isEmpty()) "" else "/" + extras.entries.joinToString("&") { it.encoded() }
    // Ids keep their colons (episode ids are `tt0903747:1:1`); everything else reserved is escaped.
    return "${addon.reveal()}/$resource/${percentEncode(type.value)}/${percentEncode(id, keep = ":")}$extraSegment.json"
}

private fun Map.Entry<String, String>.encoded() = "${percentEncode(key)}=${percentEncode(value)}"

/**
 * Percent-encodes [value] as UTF-8, leaving ASCII letters, digits, `-._~` and the characters in [keep]. A space is
 * `%20`, never `+`: in a URL path a plus is a literal plus.
 */
internal fun percentEncode(value: String, keep: String = ""): String = buildString {
    for (byte in value.toByteArray(Charsets.UTF_8)) {
        val code = byte.toInt() and 0xFF
        if (isSafe(code, keep)) append(code.toChar()) else append("%%%02X".format(code))
    }
}

private fun isSafe(code: Int, keep: String): Boolean {
    val char = code.toChar()
    return code < ASCII_LIMIT && (char.isLetterOrDigit() || char in UNRESERVED || char in keep)
}
