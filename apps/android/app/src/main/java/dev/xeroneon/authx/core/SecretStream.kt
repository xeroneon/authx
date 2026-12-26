package dev.xeroneon.authx.core

import org.bouncycastle.crypto.macs.Poly1305
import org.bouncycastle.crypto.params.KeyParameter
import java.security.MessageDigest

class SecretStreamException(message: String) : Exception(message)

/**
 * Reader for one message of libsodium's `crypto_secretstream_xchacha20poly1305`
 * (the legacy Ente Auth encrypted export is exactly one message with a 24-byte header).
 *
 * Wire format: 24-byte header | encrypted-tag byte | ciphertext (mlen) | Poly1305 MAC (16).
 * This mirrors libsodium's push/pull byte-for-byte (including its non-standard padding of the
 * MAC input); the unit tests verify it against fixtures produced by libsodium (PyNaCl).
 */
object SecretStream {

    const val HEADER_BYTES = 24
    const val ABYTES = 17

    private const val TAG_MESSAGE = 0
    private const val TAG_FINAL = 3

    /**
     * Decrypt a single secretstream message (legacy Ente exports tolerate a missing FINAL tag).
     * Throws [SecretStreamException] on a bad password, bad tag or tampered data.
     */
    fun decrypt(key: ByteArray, header: ByteArray, ciphertext: ByteArray): ByteArray {
        if (key.size != 32) throw SecretStreamException("Key must be 32 bytes")
        if (header.size != HEADER_BYTES) throw SecretStreamException("Invalid secretstream header")
        if (ciphertext.size < ABYTES) throw SecretStreamException("Ciphertext is too short")

        val messageLen = ciphertext.size - ABYTES
        val subkey = ChaCha20.hchacha20(key, header.copyOfRange(0, 16))
        // libsodium state->nonce = [counter(4 LE) | inonce(8)]; counter starts at 1.
        val nonce = ByteArray(12)
        ChaCha20.putLe32(nonce, 0, 1)
        System.arraycopy(header, 16, nonce, 4, 8)

        // Poly1305 one-time key = first 32 bytes of the ic=0 keystream block.
        val polyKey = ChaCha20.block(subkey, nonce, 0).copyOfRange(0, 32)

        // Tag byte is encrypted with the ic=1 block; MAC covers [encTag || ks1[1..63]], ct, lengths.
        val ksTag = ChaCha20.block(subkey, nonce, 1)
        val encTag = ciphertext[0]
        val plainTag = (encTag.toInt() xor ksTag[0].toInt()) and 0xff
        if (plainTag != TAG_MESSAGE && plainTag != TAG_FINAL) {
            throw SecretStreamException("Invalid secretstream tag")
        }

        val poly = Poly1305()
        poly.init(KeyParameter(polyKey))
        val tagBlock = ByteArray(64)
        tagBlock[0] = encTag
        System.arraycopy(ksTag, 1, tagBlock, 1, 63)
        poly.update(tagBlock, 0, 64)
        poly.update(ciphertext, 1, messageLen)
        // libsodium pads with (0x10 - 64 + mlen) & 0xf == mlen & 0xf zero bytes (quirk kept for wire compat).
        val padLen = messageLen and 0x0f
        if (padLen > 0) {
            val zeros = ByteArray(16)
            poly.update(zeros, 0, padLen)
        }
        val lengths = ByteArray(16)
        // first 8 bytes: ad length (0, already zero) — second 8 bytes: 64 + mlen, little-endian
        ChaCha20.putLe64(lengths, 8, (64 + messageLen).toLong())
        poly.update(lengths, 0, 16)
        val computedMac = ByteArray(16)
        poly.doFinal(computedMac, 0)

        val storedMacOffset = 1 + messageLen
        val storedMac = ciphertext.copyOfRange(storedMacOffset, storedMacOffset + 16)
        if (!MessageDigest.isEqual(computedMac, storedMac)) {
            throw SecretStreamException("Incorrect password or damaged data")
        }

        if (messageLen == 0) return ByteArray(0)
        // Message bytes are XORed with the keystream starting at block counter 2.
        return ChaCha20.xorStream(subkey, nonce, 2, ciphertext, 1, messageLen)
    }
}
