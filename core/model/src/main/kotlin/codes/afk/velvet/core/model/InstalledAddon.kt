package codes.afk.velvet.core.model

/**
 * An add-on the user installed, as it is remembered: where it lives, whether it is their AIOStreams add-on and whether
 * it is switched on.
 */
public data class InstalledAddon(val url: AddonUrl, val isAiostreams: Boolean, val isEnabled: Boolean = true)
