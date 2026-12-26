package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportsTest {

    private val secret = "JBSWY3DPEHPK3PXP"

    // --- ImportDetector ---

    @Test
    fun detectsImportKinds() {
        assertEquals(ImportKind.OtpAuthText, ImportDetector.detect("otpauth://totp/A:b?secret=$secret"))
        assertEquals(ImportKind.OtpAuthText, ImportDetector.detect("line1\nline2 otpauth://totp/A:b?secret=$secret\n"))
        assertEquals(ImportKind.Unknown, ImportDetector.detect("just some random text"))
        assertEquals(ImportKind.Unknown, ImportDetector.detect("{\"hello\":\"world\"}"))
        assertEquals(ImportKind.Unknown, ImportDetector.detect(""))
        assertEquals(
            ImportKind.EnteEncrypted,
            ImportDetector.detect("""{"version":1,"kdfParams":{},"encryptedData":"x","encryptionNonce":"y"}"""),
        )
    }

    // --- OtpAuthTextParser ---

    @Test
    fun parsesNewlineAndCommaSeparatedUris() {
        val text = "otpauth://totp/GitHub:octocat?secret=$secret&issuer=GitHub\n" +
            "otpauth://totp/ACME:jane?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=ACME&digits=8," +
            "otpauth://totp/CRLF:user?secret=$secret\r\n\n"
        val result = OtpAuthTextParser.parseMany(text)
        assertEquals(3, result.params.size)
        assertEquals(0, result.skipped)
        assertEquals(listOf("GitHub", "ACME", "CRLF"), result.params.map { it.issuer })
        assertEquals(8, result.params[1].digits)
    }

    @Test
    fun parsesEnteHtmlExportWithAmpersands() {
        val html = "<html><body><a href=\"otpauth://totp/ACME%20Co:john@example.com?secret=$secret&amp;issuer=ACME%20Co&amp;digits=6\">x</a></body></html>"
        val result = OtpAuthTextParser.parseMany(html)
        assertEquals(1, result.params.size)
        assertEquals("ACME Co", result.params[0].issuer)
        assertEquals("john@example.com", result.params[0].label)
    }

    @Test
    fun countsInvalidUrisAsSkippedWithoutFailing() {
        val text = "otpauth://totp/Good:one?secret=$secret\n" +
            "otpauth://hotp/Unsupported:two?secret=$secret\n" +
            "otpauth://totp/MissingSecret:three?issuer=X\n" +
            "otpauth://totp/Good:four?secret=$secret"
        val result = OtpAuthTextParser.parseMany(text)
        assertEquals(2, result.params.size)
        assertEquals(2, result.skipped)
        assertEquals(listOf("one", "four"), result.params.map { it.label })
    }

    @Test
    fun ignoresTrailingPunctuationAndQuotesInUris() {
        val text = "Take this code: \"otpauth://totp/A:b?secret=$secret\". And (otpauth://totp/C:d?secret=$secret);"
        val result = OtpAuthTextParser.parseMany(text)
        assertEquals(2, result.params.size)
        assertEquals(listOf("b", "d"), result.params.map { it.label })
    }

    @Test
    fun handlesEmptyText() {
        val result = OtpAuthTextParser.parseMany("")
        assertTrue(result.params.isEmpty())
        assertEquals(0, result.skipped)
    }

    // --- OtpAuthExporter ---

    @Test
    fun exporterRoundTripsAccounts() {
        val accounts = listOf(
            VaultAccount(id = "1", issuer = "GitHub", label = "octocat", secret = secret),
            VaultAccount(id = "2", issuer = "ACME Co", label = "john@example.com", secret = "HXDMVJECJJWSRB3HWIZR4IFUGFTMXBOZ", algorithm = OtpAlgorithms.SHA256, digits = 8, period = 60),
            VaultAccount(id = "3", issuer = "", label = "alice+tag@example.com", secret = secret, algorithm = OtpAlgorithms.SHA512),
        )
        val text = OtpAuthExporter.export(accounts)
        assertEquals(3, text.lines().filter { it.isNotBlank() }.size)
        val parsed = OtpAuthTextParser.parseMany(text)
        assertEquals(0, parsed.skipped)
        assertEquals(3, parsed.params.size)

        val p0 = parsed.params[0]
        assertEquals("GitHub", p0.issuer)
        assertEquals("octocat", p0.label)
        assertEquals(secret, p0.secret)
        assertEquals(OtpAlgorithms.SHA1, p0.algorithm)
        assertEquals(6, p0.digits)
        assertEquals(30, p0.period)

        val p1 = parsed.params[1]
        assertEquals("ACME Co", p1.issuer)
        assertEquals("john@example.com", p1.label)
        assertEquals(OtpAlgorithms.SHA256, p1.algorithm)
        assertEquals(8, p1.digits)
        assertEquals(60, p1.period)

        val p2 = parsed.params[2]
        assertEquals("", p2.issuer)
        assertEquals("alice+tag@example.com", p2.label)
        assertEquals(OtpAlgorithms.SHA512, p2.algorithm)
    }

    @Test
    fun exporterHandlesEdgeNames() {
        val empty = VaultAccount(id = "x", issuer = "", label = "", secret = secret)
        val line = OtpAuthExporter.exportLine(empty)
        assertTrue(line.startsWith("otpauth://totp/Account?secret=$secret"))
        val back = OtpAuthParser.parse(line)
        assertEquals("", back.issuer)
        assertEquals("Account", back.label)

        val unicode = VaultAccount(id = "y", issuer = "Ünïcode & Co", label = "a b", secret = secret)
        val parsed = OtpAuthParser.parse(OtpAuthExporter.exportLine(unicode))
        assertEquals("Ünïcode & Co", parsed.issuer)
        assertEquals("a b", parsed.label)
        assertEquals(OtpAuthExporter.export(emptyList()), "")
    }

    // --- mergeAccounts ---

    @Test
    fun mergeIntoEmptyVaultImportsEverything() {
        val incoming = listOf(
            VaultAccount(id = "i1", issuer = "A", label = "one", secret = secret, createdAt = 0),
            VaultAccount(id = "i2", issuer = "B", label = "two", secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", createdAt = 77),
        )
        val result = mergeAccounts(emptyList(), incoming, nowMillis = 555)
        assertEquals(2, result.imported)
        assertEquals(0, result.skippedDuplicates)
        assertEquals(listOf("i1", "i2"), result.accounts.map { it.id })
        assertEquals(555L, result.accounts[0].createdAt)
        assertEquals(77L, result.accounts[1].createdAt)
    }

    @Test
    fun mergeSkipsDuplicatesCaseInsensitively() {
        val existing = listOf(VaultAccount(id = "e1", issuer = "GitHub", label = "octocat", secret = secret))
        val incoming = listOf(
            VaultAccount(id = "n1", issuer = " github ", label = "OCTOCAT", secret = secret.lowercase()),
            VaultAccount(id = "n2", issuer = "GitHub", label = "other", secret = secret),
            VaultAccount(id = "n3", issuer = "GitHub", label = "octocat", secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"),
        )
        val result = mergeAccounts(existing, incoming, nowMillis = 1)
        assertEquals(2, result.imported)
        assertEquals(1, result.skippedDuplicates)
        assertEquals(listOf("e1", "n2", "n3"), result.accounts.map { it.id })
    }

    @Test
    fun mergeRegeneratesConflictingOrBlankIds() {
        val existing = listOf(VaultAccount(id = "same", issuer = "A", label = "one", secret = secret))
        val incoming = listOf(
            VaultAccount(id = "same", issuer = "B", label = "two", secret = secret),
            VaultAccount(id = "", issuer = "C", label = "three", secret = secret),
        )
        var counter = 0
        val result = mergeAccounts(existing, incoming, nowMillis = 1, newId = { "gen-${++counter}" })
        assertEquals(3, result.accounts.size)
        assertEquals(listOf("same", "gen-1", "gen-2"), result.accounts.map { it.id })
    }

    @Test
    fun accountFromParamsMapsEveryField() {
        val params = OtpAuthParams("totp", "ACME", "jane", secret, OtpAlgorithms.SHA512, 8, 60)
        val account = accountFromParams(params, nowMillis = 42, id = "fixed-id")
        assertEquals(VaultAccount("fixed-id", "ACME", "jane", secret, OtpAlgorithms.SHA512, 8, 60, createdAt = 42L), account)
    }

    // --- HOTP text export / import / merge ---

    @Test
    fun exporterRoundTripsHotpCounter() {
        val hotp = VaultAccount(
            id = "h",
            issuer = "HOTP Co",
            label = "alice",
            secret = secret,
            algorithm = OtpAlgorithms.SHA256,
            digits = 8,
            type = OtpType.HOTP,
            counter = 42L,
        )
        val line = OtpAuthExporter.exportLine(hotp)
        assertTrue(line.startsWith("otpauth://hotp/HOTP%20Co:alice?secret=$secret"))
        assertTrue(line.contains("&counter=42"))
        assertFalse(line.contains("period="))
        val back = OtpAuthParser.parse(line)
        assertEquals("hotp", back.type)
        assertEquals(42L, back.counter)
        assertEquals(OtpAlgorithms.SHA256, back.algorithm)
        assertEquals(8, back.digits)

        val account = accountFromParams(back, nowMillis = 9, id = "h2")
        assertEquals(OtpType.HOTP, account.type)
        assertEquals(42L, account.counter)
        assertEquals(TotpEngine.hotp(Base32.decode(secret), 42L, 8, TotpEngine.HMAC_SHA256), account.codeAt(0))
    }

    @Test
    fun textParserImportsHotpAndCountsMissingCounterAsSkipped() {
        val text = "otpauth://hotp/GitHub:octocat?secret=$secret&counter=1\n" +
            "otpauth://hotp/Broken:user?secret=$secret\n" +
            "otpauth://totp/Time:user?secret=$secret"
        val result = OtpAuthTextParser.parseMany(text)
        assertEquals(listOf("hotp", "totp"), result.params.map { it.type })
        assertEquals(1L, result.params[0].counter)
        assertEquals(1, result.skipped)
    }

    @Test
    fun mergeTreatsTotpAndHotpOfSameSecretAsDifferentAccounts() {
        val existing = listOf(VaultAccount(id = "t", issuer = "ACME", label = "a", secret = secret))
        val incoming = listOf(
            VaultAccount(id = "h", issuer = "ACME", label = "a", secret = secret, type = OtpType.HOTP, counter = 3),
        )
        val result = mergeAccounts(existing, incoming, nowMillis = 5)
        assertEquals(1, result.imported)
        assertEquals(0, result.skippedDuplicates)
        assertEquals(listOf("t", "h"), result.accounts.map { it.id })
        assertEquals(3L, result.accounts[1].counter)
    }

    @Test
    fun mergeKeepsExistingHotpCounter() {
        val existing = listOf(
            VaultAccount(id = "e", issuer = "A", label = "a", secret = secret, type = OtpType.HOTP, counter = 9),
        )
        val incoming = listOf(
            VaultAccount(id = "n", issuer = "A", label = "a", secret = secret, type = OtpType.HOTP, counter = 2),
        )
        val result = mergeAccounts(existing, incoming, nowMillis = 5)
        assertEquals(0, result.imported)
        assertEquals(1, result.skippedDuplicates)
        assertEquals(9L, result.accounts.single().counter)
    }

    @Test
    fun mergeDedupesHotpOnTypeSecretIssuerLabel() {
        val existing = listOf(
            VaultAccount(id = "e", issuer = "A", label = "a", secret = secret, type = OtpType.HOTP, counter = 4),
        )
        val incoming = listOf(
            VaultAccount(id = "n", issuer = " a ", label = "A", secret = secret.lowercase(), type = OtpType.HOTP, counter = 1),
        )
        val result = mergeAccounts(existing, incoming, nowMillis = 5)
        assertEquals(0, result.imported)
        assertEquals(1, result.skippedDuplicates)
        assertEquals(4L, result.accounts.single().counter)
    }
}
