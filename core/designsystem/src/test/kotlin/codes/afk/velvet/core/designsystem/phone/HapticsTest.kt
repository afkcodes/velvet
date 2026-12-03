package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Velvet's one haptic: which of the platform's it is, and that only a surface that asks for it has it. */
@RunWith(RobolectricTestRunner::class)
class HapticsTest {
    @get:Rule val rule = createComposeRule()

    private val taps = mutableListOf<HapticFeedbackType>()
    private val haptics =
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                taps += hapticFeedbackType
            }
        }

    @Test
    fun `a surface with the haptic gives the keyboard's tap as it is clicked, and one without gives none`() {
        var clicked = 0
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                Row {
                    Pressable({ clicked++ }, Modifier.size(60.dp).testTag("play"), haptic = true) {}
                    Pressable({ clicked++ }, Modifier.size(60.dp).testTag("row")) {}
                }
            }
        }

        rule.onNodeWithTag("row").performClick()
        assertEquals(emptyList<HapticFeedbackType>(), taps)
        rule.onNodeWithTag("play").performClick()

        assertEquals(listOf(HapticFeedbackType.KeyboardTap), taps)
        assertEquals(2, clicked)
    }
}
