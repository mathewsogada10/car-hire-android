package ke.carhire.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

class Vault(val context: Context) {
    private val prefs = context.getSharedPreferences("security", Context.MODE_PRIVATE)

    private fun key(): javax.crypto.SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("carhire-secrets", null) as? javax.crypto.SecretKey)?.let {
            return it
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply {
                init(
                    KeyGenParameterSpec.Builder(
                            "carhire-secrets",
                            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                        )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build()
                )
            }
            .generateKey()
    }

    fun put(name: String, value: String) {
        require(prefs.edit().putString(name, encrypt(value)).commit()) { "Secret storage failed" }
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return Base64.encodeToString(
            cipher.iv + cipher.doFinal(value.toByteArray()),
            Base64.NO_WRAP,
        )
    }

    fun get(name: String): String? {
        val encoded = prefs.getString(name, null) ?: return null
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        return String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)))
    }

    fun hasPin() = prefs.contains("pinHash")

    fun setPin(pin: String) {
        require(
            prefs
                .edit()
                .putString("pinHash", encrypt(pinHash(pin)))
                .remove("pinRecoveryHash")
                .putInt("failures", 0)
                .putLong("blockedUntil", 0)
                .commit()
        ) {
            "Unable to save PIN"
        }
    }

    private fun pinHash(pin: String): String {
        require(pin.matches(Regex("\\d{6,12}"))) { "PIN must contain 6 to 12 digits" }
        val salt = Crypto.random(16)
        val hash =
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
                .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 210000, 256))
                .encoded
        return Base64.encodeToString(salt + hash, Base64.NO_WRAP)
    }

    fun hasRecoveryCode() = prefs.contains("pinRecoveryHash")

    @Synchronized
    fun generateRecoveryCode(pin: String): String {
        require(unlock(pin)) { "Incorrect PIN" }
        val code = newRecoveryCode()
        put("pinRecoveryHash", recoveryHash(code))
        return code
    }

    // Called only during initial PIN setup or after a successful OS biometric prompt.
    @Synchronized
    fun setPinAndRotateRecoveryCode(pin: String): String {
        val hash = pinHash(pin)
        val code = newRecoveryCode()
        require(
            prefs
                .edit()
                .putString("pinHash", encrypt(hash))
                .putString("pinRecoveryHash", encrypt(recoveryHash(code)))
                .putInt("failures", 0)
                .putLong("blockedUntil", 0)
                .commit()
        ) {
            "Unable to save PIN and recovery code"
        }
        return code
    }

    @Synchronized
    fun recoverPin(code: String, newPin: String): String {
        checkBlocked()
        require(newPin.matches(Regex("\\d{6,12}"))) { "PIN must contain 6 to 12 digits" }
        val expected = get("pinRecoveryHash")
        val valid =
            code.length <= 64 &&
                expected != null &&
                MessageDigest.isEqual(expected.toByteArray(), recoveryHash(code).toByteArray())
        if (!valid) {
            recordAttempt(false)
            throw IllegalArgumentException(
                "Invalid recovery code. Use your latest saved code or verify biometrics."
            )
        }
        return setPinAndRotateRecoveryCode(newPin)
    }

    private fun newRecoveryCode() =
        Crypto.random(16).joinToString("") { "%02X".format(it) }.chunked(8).joinToString("-")

    private fun recoveryHash(code: String): String =
        Base64.encodeToString(
            MessageDigest.getInstance("SHA-256")
                .digest(code.trim().replace("-", "").uppercase(Locale.ROOT).toByteArray()),
            Base64.NO_WRAP,
        )

    private fun checkBlocked() {
        require(System.currentTimeMillis() >= prefs.getLong("blockedUntil", 0)) {
            "Too many attempts. Retry after five minutes."
        }
    }

    @Synchronized
    fun unlock(pin: String): Boolean {
        checkBlocked()
        val bytes = Base64.decode(requireNotNull(get("pinHash")), Base64.NO_WRAP)
        val hash =
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
                .generateSecret(
                    PBEKeySpec(pin.toCharArray(), bytes.copyOfRange(0, 16), 210000, 256)
                )
                .encoded
        val valid = MessageDigest.isEqual(bytes.copyOfRange(16, bytes.size), hash)
        recordAttempt(valid)
        return valid
    }

    private fun recordAttempt(valid: Boolean) {
        val attempts = if (valid) 0 else prefs.getInt("failures", 0) + 1
        require(
            prefs
                .edit()
                .putInt("failures", attempts)
                .putLong(
                    "blockedUntil",
                    if (attempts >= 5) System.currentTimeMillis() + 300000 else 0,
                )
                .commit()
        )
    }
}
