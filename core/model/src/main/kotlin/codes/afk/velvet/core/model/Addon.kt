package codes.afk.velvet.core.model

/**
 * An add-on the user has installed: where it lives and what it declared. [isAiostreams] marks the user's AIOStreams
 * add-on, whose streams come first and are the only ones allowed to be raw torrents; the app decides it when the user
 * adds the add-on, because a manifest cannot be trusted to name itself. A switched-off add-on stays installed but is
 * not asked for anything ([isEnabled]).
 */
public data class Addon(
    val url: AddonUrl,
    val manifest: AddonManifest,
    val isAiostreams: Boolean = false,
    val isEnabled: Boolean = true,
)
