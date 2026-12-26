package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class OtpAuthParserTest {

    private val secret = "JBSWY3DPEHPK3PXP"

    private fun expectError(raw: String, messagePart: String) {
        try {
            OtpAuthParser.parse(raw)
            fail("expected IllegalArgumentException for: $raw")
        } catch (e: IllegalArgumentException) {
            assertTrue("got: ${e.message}", e.message!!.contains(messagePart))
        }
    }

    @Test
    fun parsesFullGoogleStyleLink() {
        val p = OtpAuthParser.parse(
            "otpauth://totp/ACME%20Co:john@example.com?secret=HXDMVJECJJWSRB3HWIZR4IFUGFTMXBOZ&issuer=ACME%20Co&algorithm=SHA1&digits=6&period=30",
        )
        assertEquals("totp", p.type)
        assertEquals("ACME Co", p.issuer)
        assertEquals("john@example.com", p.label)
        assertEquals("HXDMVJECJJWSRB3HWIZR4IFUGFTMXBOZ", p.secret)
        assertEquals(OtpAlgorithms.SHA1, p.algorithm)
        assertEquals(6, p.digits)
        assertEquals(30, p.period)
    }

    @Test
    fun parsesLabelColonWithoutIssuerParam() {
        val p = OtpAuthParser.parse("otpauth://totp/GitHub:octocat?secret=$secret")
        assertEquals("GitHub", p.issuer)
        assertEquals("octocat", p.label)
        assertEquals(OtpAlgorithms.SHA1, p.algorithm)
        assertEquals(6, p.digits)
        assertEquals(30, p.period)
    }

    @Test
    fun parsesPlainLabel() {
        val p = OtpAuthParser.parse("otpauth://totp/octocat?secret=$secret")
        assertEquals("", p.issuer)
        assertEquals("octocat", p.label)
    }

    @Test
    fun issuerParamWinsAndStripsDuplicatePrefix() {
        val p = OtpAuthParser.parse("otpauth://totp/ACME%20Co:john@example.com?secret=$secret&issuer=ACME%20Co")
        assertEquals("ACME Co", p.issuer)
        assertEquals("john@example.com", p.label)
    }

    @Test
    fun issuerParamWithoutPrefixInLabel() {
        val p = OtpAuthParser.parse("otpauth://totp/john@example.com?secret=$secret&issuer=ACME")
        assertEquals("ACME", p.issuer)
        assertEquals("john@example.com", p.label)
    }

    @Test
    fun plusSignsInLabelsStayLiteral() {
        val p = OtpAuthParser.parse("otpauth://totp/Example:a+b@example.com?secret=$secret")
        assertEquals("Example", p.issuer)
        assertEquals("a+b@example.com", p.label)
    }

    @Test
    fun secretIsNormalized() {
        val p = OtpAuthParser.parse("otpauth://totp/Example:user?secret=jbsw%20y3dp-ehpk-3pxp%3D%3D")
        assertEquals("JBSWY3DPEHPK3PXP", p.secret)
    }

    @Test
    fun algorithmVariantsNormalize() {
        assertEquals(
            OtpAlgorithms.SHA256,
            OtpAuthParser.parse("otpauth://totp/A:b?secret=$secret&algorithm=sha256").algorithm,
        )
        assertEquals(
            OtpAlgorithms.SHA512,
            OtpAuthParser.parse("otpauth://totp/A:b?secret=$secret&algorithm=SHA-512").algorithm,
        )
        assertEquals(
            OtpAlgorithms.SHA1,
            OtpAuthParser.parse("otpauth://totp/A:b?secret=$secret&algorithm=HMAC-SHA1").algorithm,
        )
    }

    @Test
    fun digitsAndPeriodAreParsedAndValidated() {
        val p = OtpAuthParser.parse("otpauth://totp/A:b?secret=$secret&digits=8&period=60")
        assertEquals(8, p.digits)
        assertEquals(60, p.period)
        expectError("otpauth://totp/A:b?secret=$secret&digits=11", "Digits must be")
        expectError("otpauth://totp/A:b?secret=$secret&digits=four", "Digits must be")
        expectError("otpauth://totp/A:b?secret=$secret&period=0", "Period must be")
        expectError("otpauth://totp/A:b?secret=$secret&period=900", "Period must be")
    }

    @Test
    fun schemeAndTypeAreValidated() {
        expectError("https://example.com", "otpauth://")
        expectError("otpauth://steam/A:b?secret=$secret", "Unsupported otpauth type")
    }

    @Test
    fun missingOrInvalidSecretIsRejected() {
        expectError("otpauth://totp/A:b?issuer=A", "Missing secret")
        expectError("otpauth://totp/A:b?secret=", "Missing secret")
        expectError("otpauth://totp/A:b?secret=not-base32!!", "Base32")
    }

    @Test
    fun unsupportedAlgorithmIsRejected() {
        expectError("otpauth://totp/A:b?secret=$secret&algorithm=MD5", "Unsupported algorithm")
    }

    @Test
    fun extraParametersAreIgnored() {
        val p = OtpAuthParser.parse("otpauth://totp/A:b?secret=$secret&image=https%3A%2F%2Fexample.com%2Flogo.png&foo=bar")
        assertEquals("A", p.issuer)
        assertEquals("b", p.label)
    }

    @Test
    fun malformedPercentEncodingDoesNotCrash() {
        val p = OtpAuthParser.parse("otpauth://totp/ACME:user%ZZ?secret=$secret")
        // Falls back to the raw text for the undecodable label rather than throwing.
        assertEquals("ACME", p.issuer)
        assertEquals("user%ZZ", p.label)
    }

    @Test
    fun emptyQueryParamsFallBackToDefaults() {
        val p = OtpAuthParser.parse("otpauth://totp/A:b?secret=$secret&issuer=&algorithm=&digits=&period=")
        assertEquals("A", p.issuer)
        assertEquals(OtpAlgorithms.SHA1, p.algorithm)
        assertEquals(6, p.digits)
        assertEquals(30, p.period)
    }

    @Test
    fun encodedIssuerIsDecoded() {
        val p = OtpAuthParser.parse("otpauth://totp/ACME%20Co:user?secret=$secret&issuer=ACME%20Co")
        assertEquals("ACME Co", p.issuer)
    }

    @Test
    fun supportsNoLabelPath() {
        val p = OtpAuthParser.parse("otpauth://totp/?secret=$secret&issuer=OnlyIssuer")
        assertEquals("OnlyIssuer", p.issuer)
        assertEquals("", p.label)
        assertEquals(secret, p.secret)
    }

    @Test
    fun leadingAndTrailingWhitespaceIsIgnored() {
        val p = OtpAuthParser.parse("  otpauth://totp/A:b?secret=$secret  ")
        assertEquals("A", p.issuer)
        assertEquals("b", p.label)
    }

    // --- HOTP links (RFC 4226 counter-based) ---

    @Test
    fun parsesHotpLinkWithCounter() {
        val p = OtpAuthParser.parse(
            "otpauth://hotp/ACME%20Co:alice?secret=$secret&issuer=ACME%20Co&counter=7&digits=8&algorithm=SHA256",
        )
        assertEquals("hotp", p.type)
        assertEquals("ACME Co", p.issuer)
        assertEquals("alice", p.label)
        assertEquals(secret, p.secret)
        assertEquals(7L, p.counter)
        assertEquals(8, p.digits)
        assertEquals(OtpAlgorithms.SHA256, p.algorithm)
        assertEquals(30, p.period) // period is unused for HOTP
    }

    @Test
    fun totpLinksIgnoreCounterAndDefaultToZero() {
        val p = OtpAuthParser.parse("otpauth://totp/A:b?secret=$secret&counter=5&period=60")
        assertEquals("totp", p.type)
        assertEquals(0L, p.counter)
        assertEquals(60, p.period)
    }

    @Test
    fun hotpRequiresValidNonNegativeCounter() {
        expectError("otpauth://hotp/A:b?secret=$secret", "missing its counter")
        expectError("otpauth://hotp/A:b?secret=$secret&counter=", "missing its counter")
        expectError("otpauth://hotp/A:b?secret=$secret&counter=abc", "whole number")
        expectError("otpauth://hotp/A:b?secret=$secret&counter=-1", "negative")
        expectError("otpauth://hotp/A:b?secret=$secret&counter=99999999999999999999", "whole number")
        assertEquals(0L, OtpAuthParser.parse("otpauth://hotp/A:b?secret=$secret&counter=0").counter)
        assertEquals(Long.MAX_VALUE, OtpAuthParser.parse("otpauth://hotp/A:b?secret=$secret&counter=9223372036854775807").counter)
        // Period is ignored for HOTP, so a bad/odd period does not reject a HOTP link.
        assertEquals(30, OtpAuthParser.parse("otpauth://hotp/A:b?secret=$secret&counter=2&period=900").period)
    }
}
