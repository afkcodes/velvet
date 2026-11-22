package codes.afk.velvet.core.common

/** Why an operation failed, in terms a screen can explain to the user (ENGINEERING_STANDARDS.md, "Errors"). */
public sealed interface DomainError {
    /** The source didn't answer in time. */
    public data object Timeout : DomainError

    /** No connection, or the connection broke. */
    public data object Network : DomainError

    /** The source answered with an HTTP error status. */
    public data class Http(val code: Int) : DomainError

    /** The source refused the credentials. */
    public data object Unauthorized : DomainError

    /** The source has nothing for this request. */
    public data object NotFound : DomainError

    /** The answer couldn't be read. */
    public data class Parse(val detail: String) : DomainError
}
