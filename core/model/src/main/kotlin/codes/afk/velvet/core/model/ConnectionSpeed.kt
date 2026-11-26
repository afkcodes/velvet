package codes.afk.velvet.core.model

import java.time.Instant

/** The kind of network the device reaches the internet over, as the system reports it. */
public enum class Transport {
    Wifi,
    Cellular,
    Wired,
}

/**
 * The download speed this device usually sustains over [transport] while a video plays, in [bitsPerSecond]: learned
 * from what the player downloads (a moving average of ten-second samples), never from a speed test.
 */
public data class ConnectionSpeed(val transport: Transport, val bitsPerSecond: Long)

/**
 * How many [connections] at once fetched a host's media fastest when Velvet last measured it, and when ([measuredAt]):
 * where a server caps each connection, several at once are faster (parallel downloading).
 */
public data class HostConnections(val connections: Int, val measuredAt: Instant)
