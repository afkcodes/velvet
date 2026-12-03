package codes.afk.velvet.core.model

private const val HEADER_PREFIX = "Bearer "
private const val MIN_PART_LENGTH = 4
private val Token = Regex("""[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""")
private val ApiKey = Regex("""[0-9a-fA-F]{32}""")

/**
 * The viewer's own TMDB "API Read Access Token", which opens TMDB's data (ADR 0019). A secret, kept as an add-on's link
 * is: [toString] prints nothing, and the token itself is available only through the explicit [reveal].
 *
 * TMDB gives an account two things: a short "API key", which it takes only in a request's URL, and this longer token,
 * which it takes in a header. Velvet never puts a secret in a URL, so it takes the token and not the key.
 */
public class TmdbToken private constructor(private val value: String) {
    /** The token as TMDB's `Authorization` header carries it, without the word before it. */
    public fun reveal(): String = value

    override fun equals(other: Any?): Boolean = other is TmdbToken && other.value == value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = "TmdbToken(redacted)"

    public companion object {
        /** Reads a pasted token, with or without `Bearer ` before it. Null when [raw] does not look like one. */
        public fun parse(raw: String): TmdbToken? {
            val text = raw.trim().removePrefix(HEADER_PREFIX).trim()
            val whole = Token.matches(text) && text.split('.').all { it.length >= MIN_PART_LENGTH }
            return if (whole) TmdbToken(text) else null
        }

        /** Whether [raw] looks like TMDB's short API key, the other thing on the page the token is copied from. */
        public fun isApiKey(raw: String): Boolean = ApiKey.matches(raw.trim())
    }
}
