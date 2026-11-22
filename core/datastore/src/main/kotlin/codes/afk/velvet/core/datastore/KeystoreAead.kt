package codes.afk.velvet.core.datastore

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplate
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import com.google.crypto.tink.integration.android.AndroidKeysetManager

private const val KEYSET_NAME = "velvet_secrets_keyset"
private const val KEYSET_PREFERENCES = "velvet_secrets_keyset_preferences"
private const val MASTER_KEY_URI = "android-keystore://velvet_secrets_master_key"

/**
 * The AES-256-GCM key that protects the secret stores. Tink keeps the keyset in a private preferences file, encrypted
 * by a master key that never leaves the Android Keystore, so the keyset on disk is useless on its own. Opening the
 * Keystore is disk work: call this off the main thread (the stores do, through [Lazy]).
 *
 * Wrapping by the Keystore can't run on the JVM, so unit tests use real Tink with an in-memory keyset instead and this
 * function is verified on a device.
 */
internal fun keystoreAead(context: Context): Aead {
    AeadConfig.register()
    return AndroidKeysetManager.Builder()
        .withSharedPref(context, KEYSET_NAME, KEYSET_PREFERENCES)
        .withKeyTemplate(KeyTemplate.createFrom(PredefinedAeadParameters.AES256_GCM))
        .withMasterKeyUri(MASTER_KEY_URI)
        .build()
        .keysetHandle
        .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
}
