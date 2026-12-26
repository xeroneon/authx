package dev.xeroneon.authx.core

/**
 * Pure-Kotlin heuristics for the AutofillService: decide whether a text field is asking for
 * an OTP/TOTP code (from AutofillHints, input type, hint/id/description text) and rank the
 * vault's accounts so accounts matching the requesting app appear first.
 */
object OtpFieldMatcher {

    private const val TYPE_MASK_CLASS = 0x0000000f
    private const val TYPE_CLASS_NUMBER = 0x00000002
    private const val TYPE_CLASS_PHONE = 0x00000003

    private val hintTokens = listOf(
        "otp", "totp", "one-time-code", "onetimecode", "one_time_code", "one time code",
        "smsotpcode", "sms_otp_code", "verificationcode", "verification_code",
        "2fa", "mfa", "login code",
    )

    private val excludedHintParts = listOf("creditcard", "cvv", "password")

    private val textSignals = listOf(
        Regex("(?i)(?:^|[^a-z0-9])otp(?:[^a-z0-9]|$)"),
        Regex("(?i)(?:^|[^a-z0-9])totp(?:[^a-z0-9]|$)"),
        Regex("(?i)one[- _]?time"),
        Regex("(?i)(?:^|[^a-z0-9])2fa(?:[^a-z0-9]|$)"),
        Regex("(?i)(?:^|[^a-z0-9])mfa(?:[^a-z0-9]|$)"),
        Regex("(?i)verification (code|pin)"),
        Regex("(?i)verify (code|pin)"),
        Regex("(?i)auth(entication|enticator)? code"),
        Regex("(?i)login code"),
        Regex("(?i)sign[- ]?in code"),
    )

    private val excluded = listOf(
        Regex("(?i)\\bcvv\\b"),
        Regex("(?i)\\bcvc\\b"),
        Regex("(?i)\\bcard\\b"),
        Regex("(?i)password"),
        Regex("(?i)\\bzip\\b"),
        Regex("(?i)postal"),
    )

    /**
     * True when the field looks like an OTP/TOTP entry: an OTP-ish autofill hint, or a
     * numeric field whose hint / resource id / content description mentions a one-time or
     * verification code (and not a card/password/zip field).
     */
    fun isOtpField(
        hints: List<String>,
        inputType: Int,
        hintText: String?,
        idEntry: String?,
        className: String?,
        contentDescription: String?,
        isEditable: Boolean,
    ): Boolean {
        if (!isEditable) return false
        val normalizedHints = hints.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (normalizedHints.any { h -> excludedHintParts.any { h.contains(it) } }) return false
        if (normalizedHints.any { h -> isOtpHint(h) }) return true

        val fieldClass = (className ?: "").lowercase()
        if (fieldClass.contains("password") || fieldClass.contains("checkbox") || fieldClass.contains("button")) return false

        val inputClass = inputType and TYPE_MASK_CLASS
        val numeric = inputClass == TYPE_CLASS_NUMBER || inputClass == TYPE_CLASS_PHONE
        if (!numeric) return false

        val text = listOfNotNull(hintText, idEntry, contentDescription)
            .joinToString(" ")
            .trim()
        if (text.isEmpty()) return false
        if (excluded.any { it.containsMatchIn(text) }) return false
        return textSignals.any { it.containsMatchIn(text) }
    }

    private fun isOtpHint(hint: String): Boolean {
        if (hint in hintTokens) return true
        if (hintTokens.any { token -> token.length >= 3 && hint.contains(token) }) return true
        return textSignals.any { it.containsMatchIn(hint) }
    }

    /**
     * Stable partition: accounts whose issuer/label matches the requesting app's label come
     * first (input order preserved within each group). Blank/short labels return the input.
     */
    fun rankAccountsForApp(accounts: List<VaultAccount>, appLabel: String?): List<VaultAccount> {
        val label = appLabel?.trim()?.lowercase().orEmpty()
        if (label.length < 2) return accounts
        val (matched, rest) = accounts.partition { account -> matchesApp(account, label) }
        return matched + rest
    }

    private fun matchesApp(account: VaultAccount, label: String): Boolean {
        val issuer = account.issuer.trim().lowercase()
        val accountLabel = account.label.trim().lowercase()
        if (issuer.length >= 2 && (issuer.contains(label) || label.contains(issuer))) return true
        if (accountLabel.length >= 2 && label.contains(accountLabel)) return true
        return false
    }
}
