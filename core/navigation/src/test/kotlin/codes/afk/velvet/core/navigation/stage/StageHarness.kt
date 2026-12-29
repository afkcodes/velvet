package codes.afk.velvet.core.navigation.stage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

internal data object HomeTab : NavKey

internal data object SearchTab : NavKey

internal data object LibraryTab : NavKey

internal data class Page(val name: String) : NavKey

/** The page that turns the screen, as the player does: it cross-fades. */
internal val TURNS = Page("Player")

/** A page that keeps the tab bar over it, as a title's page does. */
internal val KEEPS = Page("Title")

/**
 * Three tabs whose pages are colours with their names, the chrome a bar at the foot, and a back input a test drives as
 * the system's gesture would.
 */
internal class StageHarness {
    val stacks =
        TabStacks(
            listOf(HomeTab, SearchTab, LibraryTab),
            mapOf(
                HomeTab to NavBackStack<NavKey>(HomeTab),
                SearchTab to NavBackStack<NavKey>(SearchTab),
                LibraryTab to NavBackStack<NavKey>(LibraryTab),
            ),
            mutableIntStateOf(0),
        )
    val back = DirectNavigationEventInput()

    /** The lifecycle each page was composed with, by its name. */
    private val lifecycles = mutableMapOf<String, LifecycleOwner>()

    /** Where the lifecycle of the page named [name] is now. */
    fun lifecycleOf(name: String): Lifecycle.State = lifecycles.getValue(name).lifecycle.currentState

    @Composable
    fun Content(modifier: Modifier = Modifier, reduced: Boolean = false) {
        val owner = LocalNavigationEventDispatcherOwner.current
        DisposableEffect(owner) {
            owner?.navigationEventDispatcher?.addInput(back)
            onDispose {}
        }
        val stage = rememberStageState()
        val entries =
            rememberStageEntries(stacks) { key ->
                val metadata =
                    when (key) {
                        TURNS -> StageMetadata.crossFade()
                        KEEPS -> StageMetadata.keepsTabBar()
                        else -> emptyMap()
                    }
                NavEntry(key, metadata = metadata) {
                    lifecycles[nameOf(key)] = LocalLifecycleOwner.current
                    PageOf(key)
                }
            }
        Box(modifier.fillMaxSize().background(Color.Black)) {
            PageStage(stage, entries, onBack = { stacks.goBack() }, reduced = reduced)
            Box(Modifier.fillMaxSize().stageChrome(stage)) {
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 22.dp)
                        .fillMaxWidth(.5f)
                        .height(48.dp)
                        .background(Color(0xFF3A3A40))
                        .stageChromeTouch(stage)
                        .testTag("chrome")
                )
            }
        }
    }
}

private fun nameOf(key: NavKey): String = if (key is Page) key.name else key.toString()

@Composable
private fun PageOf(key: NavKey) {
    val name = nameOf(key)
    Box(Modifier.fillMaxSize().background(colourOf(name)).testTag("page:$name")) {
        BasicText(name, Modifier.padding(24.dp), style = TextStyle(color = Color.White, fontSize = 32.sp))
    }
}

private fun colourOf(name: String): Color =
    when (name) {
        "HomeTab" -> Color(0xFF1E3A5F)
        "SearchTab" -> Color(0xFF3F5F1E)
        "LibraryTab" -> Color(0xFF5F1E3A)
        else -> Color(0xFF6B4E16)
    }
