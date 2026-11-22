package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.Logger

/** Keeps every line so tests can assert on what was logged. */
class RecordingLogger : Logger {
    val lines = mutableListOf<String>()

    override fun debug(tag: String, message: String) {
        lines += "D/$tag: $message"
    }

    override fun warn(tag: String, message: String) {
        lines += "W/$tag: $message"
    }
}
