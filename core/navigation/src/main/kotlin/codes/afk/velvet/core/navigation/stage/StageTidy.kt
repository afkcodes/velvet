package codes.afk.velvet.core.navigation.stage

import androidx.navigation3.runtime.NavEntry

/**
 * Everything has come to rest: what has left goes, what has gone under is put away, and what back would need next is
 * made, when nothing is moving to stand still for it.
 */
internal suspend fun StageState.tidy() {
    val latest = entries ?: return
    val pageTop = top ?: return
    stack
        .filter { it.fadingOut }
        .forEach { page ->
            page.fadingOut = false
            stack = listOf(page) + stack.filter { it !== page }
        }
    val under = latest.visible.getOrNull(latest.visible.lastIndex - 1)
    val wanted = buildSet {
        add(pageTop.key)
        under?.let { add(it.place.contentKey) }
        latest.tops.forEach { add(it.place.contentKey) }
    }
    val kept = composed.filter { it.key in wanted && !it.leaving }
    kept.filter { it !== pageTop }.forEach { page -> putAway(page, wanted) }
    arrange(kept, pageTop, under)
}

/** A page gone under, or left by a tab change: back to its rest, ready to be shown again. */
private suspend fun putAway(page: PageSlot, wanted: Set<String>) {
    page.slide.snapTo(0f)
    page.fade.snapTo(1f)
    page.parts.rest()
    if (page.above?.leaving == true || page.above?.key !in wanted) page.above = null
}

private fun StageState.arrange(kept: List<PageSlot>, pageTop: PageSlot, under: NavEntry<Placed>?) {
    val underKey = under?.place?.contentKey
    var nextComposed = kept
    var nextStack = stack.filter { it in kept }
    if (under != null && nextComposed.none { it.key == underKey }) {
        val made = PageSlot(under, under.place, flights)
        nextComposed = nextComposed + made
        nextStack = listOf(made) + nextStack
    }
    val underSlot = nextComposed.firstOrNull { it.key == underKey }
    if (underSlot != null) {
        // It stands directly under the page, whatever a tab change last did to it.
        nextStack = nextStack.filter { it !== underSlot && it !== pageTop } + underSlot + pageTop
        if (underSlot.place.root == pageTop.place.root) underSlot.above = pageTop
    }
    // Nothing moves now, so the page on top is on top, whatever order it all came to in.
    if (nextStack.lastOrNull() !== pageTop) nextStack = nextStack.filter { it !== pageTop } + pageTop
    if (nextComposed != composed) composed = nextComposed
    if (nextStack != stack) stack = nextStack
}
