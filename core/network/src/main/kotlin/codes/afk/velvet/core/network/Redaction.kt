package codes.afk.velvet.core.network

import okhttp3.HttpUrl

private const val TAILNET = "tailnet"
private const val TAILSCALE_DOMAIN = ".ts.net"
private const val CGNAT_FIRST_OCTET = 100
private val CGNAT_SECOND_OCTET = 64..127
private const val IPV4_OCTETS = 4

/**
 * The only part of [url] that may appear in a log line or an error message: its host. Add-on URLs carry the user's
 * configuration in the path and sometimes credentials in the query, so everything else is dropped. A Tailscale host
 * (`*.ts.net`, or an address in 100.64.0.0/10) identifies the owner's network, so it is replaced by `tailnet`.
 */
public fun redact(url: HttpUrl): String = if (url.host.isTailscale()) TAILNET else url.host

private fun String.isTailscale(): Boolean = endsWith(TAILSCALE_DOMAIN) || isCgnatAddress()

private fun String.isCgnatAddress(): Boolean {
    val octets = split('.').map { it.toIntOrNull() }
    return octets.size == IPV4_OCTETS && octets[0] == CGNAT_FIRST_OCTET && octets[1] in CGNAT_SECOND_OCTET
}
