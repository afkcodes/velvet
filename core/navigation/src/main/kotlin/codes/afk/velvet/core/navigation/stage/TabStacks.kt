package codes.afk.velvet.core.navigation.stage

import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey

/**
 * The phone's navigation state: one back stack per root, and which root is selected (Uta's `Navigator`, ADR 0016).
 *
 * The app with tabs is three roots (Home, Search, Library), each with its own stack; the first run is one root with no
 * tabs (Setup). Both are the same shape. A tab left keeps its stack, and the stage keeps its scroll and its ViewModels.
 *
 * ### The back rule
 * 1. Back pops the selected root's stack.
 * 2. At the root of a tab other than the first, back goes to the first tab, whose stack is left as it was.
 * 3. At the root of the first tab there is nothing to do: [goBack] returns false and the platform leaves the app.
 *
 * What is shown follows the same rule ([visibleRoots]), so the screen and the gesture cannot disagree about where back
 * goes. The stacks and the selection are saved state, owned by the caller, so they survive process death.
 *
 * @param roots in order; the first is where back ends up.
 * @param stacks a stack for each root, each starting at its root.
 * @param selected the index in [roots] of the root on screen.
 */
@Stable
public class TabStacks(
    public val roots: List<NavKey>,
    private val stacks: Map<NavKey, NavBackStack<NavKey>>,
    private val selected: MutableIntState,
) {
    init {
        require(roots.isNotEmpty() && roots.all { stacks[it]?.firstOrNull() == it }) { "Each root needs its stack" }
    }

    /** The selected root. */
    public val current: NavKey
        get() = roots[selected.intValue.coerceIn(roots.indices)]

    /** The page on top of the selected root's stack. */
    public val top: NavKey
        get() = stackOf(current).last()

    /** The live stack that grows out of [root]. */
    public fun stackOf(root: NavKey): NavBackStack<NavKey> = stacks[root] ?: error("No stack for $root")

    /** [root]'s stack as keys at their places: what the decorators and the stage see. */
    public fun placed(root: NavKey): List<Placed> = stackOf(root).mapIndexed { depth, key -> Placed(root, depth, key) }

    /** The roots with pages on screen, in the order they stack: the first, and the selected one over it. */
    public fun visibleRoots(): List<NavKey> {
        val first = roots.first()
        return if (current == first) listOf(first) else listOf(first, current)
    }

    /** A tab chosen: a different one is selected with its stack as it was; the selected one goes back to its root. */
    public fun selectTab(root: NavKey) {
        val index = roots.indexOf(root)
        if (index < 0) return
        if (root != current) {
            selected.intValue = index
            return
        }
        val stack = stackOf(root)
        while (stack.size > 1) stack.removeLastOrNull()
    }

    /**
     * [key] opens over the selected root's page, unless it is already on top (a double tap must not stack it twice).
     */
    public fun push(key: NavKey) {
        val stack = stackOf(current)
        if (stack.last() != key) stack.add(key)
    }

    /** The page on top is replaced by [key]: it arrives as a push. */
    public fun replaceTop(key: NavKey) {
        val stack = stackOf(current)
        if (stack.size > 1) stack.removeLastOrNull()
        push(key)
    }

    /**
     * Back, by the rule above. False when there was nothing to do, and the platform leaves the app. The last entry of a
     * stack is never popped: an empty stage has nothing to show.
     */
    public fun goBack(): Boolean {
        val stack = stackOf(current)
        return when {
            stack.size > 1 -> stack.removeLastOrNull() != null
            current == roots.first() -> false
            else -> {
                selected.intValue = 0
                true
            }
        }
    }
}
