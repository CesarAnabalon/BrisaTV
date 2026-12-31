package com.brisatv.core.domain

import java.security.MessageDigest

private const val HEX = "0123456789abcdef"
private const val ID_BYTES = 8

internal fun stableId(vararg parts: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(parts.joinToString("\u0000").toByteArray())
    return buildString(ID_BYTES * 2) {
        for (index in 0 until ID_BYTES) {
            val byte = digest[index].toInt() and 0xff
            append(HEX[byte shr 4]).append(HEX[byte and 0xf])
        }
    }
}
