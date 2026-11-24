package codes.afk.velvet.feature.settings.backup

import androidx.compose.runtime.Stable

/**
 * Everything the user can do on the Backup page, as the screen calls it. The route implements it with the ViewModel,
 * the system's document picker and the app's navigation; a test implements it by recording.
 */
@Stable
internal interface BackupActions {
    /**
     * Asks the viewer where to save a backup offered as [name] (the system's picker); [onChosen] gets the document they
     * chose, and is not called when they chose none.
     */
    fun onChooseTarget(name: String, onChosen: (String) -> Unit)

    /** Asks the viewer which backup to restore (the system's picker); [onChosen] gets it, if they chose one. */
    fun onChooseSource(onChosen: (String) -> Unit)

    /** Locks a backup with [passphrase] and saves it to [target]. The passphrase is wiped once used. */
    fun onSave(target: String, passphrase: CharArray)

    /** Restores the backup [source] with [passphrase]. The passphrase is wiped once used. */
    fun onRestore(source: String, passphrase: CharArray)

    /** The screen has told the viewer about the problem. */
    fun onProblemShown()

    /** A restore is done: home, with what it brought. */
    fun onRestored()

    fun onBack()
}
