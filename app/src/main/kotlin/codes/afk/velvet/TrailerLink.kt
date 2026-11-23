package codes.afk.velvet

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * The intent that shows a YouTube trailer: the YouTube app takes the link when it is installed, a browser otherwise.
 * The id has been checked where the add-on's answer is read (eleven letters, digits, `-` and `_`), and is encoded here
 * as well, so it can only ever be the `v` parameter of this one address.
 */
internal fun trailerIntent(youtubeId: String): Intent =
    Intent(
        Intent.ACTION_VIEW,
        Uri.Builder()
            .scheme("https")
            .authority("www.youtube.com")
            .appendPath("watch")
            .appendQueryParameter("v", youtubeId)
            .build(),
    )

/** Opens the trailer outside the app; a device with nothing to open it (some TVs) leaves the viewer where they were. */
internal fun Context.openTrailer(youtubeId: String) {
    try {
        startActivity(trailerIntent(youtubeId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // Nothing here can open a link: the sheet has closed and the page is as it was.
    }
}
