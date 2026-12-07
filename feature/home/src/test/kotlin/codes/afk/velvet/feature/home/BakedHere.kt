package codes.afk.velvet.feature.home

import codes.afk.velvet.core.ui.BackdropBaker
import kotlinx.coroutines.Dispatchers

/** Stages baked and the hero's words laid out where the test runs, so the screen it captures once idle has them. */
internal val BakedHere: BackdropBaker = BackdropBaker(Dispatchers.Unconfined)
