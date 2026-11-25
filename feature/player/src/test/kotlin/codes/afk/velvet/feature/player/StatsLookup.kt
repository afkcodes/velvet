package codes.afk.velvet.feature.player

/**
 * The rows of the section named [name], by label, as they read (the no-break spaces and word joiners that hold a part
 * together read as nothing more than spaces); empty when there is no such section.
 */
internal fun List<StatSection>.section(name: String): Map<String, String> = firstOrNull {
    it.name == name
}
    ?.rows
    ?.associate { it.label to it.value.asRead() }
    .orEmpty()

private fun String.asRead(): String = replace('\u00A0', ' ').replace("\u2060", "")
