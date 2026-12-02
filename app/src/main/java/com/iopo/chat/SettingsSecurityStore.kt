package com.iopo.chat

import android.content.Context
import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class SettingsSecurityStore(context: Context) {
    private val prefs = context.getSharedPreferences("iopo_local_security", Context.MODE_PRIVATE)

    fun hasPin(): Boolean = prefs.contains("pin_hash") && prefs.contains("pin_salt")

    fun setPin(pin: String) {
        require(pin.matches(Regex("[0-9]{6}"))) { "رمز دوم باید دقیقاً ۶ رقم باشد." }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt)
        prefs.edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pin_hash", Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        if (!hasPin() || !pin.matches(Regex("[0-9]{6}"))) return false
        return try {
            val salt = Base64.decode(prefs.getString("pin_salt", "")!!, Base64.NO_WRAP)
            val expected = Base64.decode(prefs.getString("pin_hash", "")!!, Base64.NO_WRAP)
            java.security.MessageDigest.isEqual(expected, derive(pin, salt))
        } catch (_: Exception) { false }
    }

    fun disablePin() {
        prefs.edit().remove("pin_salt").remove("pin_hash").apply()
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally { spec.clearPassword() }
    }
}
