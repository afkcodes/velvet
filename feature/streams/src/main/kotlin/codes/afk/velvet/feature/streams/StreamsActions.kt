package codes.afk.velvet.feature.streams

import androidx.compose.runtime.Stable

/**
 * Everything the user can do on the stream list, as the screens call it. The route implements it by handing each call
 * to the ViewModel or to the app (navigation); a test implements it by recording.
 */
@Stable
internal interface StreamsActions {
    /** The user chose the release of row [key]: play it. */
    fun onChoose(key: String)

    /** Ask the add-ons again. */
    fun onRetry()

    /** Leave the list. */
    fun onBack()
}
