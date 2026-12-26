package dev.xeroneon.authx.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BiometricBlobCodecTest {

    private val salt = "c2FsdHktc2FsdHktc2FsdA=="
    private val iv = ByteArray(12) { it.toByte() }
    private val ciphertext = ByteArray(32 + 16) { (it * 3).toByte() }

    @Test
    fun roundTrip() {
        val json = BiometricBlobCodec.encode(salt, iv, ciphertext)
        val decoded = BiometricBlobCodec.decode(json)
        assertEquals(salt, decoded.salt)
        assertArrayEquals(iv, decoded.iv)
        assertArrayEquals(ciphertext, decoded.ciphertext)
    }

    @Test
    fun encodeRejectsBadShapes() {
        try {
            BiometricBlobCodec.encode("", iv, ciphertext)
            fail("blank salt accepted")
        } catch (_: IllegalArgumentException) {
        }
        try {
            BiometricBlobCodec.encode(salt, ByteArray(8), ciphertext)
            fail("short iv accepted")
        } catch (_: IllegalArgumentException) {
        }
        try {
            BiometricBlobCodec.encode(salt, iv, ByteArray(10))
            fail("short ciphertext accepted")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun decodeRejectsGarbage() {
        try {
            BiometricBlobCodec.decode("not json at all")
            fail("garbage accepted")
        } catch (e: BiometricBlobException) {
            assertTrue(e.message!!.isNotBlank())
        }
    }

    @Test
    fun decodeRejectsUnknownVersion() {
        val json = """{"version":2,"salt":"$salt","iv":"${b64(iv)}","ciphertext":"${b64(ciphertext)}"}"""
        try {
            BiometricBlobCodec.decode(json)
            fail("version 2 accepted")
        } catch (_: BiometricBlobException) {
        }
    }

    @Test
    fun decodeRejectsBlankSaltAndBadBase64() {
        val blankSalt = """{"version":1,"salt":"  ","iv":"${b64(iv)}","ciphertext":"${b64(ciphertext)}"}"""
        try {
            BiometricBlobCodec.decode(blankSalt)
            fail("blank salt accepted")
        } catch (_: BiometricBlobException) {
        }
        val badB64 = """{"version":1,"salt":"$salt","iv":"!!!not-base64!!!","ciphertext":"${b64(ciphertext)}"}"""
        try {
            BiometricBlobCodec.decode(badB64)
            fail("bad base64 accepted")
        } catch (_: BiometricBlobException) {
        }
    }

    @Test
    fun decodeRejectsShortIvAndShortCiphertext() {
        val shortIv = """{"version":1,"salt":"$salt","iv":"${b64(ByteArray(4))}","ciphertext":"${b64(ciphertext)}"}"""
        try {
            BiometricBlobCodec.decode(shortIv)
            fail("short iv accepted")
        } catch (_: BiometricBlobException) {
        }
        val shortCt = """{"version":1,"salt":"$salt","iv":"${b64(iv)}","ciphertext":"${b64(ByteArray(15))}"}"""
        try {
            BiometricBlobCodec.decode(shortCt)
            fail("short ciphertext accepted")
        } catch (_: BiometricBlobException) {
        }
    }

    @Test
    fun ciphertextWithOnlyTagIsAccepted() {
        val json = BiometricBlobCodec.encode(salt, iv, ByteArray(16))
        val decoded = BiometricBlobCodec.decode(json)
        assertEquals(16, decoded.ciphertext.size)
    }

    private fun b64(bytes: ByteArray): String = java.util.Base64.getEncoder().encodeToString(bytes)
}
