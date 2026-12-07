package codes.afk.velvet.feature.detail

import androidx.compose.ui.graphics.Color
import codes.afk.velvet.core.designsystem.focus.TitleTint
import codes.afk.velvet.core.ui.BackdropBaker
import kotlinx.coroutines.Dispatchers

/**
 * The title's colour as a test knows it: the TV mocks' warm brown of Dune: Prophecy (`.ts { --tint: #8d5f35 }`), so a
 * screenshot does not wait on the colour taken from a picture off the main thread.
 */
internal val SeriesTint: TitleTint
    get() = TitleTint.of(Color(0xFF8D5F35))

/** Backdrops baked where the test runs, so the screen it captures once idle has them. */
internal val BakedHere: BackdropBaker = BackdropBaker(Dispatchers.Unconfined)
