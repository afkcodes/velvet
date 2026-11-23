package codes.afk.velvet.feature.settings.addon

import androidx.compose.runtime.Stable

/** Everything the user can do on an add-on's page, as the screens call it. */
@Stable
internal interface AddonPageActions {
    /** Switch the add-on on or off. */
    fun onEnabled(enabled: Boolean)

    /** Ask the add-on for its manifest now. */
    fun onCheck()

    /** Remove the add-on: the app forgets its link. */
    fun onRemove()

    /** The screen has told the viewer about the problem. */
    fun onProblemShown()

    fun onBack()
}
