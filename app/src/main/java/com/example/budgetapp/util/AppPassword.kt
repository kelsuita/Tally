package com.example.budgetapp.util

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * 应用锁密码存储：使用随机盐 + SHA-256 哈希保存，兼容旧版明文 `app_password` 并在验证成功后自动迁移。
 */
object AppPassword {
    private const val KEY_HASH = "app_password_hash"
    private const val KEY_SALT = "app_password_salt"
    private const val LEGACY_KEY = "app_password"

    private fun prefs(context: Context) =
        context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean {
        val p = prefs(context)
        return !p.getString(KEY_HASH, "").isNullOrEmpty() || !p.getString(LEGACY_KEY, "").isNullOrEmpty()
    }

    fun set(context: Context, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()
        val hash = hash(salt, pin)
        prefs(context).edit()
            .putString(KEY_SALT, salt)
            .putString(KEY_HASH, hash)
            .remove(LEGACY_KEY)
            .apply()
    }

    fun clear(context: Context) {
        prefs(context).edit()
            .remove(KEY_SALT)
            .remove(KEY_HASH)
            .remove(LEGACY_KEY)
            .apply()
    }

    fun verify(context: Context, input: String): Boolean {
        val p = prefs(context)
        val salt = p.getString(KEY_SALT, "").orEmpty()
        val storedHash = p.getString(KEY_HASH, "").orEmpty()
        if (salt.isNotEmpty() && storedHash.isNotEmpty()) {
            val computed = hash(salt, input)
            return MessageDigest.isEqual(
                storedHash.toByteArray(Charsets.UTF_8),
                computed.toByteArray(Charsets.UTF_8),
            )
        }
        val legacy = p.getString(LEGACY_KEY, "").orEmpty()
        if (legacy.isNotEmpty() && legacy == input) {
            set(context, input)
            return true
        }
        return false
    }

    private fun hash(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest((salt + ":" + pin).toByteArray(Charsets.UTF_8))
            .toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
