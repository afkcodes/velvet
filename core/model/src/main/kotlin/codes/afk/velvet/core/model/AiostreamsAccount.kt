package codes.afk.velvet.core.model

/**
 * How to reach the owner's AIOStreams server for its Search API: the server's address and the login of the user whose
 * configuration to use. A secret: [toString] prints nothing, because even the host can identify the owner's network.
 */
public data class AiostreamsAccount(val serverUrl: String, val uuid: String, val password: String) {
    override fun toString(): String = "AiostreamsAccount(redacted)"
}
