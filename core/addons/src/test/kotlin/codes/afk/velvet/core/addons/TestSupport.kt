package codes.afk.velvet.core.addons

import codes.afk.velvet.core.addons.protocol.ManifestDto
import codes.afk.velvet.core.addons.protocol.toModel
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonBehaviorHints
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.ResourceSupport
import codes.afk.velvet.core.network.velvetJson

/** The text of a recorded or hand-written response in `src/test/resources/fixtures`. */
fun fixture(name: String): String =
    checkNotNull(object {}.javaClass.getResource("/fixtures/$name")) { "Missing fixture $name" }.readText()

fun manifestFrom(fixtureName: String): AddonManifest =
    velvetJson.decodeFromString(ManifestDto.serializer(), fixture(fixtureName)).toModel()

fun addonUrl(host: String = "addon.example.net", path: String = "stremio/fake-uuid/ZmFrZQ"): AddonUrl =
    checkNotNull(AddonUrl.parse("https://$host/$path/manifest.json"))

fun addon(manifest: AddonManifest, url: AddonUrl = addonUrl(), isAiostreams: Boolean = false) =
    Addon(url, manifest, isAiostreams)

/** An add-on that serves [kind] for [types] and [idPrefixes]; empty prefixes mean any id. */
fun addon(
    id: String,
    kind: ResourceKind = ResourceKind.Stream,
    types: List<ContentType> = listOf(ContentType.Movie, ContentType.Series),
    idPrefixes: List<String> = listOf("tt"),
    isAiostreams: Boolean = false,
): Addon =
    Addon(
        url = addonUrl(host = "$id.example.net"),
        manifest =
            AddonManifest(
                id = id,
                name = id,
                version = "1.0.0",
                description = null,
                logo = null,
                types = types,
                resources = listOf(ResourceSupport(kind, types, idPrefixes)),
                catalogs = emptyList(),
                behaviorHints = AddonBehaviorHints(configurable = false, configurationRequired = false),
            ),
        isAiostreams = isAiostreams,
    )

/** Keeps every line so tests can assert on what was logged. */
class RecordingLogger : Logger {
    val lines = mutableListOf<String>()

    override fun debug(tag: String, message: String) {
        lines += "D/$tag: $message"
    }

    override fun warn(tag: String, message: String) {
        lines += "W/$tag: $message"
    }
}
