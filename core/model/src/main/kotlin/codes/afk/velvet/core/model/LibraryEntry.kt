package codes.afk.velvet.core.model

import java.time.Instant

/** A title the user saved to their library, with everything a poster card needs and when it was saved. */
public data class LibraryEntry(val title: MetaPreview, val savedAt: Instant)
