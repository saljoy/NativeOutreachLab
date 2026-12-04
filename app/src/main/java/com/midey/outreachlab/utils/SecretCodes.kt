package com.midey.outreachlab.utils

import java.security.MessageDigest

object SecretCodes {
    const val BCC_UNLOCK_PIN = "252525"
    const val RESET_CHALLENGE_TARGET = 1000
    const val STATS_RESET_PIN_HASH = "42bd76aeae0f29e8fc2dec254e67b42b34f448a755af7688bc0de66344bebbba"
    const val STATS_EDIT_CODE_HASH = "143dc7e88b57bccd81fe4f821c6137d24e602e352c81f07ac149f12e8168a92f"
    const val OWNER_CODE_HASH = "7239fced24ca58f12de7127f46e1b1e304c1aa368a2d6c7ee1de8e0f4c10032d"

    // Obfuscated salted SHA-256 digest of the default app gate passcode (never stored as plaintext)
    private const val MASK = 0x5A
    private val SALT_XOR = intArrayOf(55, 51, 62, 63, 35, 5, 53, 54, 5, 44, 104, 5, 61, 59, 46, 63)
    private val DEFAULT_HASH_XOR = intArrayOf(
        16, 246, 171, 59, 81, 252, 50, 87, 44, 208, 43, 169, 77, 227, 204, 119,
        238, 217, 149, 11, 254, 101, 164, 91, 155, 158, 219, 45, 53, 129, 183, 20
    )

    private fun decodeSalt(): String {
        val bytes = ByteArray(SALT_XOR.size) { i -> (SALT_XOR[i] xor MASK).toByte() }
        return String(bytes, Charsets.UTF_8)
    }

    fun hashPin(pin: String): String {
        val salted = "${decodeSalt()}:${pin.trim()}"
        return sha256Hex(salted)
    }

    fun verifyPin(enteredPin: String, customPinHash: String): Boolean {
        val clean = enteredPin.trim()
        if (clean.isEmpty()) return false
        val enteredBytes = sha256Bytes("${decodeSalt()}:$clean")
        if (customPinHash.isNotBlank()) {
            val expectedBytes = hexToBytes(customPinHash)
            if (expectedBytes != null) {
                return MessageDigest.isEqual(enteredBytes, expectedBytes)
            }
        }
        val defaultBytes = ByteArray(DEFAULT_HASH_XOR.size) { i -> (DEFAULT_HASH_XOR[i] xor MASK).toByte() }
        return MessageDigest.isEqual(enteredBytes, defaultBytes)
    }

    fun sha256Bytes(input: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))

    fun sha256Hex(input: String): String =
        sha256Bytes(input).joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return runCatching {
            ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        }.getOrNull()
    }

    enum class AnalyticsGateAction {
        NONE,
        UNLOCK_BCC,
        OPEN_OWNER_MODE,
        OPEN_EDIT_ANALYTICS,
        WIPE_ANALYTICS
    }

    fun evaluateCode(input: String): AnalyticsGateAction {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return AnalyticsGateAction.NONE
        if (trimmed == BCC_UNLOCK_PIN) return AnalyticsGateAction.UNLOCK_BCC
        val hash = sha256Hex(trimmed)
        return when (hash) {
            OWNER_CODE_HASH -> AnalyticsGateAction.OPEN_OWNER_MODE
            STATS_EDIT_CODE_HASH -> AnalyticsGateAction.OPEN_EDIT_ANALYTICS
            STATS_RESET_PIN_HASH -> AnalyticsGateAction.WIPE_ANALYTICS
            else -> AnalyticsGateAction.NONE
        }
    }
}
