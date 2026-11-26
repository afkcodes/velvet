package codes.afk.velvet.core.common

private const val TAILNET = "tailnet"
private const val TAILSCALE_DOMAIN = ".ts.net"
private const val CGNAT_FIRST_OCTET = 100
private val CGNAT_SECOND_OCTET = 64..127
private const val IPV4_OCTETS = 4

/**
 * [host] as a log line or an error message may say it: a Tailscale host (`*.ts.net`, or an address in 100.64.0.0/10)
 * identifies the owner's network, so it is `tailnet`; any other host is itself. Only ever a host, never a link: a
 * link's path and query carry configuration, credentials and tokens. The one rule for every module.
 */
public fun redactedHost(host: String): String = if (host.isTailscale()) TAILNET else host

private fun String.isTailscale(): Boolean = endsWith(TAILSCALE_DOMAIN) || isCgnatAddress()

private fun String.isCgnatAddress(): Boolean {
    val octets = split('.').map { it.toIntOrNull() }
    return octets.size == IPV4_OCTETS && octets[0] == CGNAT_FIRST_OCTET && octets[1] in CGNAT_SECOND_OCTET
}
