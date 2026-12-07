package codes.afk.velvet.core.designsystem.component

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Words prepared off the main thread ([TextPreparer]) draw exactly what a `BasicText` of the same words, style and box
 * draws, pixel for pixel: one line, two lines cut short with an ellipsis, and words with a span of their own colour.
 */
class PreparedTextTest : TvScreenshotTest() {
    private fun compare(text: AnnotatedString, style: @Composable () -> TextStyle, width: Dp, height: Dp, lines: Int) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) {
                val preparer = rememberTextPreparer()
                val type = style()
                val box = with(LocalDensity.current) { width.roundToPx() to height.roundToPx() }
                val prepared =
                    remember(preparer, type, box) {
                        preparer.prepare(text, type, Ink, box.first, box.second, maxLines = lines)
                    }
                Column(Modifier.background(Color.Black)) {
                    Box(Modifier.size(width, height).testTag("basic")) {
                        BasicText(
                            text,
                            style = type,
                            color = { Ink },
                            maxLines = lines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.size(width, height).prepared(prepared).testTag("prepared"))
                }
            }
        }
        compose.waitForIdle()
        val basic = compose.onNodeWithTag("basic").captureToImage().asAndroidBitmap()
        val drawn = compose.onNodeWithTag("prepared").captureToImage().asAndroidBitmap()
        assertTrue("the prepared words draw as BasicText draws them", basic.sameAs(drawn))
        assertTrue("there are words to compare", basic.hasInk())
    }

    @Test
    fun oneLineDrawsAsBasicTextDraws() {
        compare(AnnotatedString("#1 IN POPULAR MOVIES"), { VelvetTheme.type.eyebrow }, 440.dp, 14.dp, lines = 1)
    }

    @Test
    fun twoLinesCutShortDrawAsBasicTextDraws() {
        compare(AnnotatedString(PLOT), { VelvetTheme.type.story }, 440.dp, 40.dp, lines = 2)
    }

    @Test
    fun wordsWithASpanOfTheirOwnDrawAsBasicTextDraws() {
        val facts = buildAnnotatedString {
            append("2026")
            withStyle(SpanStyle(color = Ink.copy(alpha = 0.5f))) { append(" · ") }
            append("2 h 55 min")
        }
        compare(facts, { VelvetTheme.type.meta }, 440.dp, 18.dp, lines = 1)
    }

    @Test
    fun theWordsAreTold() {
        compare(AnnotatedString("Harbour Lights"), { VelvetTheme.type.story }, 440.dp, 20.dp, lines = 1)
        // The BasicText and the prepared words both say them.
        compose.onAllNodesWithText("Harbour Lights").assertCountEquals(2)
    }

    private fun Bitmap.hasInk(): Boolean {
        for (y in 0 until height) for (x in 0 until width) if (getPixel(x, y) != android.graphics.Color.BLACK)
            return true
        return false
    }

    private companion object {
        val Ink = Color(0xCCF4F1EC)
        const val PLOT =
            "Lamb tries to work out who Frank is working for. Sid, River and Coe do everything to evade " +
                "the hit squad, and the night runs long past the end of the line."
    }
}
