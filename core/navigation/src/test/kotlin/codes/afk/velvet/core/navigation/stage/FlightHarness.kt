package codes.afk.velvet.core.navigation.stage

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import codes.afk.velvet.core.designsystem.flight.FlightBed
import codes.afk.velvet.core.designsystem.flight.FlightBedLayer
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberCoverOrigin
import codes.afk.velvet.core.designsystem.flight.rememberCoverTarget
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/** The title page a card opens, keyed as the app keys it. */
internal val TITLE = Page("Title")

/** What makes the card and the title page's hero one picture. */
private val TitleFlight = FlightKey("movie", "title")

/**
 * A stage of two tabs whose first root shows one card, a poster of warm stripes, and whose title page has a hero of
 * cool blue with its name over it, as the app's title page has: the card's picture flies into the hero and back. The
 * card can be taken out of the composition, and the title page scrolled until its hero is off the top.
 */
internal class FlightHarness {
    val stacks =
        TabStacks(
            listOf(HomeTab, SearchTab),
            mapOf(HomeTab to NavBackStack<NavKey>(HomeTab), SearchTab to NavBackStack<NavKey>(SearchTab)),
            mutableIntStateOf(0),
        )

    /** The card is composed on its page. */
    var showsCard by mutableStateOf(true)

    /** How far the title page has scrolled: far enough, and its hero is off the top. */
    val titleScroll = ScrollState(0)

    lateinit var stage: StageState
        private set

    /** The system's back, as a test drives it: a key, or a swipe from the edge. */
    val back = DirectNavigationEventInput()

    @Composable
    fun Content(modifier: Modifier = Modifier, reduced: Boolean = false) {
        val owner = LocalNavigationEventDispatcherOwner.current
        DisposableEffect(owner) {
            owner?.navigationEventDispatcher?.addInput(back)
            onDispose {}
        }
        stage = rememberStageState()
        val entries =
            rememberStageEntries(stacks) { key ->
                when (key) {
                    HomeTab -> NavEntry<NavKey>(key) { Shelf() }
                    TITLE -> NavEntry<NavKey>(key, metadata = StageMetadata.keepsTabBar()) { TitlePage() }
                    else -> NavEntry(key) { Box(Modifier.fillMaxSize().background(Color.DarkGray)) }
                }
            }
        Box(modifier.fillMaxSize().background(Color.Black)) {
            PageStage(stage, entries, onBack = { stacks.goBack() }, reduced = reduced)
        }
    }

    @Composable
    private fun Shelf() {
        Box(Modifier.fillMaxSize().background(SHELF).testTag("page:shelf")) {
            if (showsCard) Card()
        }
    }

    @Composable
    private fun Card() {
        val origin = rememberCoverOrigin(TitleFlight)
        Box(
            Modifier.offset(CARD_LEFT.dp, CARD_TOP.dp)
                .size(CARD_WIDTH.dp, CARD_HEIGHT.dp)
                .testTag("card")
                .pressable({
                    origin.take()
                    stacks.push(TITLE)
                })
                .clip(VelvetShapes.art)
                .then(origin.modifier)
                .background(Brush.verticalGradient(listOf(WARM_TOP, WARM_FOOT)))
        )
    }

    @Composable
    private fun TitlePage() {
        val bed = remember { FlightBed() }
        val look = remember { mutableStateOf<ImageBitmap?>(null) }
        val target = rememberCoverTarget(TitleFlight, BiasAlignment(0f, -.4f), bed, { look.value })
        // As the app's title page: the hero's look (here all cool blue) and its bed stand behind the list, moved with
        // it, so nothing that scrolls clips the flyer; the words are in the list, over them.
        Box(Modifier.fillMaxSize().background(INK).testTag("page:title")) {
            Box(Modifier.offset { IntOffset(0, -titleScroll.value) }.fillMaxWidth().height(HERO_HEIGHT.dp)) {
                Spacer(
                    Modifier.fillMaxSize()
                        .onSizeChanged { if (look.value == null) look.value = coolLook(it) }
                        .then(target.modifier)
                        .drawBehind { look.value?.let { drawImage(it) } }
                        .testTag("hero")
                )
                FlightBedLayer(bed)
            }
            Column(Modifier.fillMaxSize().verticalScroll(titleScroll)) {
                Box(Modifier.fillMaxWidth().height(HERO_HEIGHT.dp)) {
                    BasicText(
                        "Title",
                        Modifier.align(Alignment.BottomCenter).padding(bottom = WORDS_FOOT.dp),
                        style = TextStyle(color = Color.White, fontSize = 40.sp),
                    )
                }
                Spacer(Modifier.height(BELOW_HERO.dp))
            }
        }
    }

    /** The hero's look, baked: all of it [COOL]. */
    private fun coolLook(size: IntSize): ImageBitmap =
        ImageBitmap(size.width, size.height).also { image ->
            Canvas(image)
                .drawRect(
                    0f,
                    0f,
                    size.width.toFloat(),
                    size.height.toFloat(),
                    Paint().apply { color = COOL },
                )
        }

    companion object {
        const val CARD_LEFT = 24f
        const val CARD_TOP = 600f
        const val CARD_WIDTH = 128f
        const val CARD_HEIGHT = 192f
        const val HERO_HEIGHT = 560f
        const val WORDS_FOOT = 80f
        const val BELOW_HERO = 1_400f
        val SHELF = Color(0xFF1E3A5F)
        val INK = Color(0xFF0C0D0F)
        val WARM_TOP = Color(0xFFE53935)
        val WARM_FOOT = Color(0xFFFFB300)
        val COOL = Color(0xFF1565C0)
    }
}
