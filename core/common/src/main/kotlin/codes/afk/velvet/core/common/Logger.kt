package codes.afk.velvet.core.common

/**
 * The only way code logs (ENGINEERING_STANDARDS.md, "Errors and logging"). Messages must never carry secrets: log
 * redacted URLs, never manifest URLs, credentials or stream links. The Android implementation arrives with the app.
 */
public interface Logger {
    /** Diagnostic detail for development. */
    public fun debug(tag: String, message: String)

    /** Something went wrong in a way the app recovered from. */
    public fun warn(tag: String, message: String)
}
