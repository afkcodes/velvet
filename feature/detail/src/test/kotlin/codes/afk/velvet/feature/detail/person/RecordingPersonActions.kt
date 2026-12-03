package codes.afk.velvet.feature.detail.person

import codes.afk.velvet.core.model.PersonTitle

/** Records what a screen asked for, in order, as short words a test can compare. */
internal class RecordingPersonActions : PersonActions {
    val calls = mutableListOf<String>()

    override fun onOpen(title: PersonTitle) {
        calls += "open ${title.key}"
    }

    override fun onProblemShown() {
        calls += "problem shown"
    }

    override fun onRetry() {
        calls += "retry"
    }

    override fun onBack() {
        calls += "back"
    }
}
