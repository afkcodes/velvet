package codes.afk.velvet.core.playback

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi

/** How Velvet's audio is described to the system; the player and the capability probe must agree on it. */
@OptIn(UnstableApi::class)
internal object PlaybackAudio {
    val attributes: AudioAttributes =
        AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()

    /**
     * The device Velvet's audio plays on: its kind (speaker, Bluetooth, HDMI...) and the most channels it takes (2 for
     * a phone's speakers, 6 for a 5.1 receiver, 8 for a USB 7.1 headset, from its profiles), so Velvet can decide
     * whether to mix the sound down ([SystemOutput]) and the stats can say where the sound goes and who mixes it down;
     * null when the system doesn't say (before Android 13). One call to the audio service, no permission: read it when
     * the output opens.
     */
    fun outputDevice(context: Context): OutputDevice? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            null
        } else {
            context
                .getSystemService(AudioManager::class.java)
                ?.getAudioDevicesForAttributes(attributes.platformAudioAttributes)
                ?.firstOrNull()
                ?.let { OutputDevice(kindOf(it.type), it.channelCounts.maxOrNull()) }
        }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun kindOf(type: Int): AudioDevice? =
        when (type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> AudioDevice.SPEAKER
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_AUX_LINE -> AudioDevice.WIRED
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST -> AudioDevice.BLUETOOTH
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY -> AudioDevice.USB
            AudioDeviceInfo.TYPE_HDMI -> AudioDevice.HDMI
            AudioDeviceInfo.TYPE_HDMI_ARC -> AudioDevice.HDMI_ARC
            AudioDeviceInfo.TYPE_HDMI_EARC -> AudioDevice.HDMI_EARC
            else -> null
        }
}
