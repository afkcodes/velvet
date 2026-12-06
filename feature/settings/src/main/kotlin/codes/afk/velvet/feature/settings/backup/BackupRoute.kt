package codes.afk.velvet.feature.settings.backup

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.feature.settings.backup.ui.phone.BackupPhoneScreen
import codes.afk.velvet.feature.settings.backup.ui.tv.BackupTvScreen

/**
 * The Backup page on the phone, opened from Settings. With [restoreAtOnce] (from Setup's "Restore from a backup") it
 * goes straight to choosing the file to restore.
 */
@Composable
public fun BackupPhoneRoute(
    navigation: BackupNavigation,
    modifier: Modifier = Modifier,
    restoreAtOnce: Boolean = false,
) {
    BackupHost(navigation, modifier) { state, actions, screenModifier ->
        BackupPhoneScreen(state, actions, screenModifier, restoreAtOnce)
    }
}

/**
 * The Backup page on TV, opened from Settings' About and from Setup's "Restore from a backup" ([restoreAtOnce], which
 * goes straight to choosing the backup). Most TVs have no document picker: there it keeps backups in Velvet's folder.
 */
@Composable
public fun BackupTvRoute(navigation: BackupNavigation, modifier: Modifier = Modifier, restoreAtOnce: Boolean = false) {
    BackupHost(navigation, modifier) { state, actions, screenModifier ->
        BackupTvScreen(state, actions, screenModifier, restoreAtOnce)
    }
}

/**
 * Reads the ViewModel's state and gives [screen] the page's actions: the ViewModel's, the system's picker and the app's
 * navigation. The ViewModel is internal, so the public routes above hand it over as a default argument of this.
 */
@Composable
internal fun BackupHost(
    navigation: BackupNavigation,
    modifier: Modifier = Modifier,
    viewModel: BackupViewModel = hiltViewModel(),
    screen: @Composable (BackupUiState, BackupActions, Modifier) -> Unit,
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val pickers = rememberDocumentPickers(viewModel::onNoPicker)
    val actions =
        remember(viewModel, navigation, pickers) {
            object : BackupActions {
                override fun onChooseTarget(name: String, onChosen: (String) -> Unit) =
                    pickers.chooseTarget(name, onChosen)

                override fun onChooseSource(onChosen: (String) -> Unit) = pickers.chooseSource(onChosen)

                override fun onSave(target: String, passphrase: CharArray) = viewModel.onSave(target, passphrase)

                override fun onSaveInFolder(passphrase: CharArray) = viewModel.onSaveInFolder(passphrase)

                override fun onListFolder() = viewModel.onListFolder()

                override fun onRestore(source: String, passphrase: CharArray) = viewModel.onRestore(source, passphrase)

                override fun onProblemShown() = viewModel.onProblemShown()

                override fun onRestored() {
                    viewModel.onRestoredShown()
                    navigation.onRestored()
                }

                override fun onBack() = navigation.onBack()
            }
        }
    screen(state, actions, modifier)
}

/**
 * A backup is any file to the picker: `.velvet` is no type it knows, and Drive or USB may relabel it anyway. The data
 * layer asks whether the device has a picker for these same types (`DocumentPicker`).
 */
private val CreateBackup = ActivityResultContracts.CreateDocument("application/octet-stream")
private val OpenBackup = ActivityResultContracts.OpenDocument()
private val AnyType = arrayOf("*/*")

/**
 * The system's document picker, to create the file a backup goes to and to choose one to restore: Velvet needs no
 * storage permission, only the grant the picker gives for that one document. A choice answers the callback that asked
 * for it; a device with no picker is told to [onNoPicker].
 */
@Composable
private fun rememberDocumentPickers(onNoPicker: () -> Unit): DocumentPickers {
    val answer = remember { PickerAnswer() }
    val target = rememberLauncherForActivityResult(CreateBackup, answer::chosen)
    val source = rememberLauncherForActivityResult(OpenBackup, answer::chosen)
    val noPicker = rememberUpdatedState(onNoPicker)
    return remember(target, source, answer) { DocumentPickers(target, source, answer) { noPicker.value() } }
}

private class DocumentPickers(
    private val target: ActivityResultLauncher<String>,
    private val source: ActivityResultLauncher<Array<String>>,
    private val answer: PickerAnswer,
    private val onNoPicker: () -> Unit,
) {
    fun chooseTarget(name: String, onChosen: (String) -> Unit) = launch(onChosen) { target.launch(name) }

    fun chooseSource(onChosen: (String) -> Unit) = launch(onChosen) { source.launch(AnyType) }

    private fun launch(onChosen: (String) -> Unit, open: () -> Unit) {
        answer.waiting = onChosen
        try {
            open()
        } catch (_: ActivityNotFoundException) {
            answer.waiting = null
            onNoPicker()
        }
    }
}

/** Who asked for the choice the picker is showing. A choice made once the page is gone answers no one. */
private class PickerAnswer {
    var waiting: ((String) -> Unit)? = null

    fun chosen(document: Uri?) {
        val asked = waiting
        waiting = null
        if (document != null) asked?.invoke(document.toString())
    }
}
