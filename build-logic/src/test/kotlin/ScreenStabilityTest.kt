import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenStabilityTest {
    private val report =
        """
        restartable skippable scheme("[androidx.compose.ui.UiComposable]") fun codes.afk.velvet.feature.home.ui.HomeScreen(
          stable state: HomeUiState
          stable onOpen: Function1<String, Unit>
          stable modifier: Modifier? = @static Companion
        )
        restartable scheme("[androidx.compose.ui.UiComposable]") fun SlowScreen(
          stable state: SlowUiState
        )
        restartable skippable scheme("[androidx.compose.ui.UiComposable]") fun LeakyScreen(
          unstable state: LeakyUiState
          unstable items: List<String>
        )
        restartable skippable scheme("[androidx.compose.ui.UiComposable]") fun BareScreen(
          stable state: BareUiState
          unused ignored: List<String>? = @static <expression>
          items: List<String>? = @static <expression>
        )
        restartable skippable scheme("[androidx.compose.ui.UiComposable]") fun Card(
          unstable title: Title
        )
        restartable skippable scheme("[androidx.compose.ui.UiComposable]") fun Divider()
        """
            .trimIndent()

    @Test
    fun `reads every composable with its parameters`() {
        val parsed = parseComposables(report).associateBy { it.name }
        val home = "codes.afk.velvet.feature.home.ui.HomeScreen"
        assertEquals(listOf(home, "SlowScreen", "LeakyScreen", "BareScreen", "Card", "Divider"), parsed.keys.toList())
        assertEquals(listOf("state", "onOpen", "modifier"), parsed.getValue(home).parameters.map { it.name })
        assertEquals("HomeUiState", parsed.getValue(home).parameters.first().type)
        assertEquals(false, parsed.getValue("SlowScreen").skippable)
        assertEquals(emptyList<ReportedParameter>(), parsed.getValue("Divider").parameters)
    }

    @Test
    fun `fails a screen that is not skippable or has unstable parameters, and nothing else`() {
        assertEquals(
            listOf(
                "SlowScreen is not skippable",
                "LeakyScreen: parameter state (LeakyUiState) is unstable",
                "LeakyScreen: parameter items (List<String>) is unstable",
                "BareScreen: parameter items (List<String>?) is unstable",
            ),
            screenStabilityViolations(report),
        )
    }
}
