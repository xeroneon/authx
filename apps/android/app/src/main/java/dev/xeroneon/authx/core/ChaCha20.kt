package dev.xeroneon.authx.core

/**
 * Minimal ChaCha20 (RFC 8439) + HChaCha20 primitives in pure Kotlin.
 * Used only by [SecretStream] to read Ente Auth's legacy encrypted exports, which are
 * libsodium `crypto_secretstream_xchacha20poly1305` blobs. No Android dependencies.
 */
internal object ChaCha20 {

    private const val SIGMA0 = 0x61707865
    private const val SIGMA1 = 0x3320646e
    private const val SIGMA2 = 0x79622d32
    private const val SIGMA3 = 0x6b206574

    fun le32(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xff) or
            ((b[off + 1].toInt() and 0xff) shl 8) or
            ((b[off + 2].toInt() and 0xff) shl 16) or
            ((b[off + 3].toInt() and 0xff) shl 24)

    fun putLe32(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xff).toByte()
        b[off + 1] = ((v ushr 8) and 0xff).toByte()
        b[off + 2] = ((v ushr 16) and 0xff).toByte()
        b[off + 3] = ((v ushr 24) and 0xff).toByte()
    }

    fun putLe64(b: ByteArray, off: Int, v: Long) {
        for (i in 0 until 8) {
            b[off + i] = ((v ushr (8 * i)) and 0xff).toByte()
        }
    }

    private fun quarterRound(x: IntArray, a: Int, b: Int, c: Int, d: Int) {
        x[a] += x[b]
        x[d] = Integer.rotateLeft(x[d] xor x[a], 16)
        x[c] += x[d]
        x[b] = Integer.rotateLeft(x[b] xor x[c], 12)
        x[a] += x[b]
        x[d] = Integer.rotateLeft(x[d] xor x[a], 8)
        x[c] += x[d]
        x[b] = Integer.rotateLeft(x[b] xor x[c], 7)
    }

    private fun rounds(x: IntArray) {
        repeat(10) {
            quarterRound(x, 0, 4, 8, 12)
            quarterRound(x, 1, 5, 9, 13)
            quarterRound(x, 2, 6, 10, 14)
            quarterRound(x, 3, 7, 11, 15)
            quarterRound(x, 0, 5, 10, 15)
            quarterRound(x, 1, 6, 11, 12)
            quarterRound(x, 2, 7, 8, 13)
            quarterRound(x, 3, 4, 9, 14)
        }
    }

    /** One 64-byte ChaCha20 keystream block (12-byte IETF nonce, 32-bit block counter). */
    fun block(key: ByteArray, nonce12: ByteArray, counter: Int): ByteArray {
        require(key.size == 32) { "key must be 32 bytes" }
        require(nonce12.size == 12) { "nonce must be 12 bytes" }
        val state = IntArray(16)
        state[0] = SIGMA0
        state[1] = SIGMA1
        state[2] = SIGMA2
        state[3] = SIGMA3
        for (i in 0 until 8) state[4 + i] = le32(key, i * 4)
        state[12] = counter
        for (i in 0 until 3) state[13 + i] = le32(nonce12, i * 4)
        val x = state.copyOf()
        rounds(x)
        val out = ByteArray(64)
        for (i in 0 until 16) putLe32(out, i * 4, x[i] + state[i])
        return out
    }

    /** HChaCha20: 32-byte key + 16-byte input -> 32-byte subkey. */
    fun hchacha20(key: ByteArray, input16: ByteArray): ByteArray {
        require(key.size == 32) { "key must be 32 bytes" }
        require(input16.size == 16) { "input must be 16 bytes" }
        val x = IntArray(16)
        x[0] = SIGMA0
        x[1] = SIGMA1
        x[2] = SIGMA2
        x[3] = SIGMA3
        for (i in 0 until 8) x[4 + i] = le32(key, i * 4)
        for (i in 0 until 4) x[12 + i] = le32(input16, i * 4)
        rounds(x)
        val out = ByteArray(32)
        putLe32(out, 0, x[0])
        putLe32(out, 4, x[1])
        putLe32(out, 8, x[2])
        putLe32(out, 12, x[3])
        putLe32(out, 16, x[12])
        putLe32(out, 20, x[13])
        putLe32(out, 24, x[14])
        putLe32(out, 28, x[15])
        return out
    }

    /** XOR [length] bytes of [input] (starting at [offset]) with the keystream from [initialCounter]. */
    fun xorStream(
        key: ByteArray,
        nonce12: ByteArray,
        initialCounter: Int,
        input: ByteArray,
        offset: Int,
        length: Int,
    ): ByteArray {
        val out = ByteArray(length)
        var counter = initialCounter
        var pos = 0
        while (pos < length) {
            val ks = block(key, nonce12, counter)
            val n = minOf(64, length - pos)
            for (i in 0 until n) {
                out[pos + i] = (input[offset + pos + i].toInt() xor ks[i].toInt()).toByte()
            }
            pos += n
            counter += 1
        }
        return out
    }
}
