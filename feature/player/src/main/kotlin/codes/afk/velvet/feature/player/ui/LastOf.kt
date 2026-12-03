package codes.afk.velvet.feature.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** What was last given, kept so a panel going away shows what it showed. Plain: composition writes it. */
private class Kept<T : Any>(var value: T?)

/**
 * [value], or what it last was while it is null: the episodes and the sources are cleared as their panel closes, and
 * the panel that showed them goes as it was.
 */
@Composable
internal fun <T : Any> lastOf(value: T?): T? {
    val kept = remember { Kept<T>(null) }
    if (value != null) kept.value = value
    return kept.value
}
