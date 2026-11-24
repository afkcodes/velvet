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

    /** The link isn't an add-on: it isn't a manifest URL, or what it points at isn't a manifest. */
    public data object NotAnAddon : DomainError

    /** The device's own storage (the database or the encrypted stores) could not be read or written. */
    public data object Storage : DomainError

    /** A backup file could not be opened; [fault] says why, in the terms its one sentence needs. */
    public data class Backup(val fault: BackupFault) : DomainError
}

/** Why a backup file could not be opened (ADR 0017). */
public enum class BackupFault {
    /** The file is not a Velvet backup at all. */
    NotABackup,

    /** It is one, but it was cut short or changed since it was made. */
    Damaged,

    /** The passphrase does not open it. */
    WrongPassphrase,

    /** A newer Velvet made it, in a format this one does not know yet. */
    Newer,
}
