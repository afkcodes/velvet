package codes.afk.velvet.core.addons

// The cut of a film a release is, as release names say it. Ranking reads it only to keep the version the viewer would
// have watched when the connection makes it choose another release (see ConnectionOrder.kt).

/** A cut of a film that release names state; a release that names none is the theatrical one. */
internal enum class Edition {
    DirectorsCut,
    Extended,
    Imax,
    Unrated,
}

private val Editions by
    part("editions") {
        listOf(
            Edition.DirectorsCut to word("""Director'?s[ ._-]?Cut""", anyOf("director", ignoringCase = true)),
            Edition.Extended to word("Extended", anyOf("extended", ignoringCase = true)),
            Edition.Imax to word("IMAX", anyOf("imax", ignoringCase = true)),
            Edition.Unrated to word("Unrated", anyOf("unrated", ignoringCase = true)),
        )
    }

/** The cut [text] names; null for the theatrical one, which names none. */
internal fun editionOf(text: String): Edition? =
    Editions.firstOrNull { (_, words) -> words.containsMatchIn(text) }?.first
