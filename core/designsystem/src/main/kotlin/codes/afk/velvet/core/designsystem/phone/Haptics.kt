package codes.afk.velvet.core.designsystem.phone

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Velvet's one haptic: Play and My List ([pressable]'s `haptic`), and a pinch on the player's film as it passes half
 * way. Nothing else has one.
 *
 * It is the keyboard's tap, as the owner's POCO is felt through its keyboard and was not through `LongPress` or
 * `SegmentTick`, which it played. It still goes out as a touch's vibration, not as the keyboard's own.
 */
public fun HapticFeedback.velvetTap(): Unit = performHapticFeedback(HapticFeedbackType.KeyboardTap)
