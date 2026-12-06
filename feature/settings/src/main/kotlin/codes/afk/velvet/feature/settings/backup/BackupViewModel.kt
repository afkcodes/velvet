package codes.afk.velvet.feature.settings.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.flatMap
import codes.afk.velvet.core.data.BackupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

private data class Session(
    val task: BackupTask = BackupTask.Idle,
    val problem: BackupProblem? = null,
    val restored: Boolean = false,
    val listing: FolderListing? = null,
)

/**
 * The Backup page: the last backup made here, where this device keeps its backups, and making or restoring one. The
 * passphrase is handed straight to the repository, which wipes it; it is never part of the state. Dates are said in the
 * device's zone and language.
 */
@HiltViewModel
internal class BackupViewModel @Inject constructor(private val backups: BackupRepository, private val clock: Clock) :
    ViewModel() {
    private val session = MutableStateFlow(Session())
    private var looking: Job? = null

    val state: StateFlow<BackupUiState> =
        combine(backups.last, flow { emit(backups.place()) }, session) { last, place, session ->
                val zone = ZoneId.systemDefault()
                BackupUiState(
                    last = last?.let { lastBackupLine(it, zone, Locale.getDefault()) },
                    fileName = backupFileName(clock.instant(), zone),
                    task = session.task,
                    problem = session.problem,
                    restored = session.restored,
                    place = place,
                    listing = session.listing,
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), BackupUiState())

    /** Locks a backup with [passphrase] and writes it to the document [target] the viewer chose. */
    fun onSave(target: String, passphrase: CharArray) {
        if (!start(BackupTask.Saving, passphrase)) return
        viewModelScope.launch {
            val outcome = backups.save(target, passphrase)
            finishSaving(if (outcome is Outcome.Failure) BackupProblem.CouldNotSave else null)
        }
    }

    /**
     * Locks a backup with [passphrase] and writes it into Velvet's folder, on a device with no picker, under the name a
     * new backup is offered (numbered when one is already called that).
     */
    fun onSaveInFolder(passphrase: CharArray) {
        if (!start(BackupTask.Saving, passphrase)) return
        viewModelScope.launch {
            val target = backups.newInFolder(backupFileName(clock.instant(), ZoneId.systemDefault()))
            // Saving wipes the passphrase; with nowhere to save to, it is wiped here.
            if (target is Outcome.Failure) passphrase.fill(Char.MIN_VALUE)
            val outcome = target.flatMap { backups.save(it, passphrase) }
            finishSaving(if (outcome is Outcome.Failure) BackupProblem.CouldNotSaveInFolder else null)
        }
    }

    /**
     * Looks for the backups in Velvet's folder, to restore one (a device with no picker); again each time it is asked.
     */
    fun onListFolder() {
        looking?.cancel()
        session.update { it.copy(listing = FolderListing.Looking) }
        looking = viewModelScope.launch {
            val found = backups.inFolder()
            val listing = folderListing(found, ZoneId.systemDefault(), Locale.getDefault())
            session.update { it.copy(listing = listing) }
        }
    }

    /** Puts the backup in the document [source], opened with [passphrase], in place of what is on this device. */
    fun onRestore(source: String, passphrase: CharArray) {
        if (!start(BackupTask.Restoring, passphrase)) return
        viewModelScope.launch {
            val outcome = backups.restore(source, passphrase)
            session.update {
                when (outcome) {
                    is Outcome.Success -> it.copy(task = BackupTask.Idle, restored = true)
                    is Outcome.Failure -> it.copy(task = BackupTask.Idle, problem = outcome.error.restoreProblem())
                }
            }
        }
    }

    /** The device has no app to choose a document with. */
    fun onNoPicker() {
        session.update { it.copy(problem = BackupProblem.NoPicker) }
    }

    fun onProblemShown() {
        session.update { it.copy(problem = null) }
    }

    /** The app has gone home with the restored backup. */
    fun onRestoredShown() {
        session.update { it.copy(restored = false) }
    }

    /** Starts [task] unless one is under way, in which case [passphrase] is wiped and nothing starts. */
    private fun start(task: BackupTask, passphrase: CharArray): Boolean {
        if (session.value.task != BackupTask.Idle) {
            passphrase.fill(Char.MIN_VALUE)
            return false
        }
        session.update { it.copy(task = task, problem = null) }
        return true
    }

    private fun finishSaving(problem: BackupProblem?) {
        session.update { it.copy(task = BackupTask.Idle, problem = problem) }
    }
}
