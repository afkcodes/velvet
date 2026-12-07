package codes.afk.velvet.core.designsystem.phone

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph

/** One destination in a [TabBar]: its glyph, its name, and the tag tests find it by. */
@Immutable public data class TabBarItem(val icon: VelvetGlyph, val label: String, val testTag: String)
