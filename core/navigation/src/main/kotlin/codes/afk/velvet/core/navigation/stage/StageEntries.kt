package codes.afk.velvet.core.navigation.stage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator

/**
 * What the [PageStage] is given.
 *
 * @param visible what is stacked: the first root's pages, with the selected root's over them. The last is the page.
 * @param tops every root's top page.
 * @param roots the roots, in order.
 */
@Immutable
public class StageEntries
internal constructor(
    internal val visible: List<NavEntry<Placed>>,
    internal val tops: List<NavEntry<Placed>>,
    internal val roots: List<NavKey>,
)

/**
 * The entries for what is on screen, with every stack's state kept.
 *
 * Saved state (a list's scroll, a field's text) and ViewModels are kept by a decorator for as long as the entry is in
 * the stack that decorator was given. If the decorators only saw the visible stacks, a tab would lose both the moment
 * it was left, so every stack is decorated all the time and only the visible ones are handed to the stage. Each entry's
 * content key is its [Placed.contentKey], so the same key on two stacks is two pages.
 */
@Composable
public fun rememberStageEntries(
    stacks: TabStacks,
    entryProvider: (NavKey) -> NavEntry<NavKey>,
): StageEntries {
    val latest = rememberUpdatedState(entryProvider)
    val decorated =
        stacks.roots.associateWith { root ->
            key(root) {
                val provider = remember {
                    { placed: Placed ->
                        val inner = latest.value(placed.key)
                        NavEntry(
                            placed,
                            contentKey = placed.contentKey,
                            metadata = inner.metadata + (PLACE_KEY to placed),
                        ) {
                            inner.Content()
                        }
                    }
                }
                rememberDecoratedNavEntries(
                    backStack = stacks.placed(root),
                    entryDecorators =
                        listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                    entryProvider = provider,
                )
            }
        }
    return StageEntries(
        visible = stacks.visibleRoots().flatMap { decorated[it].orEmpty() },
        tops = decorated.values.mapNotNull { it.lastOrNull() },
        roots = stacks.roots,
    )
}
