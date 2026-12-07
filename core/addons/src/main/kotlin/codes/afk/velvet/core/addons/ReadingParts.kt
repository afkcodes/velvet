package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.traced
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * What reading streams builds once: its patterns and its tables of languages. Each is built the first time it is asked
 * for, not when its file loads, so only what is used is built, and its building is traced as `streams.init
 * part=<name>`: on a slow device the first read of a process paid seconds for them, and a trace now says which costs
 * what. [warmUpReading] builds them all ahead of the first read.
 */
internal object ReadingParts {
    private val parts = CopyOnWriteArrayList<Part<*>>()
    private val builds = AtomicInteger()

    /** Every part made so far: a file's parts are made when it loads, and built when first asked for. */
    val all: List<Part<*>>
        get() = parts

    /** How many parts have been built so far, all of them together. */
    val built: Int
        get() = builds.get()

    fun register(part: Part<*>) {
        parts += part
    }

    fun countBuild() {
        builds.incrementAndGet()
    }

    /** Builds every part made so far that hasn't been. */
    fun buildAll() {
        parts.forEach { it.value }
    }
}

/** One part of reading, built by [build] the first time its value is asked for (see [ReadingParts]). */
internal class Part<T>(private val name: String, private val build: () -> T) : Lazy<T> {
    @Volatile private var made: Any? = Unbuilt

    override val value: T
        get() {
            val first = made
            if (first !== Unbuilt) {
                @Suppress("UNCHECKED_CAST") // Set only by build, to a T.
                return first as T
            }
            return synchronized(this) {
                val again = made
                if (again !== Unbuilt) {
                    @Suppress("UNCHECKED_CAST") // Set only by build, to a T.
                    again as T
                } else {
                    traced({ "streams.init part=$name" }) { build() }
                        .also {
                            made = it
                            ReadingParts.countBuild()
                        }
                }
            }
        }

    override fun isInitialized(): Boolean = made !== Unbuilt

    override fun toString(): String = "Part($name)"

    private object Unbuilt
}

/** A part of reading named [name] (see [ReadingParts]): delegate a top-level value to it with `by`. */
internal fun <T> part(name: String, build: () -> T): Lazy<T> = Part(name, build).also(ReadingParts::register)
