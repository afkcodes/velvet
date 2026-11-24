package codes.afk.velvet.core.testing

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.BackupRepository
import codes.afk.velvet.core.model.LastBackup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A [BackupRepository] that answers what the test sets and records what it was asked: the document and the passphrase
 * as it was given. Like the real one, it wipes the passphrase it was handed.
 */
public class FakeBackupRepository(initial: LastBackup? = null) : BackupRepository {
    private val state = MutableStateFlow(initial)

    override val last: Flow<LastBackup?> = state

    /** What [save] answers; a success also becomes [last]. */
    public var saveOutcome: Outcome<LastBackup> =
        Outcome.Success(LastBackup(FixedClock.DEFAULT_START, "velvet-backup-2026-11-22.velvet", addons = 2))

    /** What [restore] answers. */
    public var restoreOutcome: Outcome<Unit> = Outcome.Success(Unit)

    /** While set, [save] and [restore] wait for it: the test sees what shows while they work. */
    public var pause: CompletableDeferred<Unit>? = null

    /** Every [save], as the document and the passphrase. */
    public val saves: MutableList<Pair<String, String>> = mutableListOf()

    /** Every [restore], as the document and the passphrase. */
    public val restores: MutableList<Pair<String, String>> = mutableListOf()

    override suspend fun save(target: String, passphrase: CharArray): Outcome<LastBackup> {
        saves += target to passphrase.concatToString()
        passphrase.fill(Char.MIN_VALUE)
        pause?.await()
        val outcome = saveOutcome
        if (outcome is Outcome.Success) state.value = outcome.value
        return outcome
    }

    override suspend fun restore(source: String, passphrase: CharArray): Outcome<Unit> {
        restores += source to passphrase.concatToString()
        passphrase.fill(Char.MIN_VALUE)
        pause?.await()
        return restoreOutcome
    }
}
