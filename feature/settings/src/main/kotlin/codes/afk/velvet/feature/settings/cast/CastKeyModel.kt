package codes.afk.velvet.feature.settings.cast

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.TmdbKeyAnswer
import codes.afk.velvet.core.data.TmdbKeyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The "Cast and crew" row: whether there is a TMDB token, whether one is being checked, and why the last one entered
 * was not taken. The token itself is a secret and is never here.
 */
@Immutable
internal data class CastKeyUi(
    val hasKey: Boolean = false,
    val checking: Boolean = false,
    val problem: TmdbKeyAnswer? = null,
)

/** What the viewer can do with their TMDB token (Settings > Cast and crew). */
internal interface CastKeyActions {
    /** Check the token [entered] with TMDB, and store it when TMDB takes it. */
    fun onSaveCastKey(entered: String)

    /** Forget the token and what TMDB answered: no cast is shown any more. */
    fun onForgetCastKey()

    /** What was said of the last token entered no longer matters: the viewer closed the sheet. */
    fun onCastKeyProblemShown()
}

/** Takes the viewer's TMDB token to the repository and says what became of it. */
internal class CastKeyModel(private val keys: TmdbKeyRepository, private val scope: CoroutineScope) : CastKeyActions {
    private val entry = MutableStateFlow(CastKeyUi())

    val state: Flow<CastKeyUi> = combine(keys.hasKey, entry) { hasKey, entry -> entry.copy(hasKey = hasKey) }

    override fun onSaveCastKey(entered: String) {
        if (entry.value.checking) return
        entry.value = CastKeyUi(checking = true)
        scope.launch {
            val answer = keys.set(entered)
            entry.value = CastKeyUi(problem = answer.takeIf { it != TmdbKeyAnswer.Saved })
        }
    }

    override fun onForgetCastKey() {
        scope.launch {
            val forgotten = keys.forget()
            entry.value = CastKeyUi(problem = TmdbKeyAnswer.NotStored.takeIf { forgotten is Outcome.Failure })
        }
    }

    override fun onCastKeyProblemShown() = entry.update { it.copy(problem = null) }
}
