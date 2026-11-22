package codes.afk.velvet.core.model

/** An add-on the user installed, as it is remembered: where it lives and whether it is their AIOStreams add-on. */
public data class InstalledAddon(val url: AddonUrl, val isAiostreams: Boolean)
