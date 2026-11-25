package codes.afk.velvet.feature.setup

/** The wall holds this many posters: three rows of five. */
internal const val WALL_POSTERS = 15

/** The wall's columns: a poster's neighbour on its left is the one before it, the one above it five before. */
internal const val WALL_COLUMNS = 5

/** The first [WALL_POSTERS] different posters of [posters], in order, the missing ones left out. Pure. */
internal fun wallOf(posters: List<String?>): List<String> = posters.filterNotNull().distinct().take(WALL_POSTERS)

/**
 * The [WALL_POSTERS] slots of the wall filled from the different [posters] (at most that many; none gives none). With
 * fewer, a poster is repeated: each slot takes the least used poster, the earliest on a tie, that is not the one beside
 * it or above it, so a poster is never next to or under itself unless there is no other (one poster). Pure and the same
 * every time.
 */
internal fun filledWall(posters: List<String>): List<String> {
    if (posters.isEmpty() || posters.size >= WALL_POSTERS) return posters
    val uses = IntArray(posters.size)
    val slots = ArrayList<Int>(WALL_POSTERS)
    repeat(WALL_POSTERS) { slot ->
        val beside = if (slot % WALL_COLUMNS == 0) -1 else slots[slot - 1]
        val above = if (slot >= WALL_COLUMNS) slots[slot - WALL_COLUMNS] else -1
        val choice =
            posters.indices
                .filter { it != beside && it != above }
                .ifEmpty { posters.indices.toList() }
                .minBy { uses[it] }
        uses[choice]++
        slots += choice
    }
    return slots.map { posters[it] }
}
