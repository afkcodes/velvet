package codes.afk.velvet.core.common

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

// Velvet's names in a system trace (ENGINEERING_STANDARDS.md, "Tracing on a device"). Code labels its work with traced
// and tracedAsync; where the sections go is the Tracer installed, the system trace in the app and nowhere otherwise.
// While no trace is recorded a label costs one boolean read: no section is begun and no label is made.

/**
 * Where trace sections go. The app installs one on the platform's system trace at start-up ([Tracing.install]); until
 * then, and in tests and on the JVM, sections go nowhere.
 */
public interface Tracer {
    /** Whether a trace is being recorded now: sections are begun, and labels made, only then. */
    public val isEnabled: Boolean

    /** Begins a section on this thread; [endSection] on the same thread ends it. */
    public fun beginSection(label: String)

    /** Ends this thread's innermost section. */
    public fun endSection()

    /**
     * Begins a section that may end on another thread; [cookie] tells it apart from others of the same [label] open at
     * the same time.
     */
    public fun beginAsyncSection(label: String, cookie: Int)

    /** Ends the async section [label] begun with [cookie]. */
    public fun endAsyncSection(label: String, cookie: Int)
}

/** The tracer sections go to: none until the app installs its own. */
public object Tracing {
    @Volatile private var installed: Tracer = Off
    private val cookies = AtomicInteger()

    /** The tracer in use now. */
    public val current: Tracer
        get() = installed

    /** Sends every section begun from now on to [tracer]. */
    public fun install(tracer: Tracer) {
        installed = tracer
    }

    /** A cookie for an async section: no other section begun in this process has it (until the count wraps). */
    public fun nextCookie(): Int = cookies.incrementAndGet()

    /** Records nothing. */
    private object Off : Tracer {
        override val isEnabled: Boolean = false

        override fun beginSection(label: String) = Unit

        override fun endSection() = Unit

        override fun beginAsyncSection(label: String, cookie: Int) = Unit

        override fun endAsyncSection(label: String, cookie: Int) = Unit
    }
}

/**
 * [block] as a section named [label] on this thread. [block] must not suspend: a section ends on the thread it began
 * on, and a coroutine may resume on another (use [tracedAsync]). [label] is short, specific and constant: never a
 * title, a link, a host or anything else of the viewer's.
 */
public inline fun <T> traced(label: String, block: () -> T): T {
    val tracer = Tracing.current
    if (!tracer.isEnabled) return block()
    tracer.beginSection(label)
    try {
        return block()
    } finally {
        tracer.endSection()
    }
}

/** [traced] with a label made only while a trace is recorded: for one that carries counts (`streams.read n=120`). */
public inline fun <T> traced(label: () -> String, block: () -> T): T {
    val tracer = Tracing.current
    if (!tracer.isEnabled) return block()
    tracer.beginSection(label())
    try {
        return block()
    } finally {
        tracer.endSection()
    }
}

/**
 * [block] as an async section named [label], from the call to its end: [block] may suspend and go on on other threads.
 * The rules for [label] are [traced]'s.
 */
public inline fun <T> tracedAsync(label: String, block: () -> T): T {
    val tracer = Tracing.current
    if (!tracer.isEnabled) return block()
    val cookie = Tracing.nextCookie()
    tracer.beginAsyncSection(label, cookie)
    try {
        return block()
    } finally {
        tracer.endAsyncSection(label, cookie)
    }
}

/** [tracedAsync] with a label made only while a trace is recorded. */
public inline fun <T> tracedAsync(label: () -> String, block: () -> T): T {
    val tracer = Tracing.current
    if (!tracer.isEnabled) return block()
    val made = label()
    val cookie = Tracing.nextCookie()
    tracer.beginAsyncSection(made, cookie)
    try {
        return block()
    } finally {
        tracer.endAsyncSection(made, cookie)
    }
}

/**
 * This flow with an async section named [label] from its collection to the first value [reached] holds for: by default
 * the first value, else the flow's end. What a screen waits for (a title's meta, its sources until every add-on has
 * answered) shows as one section, whatever thread each step ran on. Whether a trace is recorded is asked as collection
 * starts.
 */
public fun <T> Flow<T>.tracedUntil(label: String, reached: (T) -> Boolean = { true }): Flow<T> {
    val upstream = this
    return flow {
        val tracer = Tracing.current
        if (!tracer.isEnabled) {
            emitAll(upstream)
            return@flow
        }
        val cookie = Tracing.nextCookie()
        var open = true
        tracer.beginAsyncSection(label, cookie)
        try {
            upstream.collect { value ->
                if (open && reached(value)) {
                    open = false
                    tracer.endAsyncSection(label, cookie)
                }
                emit(value)
            }
        } finally {
            if (open) tracer.endAsyncSection(label, cookie)
        }
    }
}
