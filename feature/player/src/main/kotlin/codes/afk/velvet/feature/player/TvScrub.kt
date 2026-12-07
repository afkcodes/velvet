package codes.afk.velvet.feature.player

/** Held this long, Left and Right on the TV's seek bar take steps three times as long, then six times. */
internal const val SCRUB_FASTER_AFTER_MS = 1_500L
internal const val SCRUB_FASTEST_AFTER_MS = 3_500L
private const val FASTER = 3
private const val FASTEST = 6

/**
 * How far one press of Left or Right on the TV's seek bar moves where it would seek, the key held [heldMs] (0 for a
 * press; the platform repeats a held key every 50 ms or so after half a second): the jumps' [SEEK_STEP_MS] for a press
 * and the first second and a half of holding, then three times that, then six (docs/specs/player.md, "long-press to
 * scan faster"). Pure.
 */
internal fun scrubStepMs(heldMs: Long): Long =
    when {
        heldMs < SCRUB_FASTER_AFTER_MS -> SEEK_STEP_MS
        heldMs < SCRUB_FASTEST_AFTER_MS -> SEEK_STEP_MS * FASTER
        else -> SEEK_STEP_MS * FASTEST
    }

/** Where a scrub at [fromMs] goes with one more step [forward] or back, the key held [heldMs]: inside the film. */
internal fun scrubbedMs(fromMs: Long, forward: Boolean, heldMs: Long, durationMs: Long): Long {
    val step = scrubStepMs(heldMs)
    return (if (forward) fromMs + step else fromMs - step).coerceIn(0L, durationMs)
}
