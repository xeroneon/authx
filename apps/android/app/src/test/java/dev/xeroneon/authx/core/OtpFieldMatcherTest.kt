package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpFieldMatcherTest {

    private val num = 0x00000002 // TYPE_CLASS_NUMBER
    private val text = 0x00000001 // TYPE_CLASS_TEXT

    @Test
    fun autofillHintOtpIsDetectedRegardlessOfInputType() {
        assertTrue(OtpFieldMatcher.isOtpField(listOf("smsOTPCode"), text, null, null, "EditText", null, true))
        assertTrue(OtpFieldMatcher.isOtpField(listOf("oneTimeCode"), text, null, null, "EditText", null, true))
        assertTrue(OtpFieldMatcher.isOtpField(listOf("otp"), num, null, null, "EditText", null, true))
        assertTrue(OtpFieldMatcher.isOtpField(listOf("2fa"), num, "Code", null, "EditText", null, true))
    }

    @Test
    fun hintInTextAndIdIsDetectedForNumericFields() {
        assertTrue(OtpFieldMatcher.isOtpField(emptyList(), num, "Verification code", null, "EditText", null, true))
        assertTrue(OtpFieldMatcher.isOtpField(emptyList(), num, null, "otp_input", "EditText", null, true))
        assertTrue(OtpFieldMatcher.isOtpField(emptyList(), num, null, "et_code", "EditText", "6-digit authenticator code", true))
        assertTrue(OtpFieldMatcher.isOtpField(emptyList(), num, "2FA code", null, "EditText", null, true))
        assertTrue(OtpFieldMatcher.isOtpField(emptyList(), 0x00000003, "One-time code", null, "EditText", null, true))
    }

    @Test
    fun nonNumericFieldsWithoutHintAreIgnored() {
        assertFalse(OtpFieldMatcher.isOtpField(emptyList(), text, "Verification code", null, "EditText", null, true))
        assertFalse(OtpFieldMatcher.isOtpField(emptyList(), num, "Phone number", null, "EditText", null, true))
        assertFalse(OtpFieldMatcher.isOtpField(emptyList(), num, null, null, "EditText", null, true))
    }

    @Test
    fun excludedFieldsAreNotOtp() {
        assertFalse(OtpFieldMatcher.isOtpField(emptyList(), num, "CVV", null, "EditText", null, true))
        assertFalse(OtpFieldMatcher.isOtpField(emptyList(), num, "Card security code", null, "EditText", null, true))
        assertFalse(OtpFieldMatcher.isOtpField(emptyList(), num, null, "password_field", "EditText", null, true))
        assertFalse(OtpFieldMatcher.isOtpField(emptyList(), num, "Zip code", null, "EditText", null, true))
        assertFalse(OtpFieldMatcher.isOtpField(listOf("creditCardSecurityCode"), text, null, null, "EditText", null, true))
    }

    @Test
    fun nonEditableAndNonTextViewsAreIgnored() {
        assertFalse(OtpFieldMatcher.isOtpField(listOf("otp"), num, "OTP", "otp", "EditText", null, isEditable = false))
        assertFalse(OtpFieldMatcher.isOtpField(emptyList(), num, "Verification code", null, "android.widget.Button", null, true))
        assertFalse(OtpFieldMatcher.isOtpField(emptyList(), num, "Verification code", null, "android.widget.CheckBox", null, true))
    }

    private fun acc(id: String, issuer: String, label: String = "") = VaultAccount(
        id = id, issuer = issuer, label = label, secret = "JBSWY3DPEHPK3PXP",
    )

    @Test
    fun rankPlacesMatchingAppFirstAndKeepsOrderOtherwise() {
        val accounts = listOf(
            acc("1", "ACME Co"),
            acc("2", "GitHub", "octocat"),
            acc("3", "Google"),
            acc("4", "GitHub Enterprise"),
            acc("5", "Steam"),
        )
        val ranked = OtpFieldMatcher.rankAccountsForApp(accounts, "GitHub")
        assertEquals(listOf("2", "4", "1", "3", "5"), ranked.map { it.id })

        val ranked2 = OtpFieldMatcher.rankAccountsForApp(accounts, "Google Play Services")
        assertEquals(listOf("3", "1", "2", "4", "5"), ranked2.map { it.id })
    }

    @Test
    fun rankMatchesAccountLabelInsideAppLabel() {
        val accounts = listOf(acc("1", "ACME Co"), acc("2", "Some Service", "octocat"))
        val ranked = OtpFieldMatcher.rankAccountsForApp(accounts, "octocat")
        assertEquals(listOf("2", "1"), ranked.map { it.id })
    }

    @Test
    fun rankWithoutUsableLabelReturnsInputUnchanged() {
        val accounts = listOf(acc("1", "B"), acc("2", "A"))
        assertEquals(accounts, OtpFieldMatcher.rankAccountsForApp(accounts, null))
        assertEquals(accounts, OtpFieldMatcher.rankAccountsForApp(accounts, "  "))
        assertEquals(accounts, OtpFieldMatcher.rankAccountsForApp(accounts, "x"))
    }

    @Test
    fun rankDoesNotLoopOnSingleLetterIssuers() {
        val accounts = listOf(acc("1", "X"), acc("2", "Apple"))
        // label "xero" must not match issuer "X" (issuer shorter than 2 chars is skipped)
        val ranked = OtpFieldMatcher.rankAccountsForApp(accounts, "Xero")
        assertEquals(listOf("1", "2"), ranked.map { it.id })
    }
}
