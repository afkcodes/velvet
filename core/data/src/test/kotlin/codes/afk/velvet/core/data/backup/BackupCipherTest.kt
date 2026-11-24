package codes.afk.velvet.core.data.backup

import codes.afk.velvet.core.common.BackupFault
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import java.security.SecureRandom
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Few rounds, so the tests are quick; one test locks and opens at Velvet's own [ITERATIONS]. */
private const val TEST_ROUNDS = 1_000

/** The fixed bytes "VELVETBK", version and KDF, then iterations (4), the salt's length (1) and the salt (16). */
private const val SALT_AT = 15
private const val HEADER_SIZE = 44
private const val CHECKSUM_SIZE = 32

class BackupCipherTest {
    private val cipher = BackupCipher(SecureRandom(), TEST_ROUNDS)
    private val payload = """{"format":"velvet-backup","version":1}""".encodeToByteArray()

    private fun pass(text: String = "correct horse battery staple") = text.toCharArray()

    private fun hex(text: String): ByteArray = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun Outcome<ByteArray>.fault(): BackupFault? =
        ((this as? Outcome.Failure)?.error as? DomainError.Backup)?.fault

    @Test
    fun `the key derivation is PBKDF2-HMAC-SHA256, as RFC 7914 gives it`() {
        // RFC 7914 section 11: the first 32 bytes of its 64 (a 256-bit key is the first block of a longer one).
        assertArrayEquals(
            hex("55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc"),
            deriveKey(pass("passwd"), "salt".encodeToByteArray(), 1),
        )
        assertArrayEquals(
            hex("4ddcd8f60b98be21830cee5ef22701f9641a4418d04c0414aeff08876b34ab56"),
            deriveKey(pass("Password"), "NaCl".encodeToByteArray(), 80_000),
        )
    }

    @Test
    fun `Velvet's own parameters give the key another implementation gives`() {
        // Python's hashlib (OpenSSL): pbkdf2_hmac("sha256", passphrase, bytes(range(16)), 600000, 32).
        assertArrayEquals(
            hex("ef177144eec9420cbc1093d2a8b344a92bc506d0d4ec9c028dd19f8324d8c1e6"),
            deriveKey(pass(), ByteArray(16) { it.toByte() }, ITERATIONS),
        )
    }

    @Test
    fun `a passphrase is the same however its accents were typed`() {
        // hashlib over the UTF-8 of the composed form, 1000 rounds.
        val expected = hex("66ae7dff160f1f4e41a26f9daed7784b6122747e675be9d0d8694b70fa704c08")
        val salt = ByteArray(16) { it.toByte() }

        assertArrayEquals(expected, deriveKey(pass("pässwörd ✓ 10+"), salt, TEST_ROUNDS))
        assertArrayEquals(expected, deriveKey(pass("pässwörd ✓ 10+"), salt, TEST_ROUNDS))
    }

    @Test
    fun `what is locked opens with the same passphrase, also at Velvet's own rounds`() {
        assertArrayEquals(payload, (cipher.open(cipher.seal(payload, pass()), pass()) as Outcome.Success).value)
        val velvet = BackupCipher()
        assertArrayEquals(payload, (velvet.open(velvet.seal(payload, pass()), pass()) as Outcome.Success).value)
    }

    @Test
    fun `nothing of the payload is in the file, and every file has its own salt and nonce`() {
        val first = cipher.seal(payload, pass())
        val second = cipher.seal(payload, pass())

        assertFalse(first.decodeToString().contains("velvet-backup"))
        assertFalse(first.contentEquals(second))
        assertFalse(first.copyOfRange(SALT_AT, HEADER_SIZE).contentEquals(second.copyOfRange(SALT_AT, HEADER_SIZE)))
    }

    @Test
    fun `a wrong passphrase is told as one`() {
        val file = cipher.seal(payload, pass())

        assertEquals(BackupFault.WrongPassphrase, cipher.open(file, pass("correct horse battery stapler")).fault())
    }

    @Test
    fun `a byte changed anywhere is damage, not a wrong passphrase`() {
        val file = cipher.seal(payload, pass())
        // The salt, the ciphertext, the tag's last byte and the checksum.
        for (at in listOf(SALT_AT + 3, HEADER_SIZE + 2, file.size - CHECKSUM_SIZE - 1, file.size - 1)) {
            val tampered = file.copyOf().also { it[at] = (it[at].toInt() xor 1).toByte() }
            assertEquals("byte $at", BackupFault.Damaged, cipher.open(tampered, pass()).fault())
        }
    }

    @Test
    fun `a file cut short is damaged`() {
        val file = cipher.seal(payload, pass())

        assertEquals(BackupFault.Damaged, cipher.open(file.copyOf(file.size - 1), pass()).fault())
        assertEquals(BackupFault.Damaged, cipher.open(file.copyOf(HEADER_SIZE), pass()).fault())
    }

    @Test
    fun `a checksum made again over a changed file still fails the tag`() {
        val file = cipher.seal(payload, pass())
        val forged = file.copyOf().also { it[HEADER_SIZE + 2] = (it[HEADER_SIZE + 2].toInt() xor 1).toByte() }
        val body = forged.copyOf(forged.size - CHECKSUM_SIZE)
        val checksum = java.security.MessageDigest.getInstance("SHA-256").digest(body)

        assertEquals(BackupFault.WrongPassphrase, cipher.open(body + checksum, pass()).fault())
    }

    @Test
    fun `a file of a later version was made by a newer Velvet`() {
        val file = cipher.seal(payload, pass()).also { it[8] = 2 }

        assertEquals(BackupFault.Newer, cipher.open(file, pass()).fault())
    }

    @Test
    fun `anything else is not a backup`() {
        assertEquals(BackupFault.NotABackup, cipher.open(payload, pass()).fault())
        assertEquals(BackupFault.NotABackup, cipher.open(ByteArray(0), pass()).fault())
        assertEquals(BackupFault.NotABackup, cipher.open("VELVETBK".encodeToByteArray(), pass()).fault())
    }
}
