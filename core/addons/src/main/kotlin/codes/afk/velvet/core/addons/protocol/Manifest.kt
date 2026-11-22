package codes.afk.velvet.core.addons.protocol

import codes.afk.velvet.core.model.AddonBehaviorHints
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogExtra
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.ResourceSupport
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer

@Serializable
internal data class ManifestDto(
    val id: String,
    val name: String? = null,
    val version: String = "",
    val description: String? = null,
    val logo: String? = null,
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList(),
    val resources: List<@Serializable(with = ResourceShapeSerializer::class) ResourceDto> = emptyList(),
    val catalogs: List<CatalogDto> = emptyList(),
    val behaviorHints: ManifestHintsDto? = null,
)

/** A resource written as an object; [types] and [idPrefixes] are present only when it overrides the manifest's. */
@Serializable
internal data class ResourceDto(
    val name: String,
    val types: List<String>? = null,
    val idPrefixes: List<String>? = null,
)

@Serializable
internal data class CatalogDto(
    val type: String,
    val id: String,
    val name: String? = null,
    val extra: List<ExtraDto> = emptyList(),
)

@Serializable
internal data class ExtraDto(
    val name: String,
    val isRequired: Boolean = false,
    val options: List<String> = emptyList(),
)

@Serializable
internal data class ManifestHintsDto(val configurable: Boolean = false, val configurationRequired: Boolean = false)

/** The protocol lets a resource be a plain string (`"stream"`) or an object; this reads both as the object shape. */
internal object ResourceShapeSerializer : JsonTransformingSerializer<ResourceDto>(ResourceDto.serializer()) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        if (element is JsonPrimitive) JsonObject(mapOf("name" to element)) else element
}

internal fun ManifestDto.toModel(): AddonManifest {
    val manifestTypes = types.map(::ContentType)
    return AddonManifest(
        id = id,
        name = name ?: id,
        version = version,
        description = description,
        logo = logo,
        types = manifestTypes,
        resources = resources.mapNotNull { it.toModel(manifestTypes, idPrefixes) },
        catalogs = catalogs.map { it.toModel() },
        behaviorHints =
            AddonBehaviorHints(
                configurable = behaviorHints?.configurable ?: false,
                configurationRequired = behaviorHints?.configurationRequired ?: false,
            ),
    )
}

/** Resolves the resource against the manifest's defaults; null for resources Velvet doesn't use. */
private fun ResourceDto.toModel(manifestTypes: List<ContentType>, manifestPrefixes: List<String>): ResourceSupport? {
    val kind = resourceKind(name) ?: return null
    return ResourceSupport(
        kind = kind,
        types = types?.map(::ContentType) ?: manifestTypes,
        idPrefixes = idPrefixes ?: manifestPrefixes,
    )
}

private fun resourceKind(name: String): ResourceKind? =
    when (name) {
        "catalog" -> ResourceKind.Catalog
        "meta" -> ResourceKind.Meta
        "stream" -> ResourceKind.Stream
        "subtitles" -> ResourceKind.Subtitles
        else -> null
    }

private fun CatalogDto.toModel(): CatalogDefinition =
    CatalogDefinition(
        type = ContentType(type),
        id = id,
        name = name ?: id,
        extras = extra.map { CatalogExtra(it.name, it.isRequired, it.options) },
    )
