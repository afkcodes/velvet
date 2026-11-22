package codes.afk.velvet.core.database

import codes.afk.velvet.core.model.AddonBehaviorHints
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogExtra
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.ResourceSupport
import kotlinx.serialization.Serializable

// The stored form of a manifest (see Payloads.kt for why the cache has its own types).

@Serializable
internal data class ManifestPayload(
    val id: String,
    val name: String,
    val version: String,
    val description: String? = null,
    val logo: String? = null,
    val types: List<String> = emptyList(),
    val resources: List<ResourcePayload> = emptyList(),
    val catalogs: List<CatalogPayload> = emptyList(),
    val configurable: Boolean = false,
    val configurationRequired: Boolean = false,
)

@Serializable
internal data class ResourcePayload(
    val kind: String,
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList(),
)

@Serializable
internal data class CatalogPayload(
    val type: String,
    val id: String,
    val name: String,
    val extras: List<ExtraPayload> = emptyList(),
)

@Serializable
internal data class ExtraPayload(
    val name: String,
    val isRequired: Boolean = false,
    val options: List<String> = emptyList(),
)

internal fun AddonManifest.toPayload() =
    ManifestPayload(
        id = id,
        name = name,
        version = version,
        description = description,
        logo = logo,
        types = types.map { it.value },
        resources = resources.map { ResourcePayload(it.kind.name, it.types.map(ContentType::value), it.idPrefixes) },
        catalogs = catalogs.map { it.toPayload() },
        configurable = behaviorHints.configurable,
        configurationRequired = behaviorHints.configurationRequired,
    )

private fun CatalogDefinition.toPayload() =
    CatalogPayload(type.value, id, name, extras.map { ExtraPayload(it.name, it.isRequired, it.options) })

internal fun ManifestPayload.toModel() =
    AddonManifest(
        id = id,
        name = name,
        version = version,
        description = description,
        logo = logo,
        types = types.map(::ContentType),
        // A resource kind this build doesn't know (written by a newer one) is dropped.
        resources = resources.mapNotNull { it.toModel() },
        catalogs = catalogs.map { it.toModel() },
        behaviorHints = AddonBehaviorHints(configurable, configurationRequired),
    )

private fun ResourcePayload.toModel(): ResourceSupport? =
    ResourceKind.entries
        .firstOrNull { it.name == kind }
        ?.let { ResourceSupport(it, types.map(::ContentType), idPrefixes) }

private fun CatalogPayload.toModel() =
    CatalogDefinition(ContentType(type), id, name, extras.map { CatalogExtra(it.name, it.isRequired, it.options) })
