package codes.afk.velvet.core.data.backup

import codes.afk.velvet.core.common.BackupFault
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** What the payload calls itself, so a JSON file of anything else is never taken for a backup. */
internal const val PAYLOAD_FORMAT = "velvet-backup"

/** The payload's version: a backup of a later version is refused, one of this version read leniently. */
internal const val PAYLOAD_VERSION = 1

// Lenient within a version: a field this Velvet does not know is skipped, one it misses takes its default, so a later
// Velvet may add an optional field without a new version. Defaults are written out, so the file says everything.
private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/** [data] as the payload a backup locks: `{"format":"velvet-backup","version":1,"created":…,"data":{…}}`. */
internal fun encodePayload(data: BackupData, created: Instant): ByteArray =
    json
        .encodeToString(PayloadJson.serializer(), PayloadJson(created = created.toString(), data = data.toJson()))
        .encodeToByteArray()

/** What a payload holds, or why it cannot be restored, as [DomainError.Backup]. Nothing is written by reading it. */
internal fun decodePayload(bytes: ByteArray): Outcome<BackupData> {
    val root = parseObject(bytes)
    val fault = if (root == null) BackupFault.Damaged else versionFault(root)
    val data = if (fault == null && root != null) readData(root) else null
    return when {
        fault != null -> failure(fault)
        data == null -> failure(BackupFault.Damaged)
        else -> Outcome.Success(data)
    }
}

private fun parseObject(bytes: ByteArray): JsonObject? =
    try {
        json.parseToJsonElement(bytes.decodeToString()) as? JsonObject
    } catch (_: SerializationException) {
        null
    }

/** A payload of another format is damaged; one of a later version was made by a newer Velvet. */
private fun versionFault(root: JsonObject): BackupFault? {
    val format = (root["format"] as? JsonPrimitive)?.contentOrNull
    val version = (root["version"] as? JsonPrimitive)?.intOrNull
    return when {
        format != PAYLOAD_FORMAT || version == null || version < PAYLOAD_VERSION -> BackupFault.Damaged
        version > PAYLOAD_VERSION -> BackupFault.Newer
        else -> null
    }
}

/** The payload's parts, or null when one does not read: a field of the wrong type, a link that is not one. */
private fun readData(root: JsonObject): BackupData? =
    try {
        val payload = json.decodeFromJsonElement(PayloadJson.serializer(), root)
        Instant.parse(payload.created)
        payload.data.toModel()
    } catch (_: IllegalArgumentException) {
        // kotlinx.serialization's SerializationException is one.
        null
    } catch (_: DateTimeParseException) {
        null
    }

private fun failure(fault: BackupFault) = Outcome.Failure(DomainError.Backup(fault))
