package com.example.simplebutton.security

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Salted SHA-256 verification for developer menu access, matching the
 * lornshill.com website (`src/utils/devAuth.ts`) without storing the
 * passcode in plaintext in the APK.
 */
object DevAuth {

    const val DEV_PASS_SALT = "lornshill-dev-v2:"
    const val DEV_PASS_HASH = "c7fb545da00cef0aa854d5a2d8ba87650c65bbfb6747ad4ffa5086c11e03e30b"

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(StandardCharsets.UTF_8))
        val chars = CharArray(bytes.size * 2)
        val hexDigits = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = hexDigits[v ushr 4]
            chars[i * 2 + 1] = hexDigits[v and 0x0F]
        }
        return String(chars)
    }

    fun verifyDevPassword(password: String): Boolean {
        val computed = sha256Hex(DEV_PASS_SALT + password.trim())
        return MessageDigest.isEqual(
            computed.toByteArray(StandardCharsets.UTF_8),
            DEV_PASS_HASH.toByteArray(StandardCharsets.UTF_8)
        )
    }
}
