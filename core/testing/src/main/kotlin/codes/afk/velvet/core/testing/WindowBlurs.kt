package codes.afk.velvet.core.testing

import android.annotation.SuppressLint
import org.robolectric.util.ReflectionHelpers

/**
 * Turns the platform's window blurs on for this test, so frost renders as glass and not its solid stand-in, as on the
 * POCO. Robolectric's window manager says blurs are off and has no switch for it, so this sets the answer the system
 * server would have given, where the platform keeps it (`CrossWindowBlurListeners`, a hidden class), and marks it as
 * already asked. Call it before setting the content.
 */
// Reflection on a hidden class is what PrivateApi warns of; this runs only on Robolectric, never on a device.
@SuppressLint("PrivateApi")
public fun allowWindowBlurs() {
    val listeners = ReflectionHelpers.callStaticMethod<Any>(Class.forName(BLUR_LISTENERS), "getInstance")
    ReflectionHelpers.setField(listeners, "mInternalListenerAttached", true)
    ReflectionHelpers.setField(listeners, "mCrossWindowBlurEnabled", true)
}

private const val BLUR_LISTENERS = "android.view.CrossWindowBlurListeners"
