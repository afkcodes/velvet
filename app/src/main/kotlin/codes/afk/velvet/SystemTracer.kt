package codes.afk.velvet

import android.annotation.SuppressLint
import android.os.Build
import androidx.tracing.Trace
import codes.afk.velvet.core.common.Tracer
import codes.afk.velvet.core.common.Tracing

/** Below Android 10, asking whether a trace is recorded is a reflective call: its answer is kept this long. */
private const val ASK_EVERY_NANOS = 250_000_000L

/**
 * Velvet's sections in the system trace (ENGINEERING_STANDARDS.md, "Tracing on a device"), through androidx.tracing: it
 * reaches Android 9's hidden calls for what Android 10 made public (async sections, whether a trace is recorded), and
 * cuts a label to the platform's 127 characters.
 */
internal object SystemTracer : Tracer {
    @Volatile private var keptAnswer = false
    @Volatile private var askAgainAt = 0L

    override val isEnabled: Boolean
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Trace.isEnabled() else keptIsEnabled()

    // The section ends in endSection: the facade's traced calls both, the end in a finally, so every one is closed.
    @SuppressLint("UnclosedTrace") override fun beginSection(label: String) = Trace.beginSection(label)

    override fun endSection() = Trace.endSection()

    override fun beginAsyncSection(label: String, cookie: Int) = Trace.beginAsyncSection(label, cookie)

    override fun endAsyncSection(label: String, cookie: Int) = Trace.endAsyncSection(label, cookie)

    /**
     * Whether a trace is recorded, asked at most every [ASK_EVERY_NANOS]: Android 9 answers through reflection, which
     * allocates, and most labels are asked about many times a second while nothing is recorded. A trace started a
     * moment ago may miss its first quarter second.
     */
    private fun keptIsEnabled(): Boolean {
        val now = System.nanoTime()
        if (now - askAgainAt >= 0) {
            keptAnswer = Trace.isEnabled()
            askAgainAt = now + ASK_EVERY_NANOS
        }
        return keptAnswer
    }
}

/**
 * Sends Velvet's sections to the system trace from now on. Before Android 12 the platform leaves an app's own sections
 * out of a trace when the app is not debuggable (before Android 10) or not profileable, even when the trace asks for
 * the app (`atrace -a codes.afk.velvet`): they are let in, as macrobenchmarks let them in. Nothing is recorded unless a
 * trace asks for this app, and a label never carries anything of the viewer's.
 */
internal fun installSystemTracing() {
    Trace.forceEnableAppTracing()
    Tracing.install(SystemTracer)
}
