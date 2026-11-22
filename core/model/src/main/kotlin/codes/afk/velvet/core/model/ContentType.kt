package codes.afk.velvet.core.model

/**
 * What kind of title something is, as the add-on protocol names it. The set is open: add-ons may declare their own
 * types, so this wraps the protocol string instead of enumerating it.
 */
@JvmInline
public value class ContentType(public val value: String) {
    public companion object {
        public val Movie: ContentType = ContentType("movie")
        public val Series: ContentType = ContentType("series")
    }
}
