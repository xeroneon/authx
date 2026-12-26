package dev.xeroneon.authx.core

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountQueryTest {

    private fun account(issuer: String, label: String = "", folder: String = "", id: String = "$issuer|$label|$folder") =
        VaultAccount(
            id = id,
            issuer = issuer,
            label = label,
            secret = "JBSWY3DPEHPK3PXP",
            folder = folder,
        )

    private val sample = listOf(
        account("GitHub", "octocat", "Work"),
        account("Google", "me@gmail.com", "Personal"),
        account("ACME Co", "john@example.com", "Work"),
        account("Steam", "", ""),
    )

    @Test
    fun foldersAreDistinctTrimmedAndSortedCaseInsensitively() {
        val accounts = listOf(
            account("A", folder = " work "),
            account("B", folder = "Personal"),
            account("C", folder = "Work"),
            account("D", folder = ""),
            account("E", folder = "   "),
            account("F", folder = "bank"),
        )
        assertEquals(listOf("bank", "Personal", "work"), foldersOf(accounts))
    }

    @Test
    fun foldersOfEmptyListIsEmpty() {
        assertEquals(emptyList<String>(), foldersOf(emptyList()))
    }

    @Test
    fun filterByFolderMatchesCaseInsensitivelyAndNullMeansAll() {
        val all = filterAccounts(sample, "", null)
        assertEquals(sample, all)
        val work = filterAccounts(sample, "", "work")
        assertEquals(listOf("GitHub", "ACME Co"), work.map { it.issuer })
        val personal = filterAccounts(sample, "", "Personal")
        assertEquals(listOf("Google"), personal.map { it.issuer })
        assertTrue(filterAccounts(sample, "", "Nonexistent").isEmpty())
    }

    @Test
    fun queryMatchesIssuerLabelAndFolderIgnoringCase() {
        assertEquals(listOf("GitHub"), filterAccounts(sample, "git", null).map { it.issuer })
        assertEquals(listOf("GitHub", "ACME Co"), filterAccounts(sample, "work", null).map { it.issuer })
        assertEquals(listOf("Google"), filterAccounts(sample, "GMAIL", null).map { it.issuer })
        assertEquals(listOf("Steam"), filterAccounts(sample, "  STEAM ", null).map { it.issuer })
        assertEquals(listOf("ACME Co"), filterAccounts(sample, "john@", null).map { it.issuer })
        assertTrue(filterAccounts(sample, "zzz", null).isEmpty())
    }

    @Test
    fun queryAndFolderCombine() {
        assertEquals(listOf("ACME Co"), filterAccounts(sample, "john", "Work").map { it.issuer })
        assertTrue(filterAccounts(sample, "octocat", "Personal").isEmpty())
    }

    @Test
    fun blankFolderSelectionBehavesLikeAll() {
        assertEquals(sample, filterAccounts(sample, "", "   "))
    }

    @Test
    fun folderFieldRoundTripsInAccountJson() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val encoded = json.encodeToString(account("GitHub", "octocat", "Work"))
        val decoded = json.decodeFromString<VaultAccount>(encoded)
        assertEquals("Work", decoded.folder)
        assertEquals("GitHub", decoded.issuer)
    }

    @Test
    fun legacyPayloadWithoutFolderDecodesWithEmptyFolder() {
        // v0.1/v0.2 vaults have no "folder" key at all.
        val legacy = """{"version":1,"accounts":[{"id":"a","issuer":"GitHub","label":"octocat","secret":"JBSWY3DPEHPK3PXP","algorithm":"SHA1","digits":6,"period":30,"createdAt":1234}]}"""
        val payload = Json { ignoreUnknownKeys = true }.decodeFromString<VaultPayload>(legacy)
        assertEquals(1, payload.accounts.size)
        assertEquals("", payload.accounts[0].folder)
        assertFalse(payload.accounts[0].folder.isNotEmpty())
    }
}
