package codes.afk.velvet.core.testing

import codes.afk.velvet.core.data.ReadingWarmUp

/** A [ReadingWarmUp] that warms nothing and counts how often it was asked to. */
public class FakeReadingWarmUp : ReadingWarmUp {
    /** How many times [afterFirstContent] was called. */
    public var asked: Int = 0
        private set

    override fun afterFirstContent() {
        asked++
    }
}
