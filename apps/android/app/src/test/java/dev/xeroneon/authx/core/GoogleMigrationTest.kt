package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.Base64

class GoogleMigrationTest {

    // --- tiny protobuf encoder used only to build test fixtures ---

    private fun varint(value: Long): ByteArray {
        val out = ByteArrayOutputStream()
        var v = value
        while (true) {
            if (v and 0x7fL.inv() == 0L) {
                out.write(v.toInt())
                return out.toByteArray()
            }
            out.write(((v and 0x7fL) or 0x80L).toInt())
            v = v ushr 7
        }
    }

    private fun bytesField(field: Int, value: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(varint(((field shl 3) or 2).toLong()))
        out.write(varint(value.size.toLong()))
        out.write(value)
        return out.toByteArray()
    }

    private fun stringField(field: Int, value: String): ByteArray =
        bytesField(field, value.toByteArray(Charsets.UTF_8))

    private fun varintField(field: Int, value: Long): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(varint(((field shl 3) or 0).toLong()))
        out.write(varint(value))
        return out.toByteArray()
    }

    private fun otp(
        secret: ByteArray,
        name: String? = null,
        issuer: String? = null,
        algorithm: Long? = null,
        digits: Long? = null,
        type: Long? = null,
        counter: Long? = null,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(bytesField(1, secret))
        if (name != null) out.write(stringField(2, name))
        if (issuer != null) out.write(stringField(3, issuer))
        if (algorithm != null) out.write(varintField(4, algorithm))
        if (digits != null) out.write(varintField(5, digits))
        if (type != null) out.write(varintField(6, type))
        if (counter != null) out.write(varintField(7, counter))
        return out.toByteArray()
    }

    private fun payload(vararg entries: ByteArray): String {
        val out = ByteArrayOutputStream()
        for (entry in entries) out.write(bytesField(1, entry))
        out.write(varintField(2, 1)) // version
        out.write(varintField(3, 1)) // batch_size
        out.write(varintField(4, 0)) // batch_index
        out.write(varintField(5, 999)) // batch_id
        val raw = out.toByteArray()
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
        return "otpauth-migration://offline?data=" + URLEncoder.encode(encoded, "UTF-8")
    }

    private val secretBytes = Base32.decode("JBSWY3DPEHPK3PXP")
    private val rfcSecret = "12345678901234567890".toByteArray(Charsets.US_ASCII)

    @Test
    fun detectsMigrationUri() {
        assertTrue(GoogleMigration.isMigrationUri("otpauth-migration://offline?data=abc"))
        assertTrue(GoogleMigration.isMigrationUri("  OTPAUTH-MIGRATION://offline?data=abc"))
        assertFalse(GoogleMigration.isMigrationUri("otpauth://totp/A:b?secret=ABC"))
        assertFalse(GoogleMigration.isMigrationUri("https://example.com"))
    }

    @Test
    fun parsesTotpAndHotpWithAlgorithmsDigitsAndNames() {
        val uri = payload(
            otp(
                secret = secretBytes,
                name = "octocat",
                issuer = "GitHub",
                algorithm = 1, // SHA1
                digits = 1, // six
                type = 2, // TOTP
            ),
            otp(
                secret = rfcSecret,
                name = "HOTP Co:alice",
                issuer = "HOTP Co",
                algorithm = 3, // SHA256
                digits = 2, // eight
                type = 1, // HOTP
                counter = 7,
            ),
            otp(
                secret = rfcSecret,
                name = "",
                issuer = "Issuer only",
                algorithm = 4, // SHA512
                digits = 1,
                type = 2,
            ),
        )
        val result = GoogleMigration.parse(uri)
        assertEquals(0, result.skipped)
        assertEquals(3, result.params.size)

        val totp = result.params[0]
        assertEquals("totp", totp.type)
        assertEquals("GitHub", totp.issuer)
        assertEquals("octocat", totp.label)
        assertEquals("JBSWY3DPEHPK3PXP", totp.secret)
        assertEquals(OtpAlgorithms.SHA1, totp.algorithm)
        assertEquals(6, totp.digits)
        assertEquals(30, totp.period)
        assertEquals(0L, totp.counter)

        val hotp = result.params[1]
        assertEquals("hotp", hotp.type)
        assertEquals("HOTP Co", hotp.issuer)
        assertEquals("alice", hotp.label)
        assertEquals(8, hotp.digits)
        assertEquals(OtpAlgorithms.SHA256, hotp.algorithm)
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", hotp.secret)
        assertEquals(7L, hotp.counter)

        val sha512 = result.params[2]
        assertEquals("", sha512.label)
        assertEquals("Issuer only", sha512.issuer)
        assertEquals(OtpAlgorithms.SHA512, sha512.algorithm)
    }

    @Test
    fun skipsUnsupportedAlgorithmAndTypeButKeepsTheRest() {
        val uri = payload(
            otp(secretBytes, name = "ok", issuer = "Good", algorithm = 1, digits = 1, type = 2),
            otp(secretBytes, name = "md5", issuer = "Bad", algorithm = 5, digits = 1, type = 2),
            otp(secretBytes, name = "sha224", issuer = "Bad", algorithm = 2, digits = 1, type = 2),
            otp(secretBytes, name = "weird-digit", issuer = "Bad", digits = 9, type = 2),
            otp(secretBytes, name = "weird-type", issuer = "Bad", type = 9),
            otp(ByteArray(0), name = "empty-secret", issuer = "Bad", type = 2),
        )
        val result = GoogleMigration.parse(uri)
        assertEquals(1, result.params.size)
        assertEquals(5, result.skipped)
        assertEquals("ok", result.params[0].label)
    }

    @Test
    fun acceptsStandardBase64AndPaddedData() {
        // Build manually with standard base64 + padding.
        val entry = otp(secretBytes, name = "user", issuer = "Example", algorithm = 1, digits = 1, type = 2)
        val raw = bytesField(1, entry)
        val encoded = Base64.getEncoder().encodeToString(raw) // includes '=' padding
        val uri = "otpauth-migration://offline?data=" + URLEncoder.encode(encoded, "UTF-8")
        val result = GoogleMigration.parse(uri)
        assertEquals(1, result.params.size)
        assertEquals("user", result.params[0].label)
    }

    @Test
    fun unknownProtobufFieldsAreSkipped() {
        val entry = otp(secretBytes, name = "user", issuer = "Example", algorithm = 1, digits = 1, type = 2)
        val out = ByteArrayOutputStream()
        out.write(bytesField(1, entry))
        out.write(varintField(6, 1234)) // unknown varint field
        out.write(stringField(7, "ignored")) // unknown bytes field
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
        val uri = "otpauth-migration://offline?data=" + encoded
        assertEquals(1, GoogleMigration.parse(uri).params.size)
    }

    @Test
    fun rejectsMalformedInputsWithIllegalArgumentException() {
        val cases = listOf(
            "otpauth://totp/A:b?secret=ABC",
            "otpauth-migration://offline",
            "otpauth-migration://offline?data=",
            "otpauth-migration://offline?data=!!!!",
            "otpauth-migration://offline?data=" + Base64.getUrlEncoder().encodeToString(byteArrayOf(0x08)),
            "otpauth-migration://offline?data=" + Base64.getUrlEncoder().encodeToString(byteArrayOf(0x0a, 0x7f)),
            "otpauth-migration://offline?data=" + Base64.getUrlEncoder().encodeToString(ByteArray(4)),
            "otpauth-migration://offline?data=" + "A".repeat(200_001),
        )
        for (input in cases) {
            try {
                GoogleMigration.parse(input)
                fail("Expected IllegalArgumentException for: ${input.take(60)}")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message!!.isNotBlank())
            }
        }
    }

    @Test
    fun parsesAllSupportedAlgorithmsAndDefaults() {
        val uri = payload(
            otp(secretBytes, name = "defaults"), // unspecified algorithm/digits/type
            otp(secretBytes, name = "sha256", algorithm = 3, digits = 1, type = 2),
            otp(secretBytes, name = "sha512", algorithm = 4, digits = 2, type = 2),
        )
        val result = GoogleMigration.parse(uri)
        assertEquals(3, result.params.size)
        assertEquals(OtpAlgorithms.SHA1, result.params[0].algorithm)
        assertEquals(6, result.params[0].digits)
        assertEquals("totp", result.params[0].type)
        assertEquals(OtpAlgorithms.SHA256, result.params[1].algorithm)
        assertEquals(OtpAlgorithms.SHA512, result.params[2].algorithm)
        assertEquals(8, result.params[2].digits)
    }
}
