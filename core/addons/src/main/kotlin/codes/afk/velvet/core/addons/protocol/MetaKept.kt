package codes.afk.velvet.core.addons.protocol

import codes.afk.velvet.core.addons.MetaJson
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Cacheable

// An add-on's meta answer is kept as text with only the members MetaDto reads ([MetaJson]): the form it is cached in,
// copied out of the answer with JsonSpans without decoding any of it. MetaReading.kt reads it.

/**
 * A member a kept meta keeps: [key]'s value as it is when it is plain (a string, number, boolean or null, or an array
 * of those), or, with [fields], an array whose objects are kept with only those members.
 */
private class Kept(val key: String, val fields: List<Kept>? = null)

private fun plain(vararg keys: String): List<Kept> = keys.map { Kept(it) }

/**
 * What [MetaDto] reads, and nothing else: whatever more an add-on sends (links to its own address, streams inside its
 * episodes) is left behind, so a cached meta holds nothing the add-on's link or a stream's could be read from. A member
 * MetaDto starts reading is added here, or it is never cached.
 */
private val MetaMembers: List<Kept> =
    plain(
        "id",
        "type",
        "name",
        "poster",
        "background",
        "logo",
        "description",
        "releaseInfo",
        "runtime",
        "released",
        "imdbRating",
        "genres",
        "genre",
        "cast",
        "director",
        "writer",
    ) +
        listOf(
            Kept("links", plain("name", "category")),
            Kept(
                VIDEOS,
                plain(
                    "id",
                    "title",
                    "name",
                    SEASON,
                    EPISODE,
                    NUMBER,
                    "released",
                    "thumbnail",
                    "overview",
                    "description",
                ),
            ),
            Kept("trailers", plain("source", "type")),
            Kept("trailerStreams", plain("ytId")),
        )

/**
 * An add-on's answer to a meta request, [body], as the title's [MetaJson] and the freshness the add-on gave it;
 * [DomainError.NotFound] when it has no meta.
 */
internal fun metaAnswerOf(body: String): Outcome<Cacheable<MetaJson>> {
    val root = JsonSpans.skipSpace(body, 0)
    val isObject = body.getOrNull(root) == '{'
    val meta = if (isObject) JsonSpans.member(body, root, "meta") else null
    return when {
        !isObject -> Outcome.Failure(DomainError.Parse("The meta answer is not an object"))
        meta == null || body[meta.first] == 'n' -> Outcome.Failure(DomainError.NotFound)
        body[meta.first] != '{' -> Outcome.Failure(DomainError.Parse("The meta is not an object"))
        else -> {
            val kept = buildString(meta.last - meta.first + 1) { appendObject(body, meta.first, MetaMembers) }
            Outcome.Success(Cacheable(MetaJson(kept), freshnessIn(body, root)))
        }
    }
}

/** The freshness the add-on put beside the meta in the answer [body] whose `{` is at [root]. */
private fun freshnessIn(body: String, root: Int) =
    freshness(
        seconds(body, root, "cacheMaxAge"),
        seconds(body, root, "staleRevalidate"),
        seconds(body, root, "staleError"),
    )

private fun seconds(body: String, root: Int, key: String): Long? =
    JsonSpans.member(body, root, key)?.let { body.substring(it).toLongOrNull() }

/** Appends the object whose `{` is at [start] in [json] with only its [members]. */
private fun StringBuilder.appendObject(json: String, start: Int, members: List<Kept>) {
    append('{')
    var first = true
    JsonSpans.forEachMember(json, start) { keyStart, keyEnd, valueStart, valueEnd ->
        val kept = members.firstOrNull { JsonSpans.isText(json, keyStart, keyEnd, it.key) }
        if (kept != null && kept.takes(json, valueStart)) {
            if (!first) append(',')
            first = false
            append('"').append(kept.key).append("\":")
            if (kept.fields == null) append(json, valueStart, valueEnd)
            else appendObjects(json, valueStart, kept.fields)
        }
        true
    }
    append('}')
}

/** Appends the array whose `[` is at [start] with only its objects, each with only its [members]. */
private fun StringBuilder.appendObjects(json: String, start: Int, members: List<Kept>) {
    append('[')
    var first = true
    JsonSpans.forEachElement(json, start) { elementStart, _ ->
        if (json[elementStart] == '{') {
            if (!first) append(',')
            first = false
            appendObject(json, elementStart, members)
        }
        true
    }
    append(']')
}

/** Whether this member keeps the value at [start]: a plain one, or for [Kept.fields] an array. */
private fun Kept.takes(json: String, start: Int): Boolean =
    when {
        fields != null -> json[start] == '['
        json[start] == '{' -> false
        json[start] == '[' -> holdsOnlyPlainValues(json, start)
        else -> true
    }

private fun holdsOnlyPlainValues(json: String, start: Int): Boolean {
    var plain = true
    JsonSpans.forEachElement(json, start) { elementStart, _ ->
        plain = json[elementStart] != '{' && json[elementStart] != '['
        plain
    }
    return plain
}
