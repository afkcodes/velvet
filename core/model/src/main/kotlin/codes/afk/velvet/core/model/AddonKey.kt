package codes.afk.velvet.core.model

import java.security.MessageDigest

private const val HEX_DIGITS = "0123456789abcdef"
private const val LOW_NIBBLE_MASK = 0x0F
private const val NIBBLE_BITS = 4

/**
 * A stable, non-reversible name for an add-on, derived from its URL. Cached data and logs refer to add-ons by this key,
 * never by the URL, which is a secret. The same URL always gives the same key, so cached rows survive a restart and a
 * reorder.
 */
@JvmInline
public value class AddonKey(public val value: String) {
    public companion object {
        /**
         * The key of [url]: the SHA-256 of the revealed URL, in lowercase hex. Worked out once for each [AddonUrl]:
         * every release a list shows is named by its add-on's key.
         */
        public fun of(url: AddonUrl): AddonKey = url.key

        /** The SHA-256 of a [revealed] URL, in lowercase hex. */
        internal fun digestOf(revealed: String): AddonKey {
            val digest = MessageDigest.getInstance("SHA-256").digest(revealed.toByteArray(Charsets.UTF_8))
            val hex = buildString {
                for (byte in digest) {
                    val code = byte.toInt() and 0xFF
                    append(HEX_DIGITS[code ushr NIBBLE_BITS]).append(HEX_DIGITS[code and LOW_NIBBLE_MASK])
                }
            }
            return AddonKey(hex)
        }
    }
}

/** The key of this add-on's URL. */
public val Addon.key: AddonKey
    get() = AddonKey.of(url)
