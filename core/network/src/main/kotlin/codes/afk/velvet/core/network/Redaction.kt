package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.redactedHost
import okhttp3.HttpUrl

/**
 * The only part of [url] that may appear in a log line or an error message: its host, as [redactedHost] says it. Add-on
 * URLs carry the user's configuration in the path and sometimes credentials in the query, so everything else is
 * dropped, and a Tailscale host is `tailnet`.
 */
public fun redact(url: HttpUrl): String = redactedHost(url.host)
