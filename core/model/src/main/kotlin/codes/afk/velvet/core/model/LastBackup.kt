package codes.afk.velvet.core.model

import java.time.Instant

/**
 * The last backup made on this device: [at] when, [name] the file's name as the viewer's files show it (empty when the
 * place it was saved to does not say) and how many [addons] it holds. Never where it is or what is in it: a backup
 * holds the add-ons' links, which are secrets.
 */
public data class LastBackup(val at: Instant, val name: String, val addons: Int)
