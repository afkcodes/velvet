package codes.afk.velvet.core.playback

/** A chapter of a Matroska file as Velvet shows it: where it starts, in nanoseconds, and its name, when it has one. */
internal data class MatroskaChapter(val startNs: Long, val title: String?)

/**
 * Reads a Matroska file's Chapters element from the events its EBML reader sends while it passes through it, and
 * chooses what the viewer sees: the default edition (EditionFlagDefault), else the first; in it each chapter atom that
 * is neither hidden nor disabled, in the order the file lists them, with the name in [viewerLanguage] (a three-letter
 * code), else its first. Sub-chapters (an atom inside an atom) are passed over: one level is enough for a seek bar.
 *
 * A file that breaks the rules (a chapter with no start, an element outside the atom it belongs in) loses only what is
 * broken: the reader never throws, so a damaged chapter list never stops a film from playing.
 */
internal class MatroskaChapterReader(private val viewerLanguage: String?) {
    private class Display {
        var text: String? = null
        val languages = mutableListOf<String>()
        val tags = mutableListOf<String>()

        /** The display's languages: its BCP 47 tags, which overrule the older codes when there are any; else "eng". */
        fun languageCodes(): List<String?> =
            tags.ifEmpty { languages }.ifEmpty { listOf(DEFAULT_LANGUAGE) }.map(LanguageCodes::normalize)
    }

    private class Atom {
        var startNs: Long? = null
        var hidden = false
        var enabled = true
        val displays = mutableListOf<Display>()
    }

    private class Edition {
        var isDefault = false
        val atoms = mutableListOf<Atom>()
    }

    private val editions = mutableListOf<Edition>()
    private var edition: Edition? = null
    private var atom: Atom? = null
    private var display: Display? = null

    /** How deep in chapter atoms the reader is: 1 in a chapter, more in its sub-chapters. */
    private var depth = 0

    fun start(id: Int) {
        when (id) {
            CHAPTERS -> reset()
            EDITION_ENTRY -> edition = Edition()
            CHAPTER_ATOM -> if (++depth == 1) atom = Atom()
            CHAPTER_DISPLAY -> if (depth == 1) display = Display()
        }
    }

    /** Ends element [id]. The end of the Chapters element returns the chapters chosen; anything else returns null. */
    fun end(id: Int): List<MatroskaChapter>? {
        when (id) {
            CHAPTERS -> return chosen()
            EDITION_ENTRY -> {
                edition?.let(editions::add)
                edition = null
            }
            CHAPTER_ATOM -> endAtom()
            CHAPTER_DISPLAY -> {
                display?.let { atom?.displays?.add(it) }
                display = null
            }
        }
        return null
    }

    fun integer(id: Int, value: Long) {
        val atom = atom?.takeIf { depth == 1 }
        when (id) {
            EDITION_FLAG_DEFAULT -> if (depth == 0) edition?.isDefault = value == 1L
            CHAPTER_TIME_START -> atom?.startNs = value
            CHAPTER_FLAG_HIDDEN -> atom?.hidden = value == 1L
            CHAPTER_FLAG_ENABLED -> atom?.enabled = value != 0L
        }
    }

    fun string(id: Int, value: String) {
        val display = display?.takeIf { depth == 1 } ?: return
        when (id) {
            CHAP_STRING -> display.text = value
            CHAP_LANGUAGE -> display.languages += value
            CHAP_LANGUAGE_BCP47 -> display.tags += value
        }
    }

    private fun endAtom() {
        if (depth == 1) {
            atom?.let { edition?.atoms?.add(it) }
            atom = null
        }
        depth = (depth - 1).coerceAtLeast(0)
    }

    private fun reset() {
        editions.clear()
        edition = null
        atom = null
        display = null
        depth = 0
    }

    private fun chosen(): List<MatroskaChapter> {
        val shown = editions.firstOrNull { it.isDefault } ?: editions.firstOrNull() ?: return emptyList()
        return shown.atoms
            .filter { it.enabled && !it.hidden }
            .mapNotNull { atom ->
                val start = atom.startNs ?: return@mapNotNull null
                val display =
                    atom.displays.firstOrNull { viewerLanguage != null && viewerLanguage in it.languageCodes() }
                        ?: atom.displays.firstOrNull()
                MatroskaChapter(start, display?.text?.trim()?.takeIf { it.isNotEmpty() })
            }
    }

    companion object {
        // The Matroska elements of a chapter list (the Matroska specification, "Chapters").
        const val CHAPTERS = 0x1043A770
        const val EDITION_ENTRY = 0x45B9
        const val EDITION_FLAG_DEFAULT = 0x45DB
        const val CHAPTER_ATOM = 0xB6
        const val CHAPTER_UID = 0x73C4
        const val CHAPTER_TIME_START = 0x91
        const val CHAPTER_TIME_END = 0x92
        const val CHAPTER_FLAG_HIDDEN = 0x98
        const val CHAPTER_FLAG_ENABLED = 0x4598
        const val CHAPTER_TRACK = 0x8F
        const val CHAPTER_TRACK_UID = 0x89
        const val CHAPTER_DISPLAY = 0x80
        const val CHAP_STRING = 0x85
        const val CHAP_LANGUAGE = 0x437C
        const val CHAP_LANGUAGE_BCP47 = 0x437E

        /** What a display's language is when it names none (the specification's default). */
        private const val DEFAULT_LANGUAGE = "eng"

        private val MASTERS = setOf(CHAPTERS, EDITION_ENTRY, CHAPTER_ATOM, CHAPTER_TRACK, CHAPTER_DISPLAY)

        /** The unsigned integers of a chapter list, which Media3's extractor does not all know. */
        val INTEGERS =
            setOf(
                EDITION_FLAG_DEFAULT,
                CHAPTER_UID,
                CHAPTER_TIME_START,
                CHAPTER_TIME_END,
                CHAPTER_FLAG_HIDDEN,
                CHAPTER_FLAG_ENABLED,
                CHAPTER_TRACK_UID,
            )

        /** The strings of a chapter list. */
        val STRINGS = setOf(CHAP_STRING, CHAP_LANGUAGE, CHAP_LANGUAGE_BCP47)

        /** Whether [id] is an element of a chapter list: the reader's, never Media3's own chapter reading. */
        fun reads(id: Int): Boolean = id in MASTERS || id in INTEGERS || id in STRINGS
    }
}
