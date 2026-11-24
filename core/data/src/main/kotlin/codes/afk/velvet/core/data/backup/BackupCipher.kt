package codes.afk.velvet.core.data.backup

import codes.afk.velvet.core.common.BackupFault
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject

/** The file's first bytes: "VELVETBK". */
private val MAGIC = "VELVETBK".encodeToByteArray()
internal const val FILE_VERSION = 1
private const val KDF_PBKDF2_SHA256 = 1

/** OWASP's 2023 figure for PBKDF2-HMAC-SHA256. */
internal const val ITERATIONS = 600_000

/** A file asking for more would keep the phone busy for minutes: it is not one Velvet wrote. */
private const val MOST_ITERATIONS = 10_000_000
private const val SALT_BYTES = 16
private const val NONCE_BYTES = 12
private const val KEY_BITS = 256
private const val TAG_BITS = 128
private const val TAG_BYTES = TAG_BITS / 8
private const val CHECKSUM_BYTES = 32

/** Magic, version, KDF, iterations, the salt's length and the salt, the nonce's length and the nonce. */
private val HEADER_BYTES = MAGIC.size + 1 + 1 + Int.SIZE_BYTES + 1 + SALT_BYTES + 1 + NONCE_BYTES

/** Where the header's KDF and its rounds start. */
private val KDF_AT = MAGIC.size + 1
private val ROUNDS_AT = KDF_AT + 1
private const val BYTE_MASK = 0xFF

/**
 * Locks a backup with a passphrase and opens it again, with the JDK's own `javax.crypto` (ADR 0017). The file is:
 * ```
 * "VELVETBK" (8) · version 1 (1) · KDF 1 = PBKDF2-HMAC-SHA256 (1) · iterations (4, big-endian) ·
 * salt length 16 (1) · salt (16) · nonce length 12 (1) · nonce (12) ·
 * the payload encrypted with AES-256-GCM, its 16-byte tag at the end · SHA-256 of everything before it (32)
 * ```
 *
 * The key is PBKDF2-HMAC-SHA256 of the passphrase (its UTF-8 bytes in Unicode's composed form, so every keyboard spells
 * it alike) over the random salt; the nonce is random too. The header is the cipher's associated data, so changing any
 * of it fails the tag. The checksum is no secret and no help to someone guessing: it tells a file damaged on its way
 * (cut short, a byte changed) from a wrong passphrase, so each is said in its own sentence. A file whose checksum holds
 * and whose tag fails was opened with the wrong passphrase.
 *
 * The passphrase given is never kept; the key is wiped once used. Pure and CPU-bound: [ITERATIONS] rounds take a good
 * part of a second, so callers run it off the main thread.
 */
internal class BackupCipher(private val random: SecureRandom, private val iterations: Int) {
    /** Velvet's: a fresh salt and nonce from the platform's strong random source, and [ITERATIONS] rounds. */
    @Inject constructor() : this(SecureRandom(), ITERATIONS)

    /** [payload] locked with [passphrase], as the bytes of a backup file. */
    fun seal(payload: ByteArray, passphrase: CharArray): ByteArray {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val header = header(iterations, salt, nonce)
        val sealed = crypt(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt, iterations), nonce, header, payload)
        val body = header + sealed
        return body + sha256(body)
    }

    /** What [file] holds, opened with [passphrase]; or why it cannot be, as [DomainError.Backup]. */
    fun open(file: ByteArray, passphrase: CharArray): Outcome<ByteArray> {
        check(file)?.let {
            return failure(it)
        }
        val header = ByteBuffer.wrap(file, ROUNDS_AT, HEADER_BYTES - ROUNDS_AT)
        val rounds = header.int
        val salt = ByteArray(SALT_BYTES)
        header.get() // the salt's length, checked
        header.get(salt)
        val nonce = ByteArray(NONCE_BYTES)
        header.get() // the nonce's length, checked
        header.get(nonce)
        val sealed = file.copyOfRange(HEADER_BYTES, file.size - CHECKSUM_BYTES)
        return try {
            val key = deriveKey(passphrase, salt, rounds)
            Outcome.Success(crypt(Cipher.DECRYPT_MODE, key, nonce, file.copyOfRange(0, HEADER_BYTES), sealed))
        } catch (_: AEADBadTagException) {
            failure(BackupFault.WrongPassphrase)
        }
    }

    /**
     * Why [file] cannot be opened before a key is even made, or null when it can be tried. Only the magic and the
     * version are read before the checksum: a newer Velvet's file may be laid out another way after them.
     */
    private fun check(file: ByteArray): BackupFault? {
        val version = if (file.size > MAGIC.size) file[MAGIC.size].toInt() and BYTE_MASK else null
        return when {
            version == null || !file.copyOfRange(0, MAGIC.size).contentEquals(MAGIC) -> BackupFault.NotABackup
            version > FILE_VERSION -> BackupFault.Newer
            version < FILE_VERSION || file.size < HEADER_BYTES + TAG_BYTES + CHECKSUM_BYTES -> BackupFault.Damaged
            !MessageDigest.isEqual(sha256(file, file.size - CHECKSUM_BYTES), file.takeLast(CHECKSUM_BYTES)) ->
                BackupFault.Damaged
            !soundHeader(ByteBuffer.wrap(file, KDF_AT, HEADER_BYTES - KDF_AT)) -> BackupFault.Damaged
            else -> null
        }
    }

    /** Version 1 knows one key derivation, these lengths, and a sane number of rounds. */
    private fun soundHeader(header: ByteBuffer): Boolean {
        val kdf = header.get().toInt()
        val rounds = header.int
        val saltBytes = header.get().toInt()
        header.position(header.position() + SALT_BYTES)
        val nonceBytes = header.get().toInt()
        return kdf == KDF_PBKDF2_SHA256 &&
            rounds in 1..MOST_ITERATIONS &&
            saltBytes == SALT_BYTES &&
            nonceBytes == NONCE_BYTES
    }

    private fun failure(fault: BackupFault) = Outcome.Failure(DomainError.Backup(fault))

    private fun crypt(mode: Int, key: ByteArray, nonce: ByteArray, header: ByteArray, input: ByteArray): ByteArray =
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            cipher.updateAAD(header)
            cipher.doFinal(input)
        } finally {
            key.fill(0)
        }
}

/**
 * PBKDF2-HMAC-SHA256 of [passphrase] over [salt] for [iterations] rounds: a 256-bit key. The passphrase is taken in
 * Unicode's composed form (NFC), so "ä" typed as one character or as "a" and its accent is the same passphrase.
 */
internal fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
    val composed = Normalizer.normalize(CharBuffer.wrap(passphrase), Normalizer.Form.NFC).toCharArray()
    val spec = PBEKeySpec(composed, salt, iterations, KEY_BITS)
    return try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    } catch (e: GeneralSecurityException) {
        // Every Android Velvet runs on (API 26 and up) and every JDK has it: this is a broken platform, not a file.
        throw IllegalStateException("PBKDF2WithHmacSHA256 is not available", e)
    } finally {
        spec.clearPassword()
        composed.fill('\u0000')
    }
}

private fun header(iterations: Int, salt: ByteArray, nonce: ByteArray): ByteArray =
    ByteBuffer.allocate(HEADER_BYTES)
        .put(MAGIC)
        .put(FILE_VERSION.toByte())
        .put(KDF_PBKDF2_SHA256.toByte())
        .putInt(iterations)
        .put(SALT_BYTES.toByte())
        .put(salt)
        .put(NONCE_BYTES.toByte())
        .put(nonce)
        .array()

private fun sha256(bytes: ByteArray, length: Int = bytes.size): ByteArray =
    MessageDigest.getInstance("SHA-256").apply { update(bytes, 0, length) }.digest()

private fun ByteArray.takeLast(count: Int): ByteArray = copyOfRange(size - count, size)
