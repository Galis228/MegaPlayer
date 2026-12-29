/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.shared.crypto

import kotlin.io.encoding.Base64

expect object DeviceCrypto {
    fun hmacSha256(
        key: ByteArray,
        data: ByteArray,
    ): ByteArray

    fun sha256(data: ByteArray): ByteArray

    fun secureRandomBytes(n: Int): ByteArray
}

fun ByteArray.toBase64(): String = Base64.Default.encode(this)
