package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.ReleaseAvailability
import codes.afk.velvet.core.model.Stream

// How add-ons say in a stream's text whether a debrid service already holds its file. Each lays it out its own way
// (Torrentio "[TB+]" and "[TB download]", Comet "[TB⚡]" and "[TB⬇️]", StremThru "⚡️ [TB]", MediaFusion "🧲 TRB ⏳",
// AIOStreams "[TB⚡]", "(Instant TB)", "⚡Ready (TB)" or "🎫"), but all with one vocabulary: a service, by its code or
// its
// name, and signs beside it. These rules read the vocabulary, not each add-on's layout, and only where it can't be part
// of a release's name: a service's code in a tag or right before an emoji sign, as "TB" is also terabytes, "DL" ends
// "WEB-DL" and "EN" is English; a word only beside a service, as "Instant Family" is a film; and an emoji alone only in
// the stream's name, which add-ons fill with their own label, never the release's name.

/** A service as add-ons write it: any of [codes] in a tag, any of [names] as words; [id] is the Search API's name. */
private class Service(val id: String, val codes: List<String>, val names: List<String>)

private val Services =
    listOf(
        Service("realdebrid", listOf("RD"), listOf("Real-Debrid", "RealDebrid", "Real Debrid")),
        Service("alldebrid", listOf("AD"), listOf("AllDebrid", "All-Debrid", "All Debrid")),
        Service("premiumize", listOf("PM"), listOf("Premiumize")),
        Service("torbox", listOf("TB", "TRB"), listOf("TorBox")),
        Service("debridlink", listOf("DL"), listOf("Debrid-Link", "DebridLink", "Debrid Link")),
        Service("easydebrid", listOf("ED"), listOf("EasyDebrid")),
        Service("offcloud", listOf("OC"), listOf("Offcloud")),
        Service("pikpak", listOf("PKP"), listOf("PikPak")),
        Service("easynews", listOf("EN"), listOf("Easynews")),
        Service("putio", listOf("P.IO"), listOf("put.io")),
        Service("seedr", listOf("SDR"), listOf("Seedr")),
        Service("debrider", listOf("DR"), listOf("Debrider")),
    )

/** Services that stream every file they list, so none of theirs waits for a download: Easynews, a Usenet service. */
private val StreamsEveryFile = setOf("easynews")

/**
 * Whether a release through [service] (as the Search API names it) may be one the service must download before it
 * plays: true for every debrid service, and for any service these rules don't know.
 */
internal fun mayFetchFirst(service: String): Boolean = service !in StreamsEveryFile

/**
 * What an emoji sign says: true when the service holds the file, false when it must fetch it first. Written as an emoji
 * or as text alike (the variation selectors are dropped first). Not ☁️: AIOStreams writes it for a file in the viewer's
 * own library, other add-ons for one that isn't ready; nor 🚀, which AIOStreams writes for 1080p.
 */
private val EmojiSigns = mapOf("⚡" to true, "🎫" to true, "⏳" to false, "⬇" to false, "🎟" to false, "❌" to false)

/** Emoji signs that say it alone anywhere in a stream's name, with no service beside them. Not ❌, used for more. */
private val LoneSigns = EmojiSigns - "❌"

/** What a word sign says, in any case; a word counts only beside a service, as release names use these words too. */
private val WordSigns =
    mapOf(
        "instant" to true,
        "cached" to true,
        "ready" to true,
        "download" to false,
        "uncached" to false,
        "not cached" to false,
        "not ready" to false,
    )

/** "+", what Torrentio writes for ready, says it only right by a code in a tag: "Easynews+" is an add-on's name. */
private const val PLUS = "+"

internal val Signs = EmojiSigns + WordSigns + (PLUS to true)

/** Characters that only shape how a sign looks (emoji or text style, joiners, zero-width spaces), dropped first. */
private val Shaping by
    part("shaping") {
        Regex("""[\uFE0E\uFE0F\u200B\u200D]""").screenedBy(anyOf("\uFE0E", "\uFE0F", "\u200B", "\u200D"))
    }

private const val NOT_IN_WORD_BEFORE = """(?<![\p{L}\p{N}])"""
private const val NOT_IN_WORD_AFTER = """(?![\p{L}\p{N}])"""

/**
 * [signs] as alternatives, longest first ("not ready" before "ready"), a word only as a whole word. Words side by side
 * in that order share one pair of bounds, `(?<!…)(?:not cached|not ready|…)(?!…)`: the same alternatives tried in the
 * same order as when each word has its own (the bounds don't depend on which word stands between them), with a fraction
 * of the character sets for the platform to build when it compiles a pattern; each is a set of every letter and digit,
 * closed over case where the pattern ignores it.
 */
internal fun alternatives(signs: Collection<String>): String {
    val sorted = signs.sortedByDescending { it.length }
    val groups = mutableListOf<MutableList<String>>()
    for (sign in sorted) {
        val isWord = sign.first().isLetter()
        val last = groups.lastOrNull()
        if (isWord && last != null && last.first().first().isLetter()) last += sign else groups += mutableListOf(sign)
    }
    return groups.joinToString("|") { group ->
        val escaped = group.joinToString("|", transform = Regex::escape)
        if (group.first().first().isLetter()) "$NOT_IN_WORD_BEFORE(?:$escaped)$NOT_IN_WORD_AFTER" else escaped
    }
}

private val AnySign = alternatives(Signs.keys)
private val SignBesideName = alternatives(Signs.keys - PLUS)

/**
 * The most signs add-ons write side by side ("⚡Ready ", "❌ Not Ready " are two), with room to spare. A run is read up
 * to this many: an unbounded run made a pattern start over at every sign of a long run of them, trying and dropping all
 * the rest each time, which grew with the square of the run (and overflowed the JVM's stack).
 */
private const val SIGNS_SIDE_BY_SIDE = 6

/** Signs written after a service's name, each after a space or none, up to [SIGNS_SIDE_BY_SIDE] of them. */
private fun trailing(signs: String) = "(?: ?(?:$signs)){0,$SIGNS_SIDE_BY_SIDE}"

/** Signs side by side ("⚡Ready ", "❌ Not Ready "), up to [SIGNS_SIDE_BY_SIDE] of them. */
private fun run(signs: String) = "(?i:(?:(?:$signs) ?){0,$SIGNS_SIDE_BY_SIDE})"

private val SignPattern by
    part("signPattern") {
        Regex(AnySign, RegexOption.IGNORE_CASE)
            .screenedBy(
                // Every sign holds one of these ("tant" of "instant", as "st" may be written as one ligature).
                anyOf(
                    *(EmojiSigns.keys + PLUS).toTypedArray(),
                    "tant",
                    "cached",
                    "ready",
                    "download",
                    ignoringCase = true,
                ),
                firstsOf(Signs.keys),
                firstLettersOf(Signs.keys),
            )
    }
private val Codes = Services.flatMap { it.codes }.joinToString("|") { Regex.escape(it) }
private val Names = Services.flatMap { it.names }.joinToString("|") { Regex.escape(it) }

/**
 * A service's code in a tag, with the signs written in it or just before it: `[TB+]`, `[TB download]`, `[TB⚡]`, `[ED
 * ⚡]`, `[TB☁⚡]` (☁ marks the viewer's library), `(Instant TB)`, `⚡Ready (TB)`, `⚡ [TB]`; or none: `[TB]`, `(TB)`.
 */
private val CodeTag by
    part("codeTag") {
        Regex("""${run(AnySign)}[\[(]${run(AnySign)}($Codes) ?☁? ?${run(AnySign)}[\])]""")
            .screenedBy(anyOf("[", "("), firstsOf(Signs.keys) + '['.code + '('.code, firstLettersOf(Signs.keys))
    }

/** A service's code outside a tag, right before an emoji sign and after no number (1.2 TB is a size): "TRB ⚡". */
private val SignedCode by
    part("signedCode") {
        Regex("""(?<!\p{N} ?)$NOT_IN_WORD_BEFORE($Codes) ?(?:${alternatives(EmojiSigns.keys)})""")
            .screenedBy(anyOf(*EmojiSigns.keys.toTypedArray()))
    }

/** A service's name, with the signs written just before or after it: "TorBox ⚡", "⚡ Real-Debrid", "TorBox". */
private val NameWord by
    part("nameWord") {
        Regex(
                "${run(SignBesideName)}$NOT_IN_WORD_BEFORE($Names)$NOT_IN_WORD_AFTER${trailing(SignBesideName)}",
                RegexOption.IGNORE_CASE,
            )
            .screenedBy(
                // Every name holds one of these (Offcloud's "cloud", as "ff" may be written as one ligature).
                anyOf(
                    "debrid",
                    "premiumize",
                    "torbox",
                    "cloud",
                    "pikpak",
                    "easynews",
                    "put.io",
                    "seedr",
                    ignoringCase = true,
                ),
                firstsOf(Signs.keys - PLUS),
                firstLettersOf(Signs.keys - PLUS) + firstLettersOf(Services.flatMap { it.names }),
            )
    }

/**
 * What [stream]'s text says of whether a service holds its file, and which service; unknown parts are null. In turn:
 * 1. a service written with signs beside it, in the name, then in the description (see [CodeTag], [SignedCode] and
 *    [NameWord]);
 * 2. else emoji signs alone in the name ([LoneSigns]): AIOStreams' Tamtaro layout writes ⚡ or ⏳ after the height and
 *    its minimalistic one a ticket, with no service;
 * 3. else a service's code alone in a tag in the name ("[TB]", "(TB)"): not ready, as add-ons that sign the ready
 *    releases leave the others bare (StremThru's "⚡️ [TB]" and "[TB]", Jackettio's "[TB+]" and "[TB]", AIOStreams'
 *    "(Instant TB)" and "(TB)"). In the description, where a release's name may carry "[EN]", a bare tag says nothing.
 *
 * The service is the one written with the signs, else the first written in the name, then in the description.
 *
 * A sign in the name settles it, so the description, the longer text, is read only when the name has none.
 */
internal fun cacheSaidBy(stream: Stream): ReleaseAvailability {
    val name = Shaping.replace(stream.name.orEmpty(), "")
    val inName = mentionsIn(name, bareTags = true)
    return signedIn(inName)
        ?: run {
            val mentions = inName + mentionsIn(Shaping.replace(stream.description.orEmpty(), ""))
            signedIn(mentions)
                ?: ReleaseAvailability(
                    cached = signsSay(name, LoneSigns) ?: false.takeIf { mentions.any { it.bareTag } },
                    service = mentions.firstOrNull()?.availability?.service,
                )
        }
}

/** What the first of [mentions] written with signs says; null when none is. */
private fun signedIn(mentions: List<Mention>): ReleaseAvailability? =
    mentions.firstOrNull { it.availability.cached != null }?.availability

/** A service written in a stream's text [at] an index, what the signs beside it say, and whether it was a bare tag. */
private class Mention(val at: Int, val availability: ReleaseAvailability, val bareTag: Boolean = false)

/**
 * The services [text] names, in the order written; a bare tag only when [bareTags]. Each match's signs are read from
 * all of it: a service's code or name is never a sign.
 */
private fun mentionsIn(text: String, bareTags: Boolean = false): List<Mention> {
    val mentions = ArrayList<Mention>()
    for (match in CodeTag.findAll(text)) {
        val cached = signsSay(match.value)
        val availability = ReleaseAvailability(cached, serviceCoded(match.group))
        if (cached != null || bareTags) mentions += Mention(match.start, availability, bareTag = cached == null)
    }
    for (match in SignedCode.findAll(text)) {
        mentions += Mention(match.start, ReleaseAvailability(signsSay(match.value), serviceCoded(match.group)))
    }
    for (match in NameWord.findAll(text)) {
        mentions += Mention(match.start, ReleaseAvailability(signsSay(match.value), serviceNamed(match.group)))
    }
    // A stable sort: of mentions at one place, a tag stays before a signed code, and that before a name.
    mentions.sortBy { it.at }
    return mentions
}

private fun serviceCoded(code: String): String = Services.first { code in it.codes }.id

private fun serviceNamed(name: String): String =
    Services.first { service -> service.names.any { it.equals(name, ignoreCase = true) } }.id

/** What the signs in [text] say together (any of [signs]); null when none is there or they disagree. */
private fun signsSay(text: String, signs: Map<String, Boolean> = Signs): Boolean? {
    var said: Boolean? = null
    for (match in SignPattern.findAll(text)) {
        val sign = signs[match.value.lowercase()] ?: continue
        if (said != null && said != sign) return null
        said = sign
    }
    return said
}
