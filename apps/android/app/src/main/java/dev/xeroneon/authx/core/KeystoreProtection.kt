package dev.xeroneon.authx.core

/** Where the Android Keystore keeps the AES key that wraps the vault DEK for biometric unlock. */
enum class KeystoreSecurity { SOFTWARE, TEE, STRONGBOX, UNKNOWN }

/**
 * Pure-Kotlin descriptions for the Keystore key backing shown in Settings and the attestation
 * notes. The Android layer maps platform KeyInfo values onto [KeystoreSecurity].
 */
object KeystoreProtection {

    /** Short human label for a key's backing (null = no key yet). */
    fun label(security: KeystoreSecurity?): String = when (security) {
        KeystoreSecurity.STRONGBOX -> "StrongBox"
        KeystoreSecurity.TEE -> "Hardware-backed (TEE)"
        KeystoreSecurity.SOFTWARE -> "Software-backed"
        KeystoreSecurity.UNKNOWN, null -> "Unknown"
    }

    /** Subtitle for the Settings "Keystore key protection" row. */
    fun settingsSubtitle(security: KeystoreSecurity?, enrolled: Boolean): String = when {
        !enrolled -> "Off — enable biometric unlock to wrap the vault key in Android Keystore"
        security == KeystoreSecurity.STRONGBOX ->
            "StrongBox — vault key wrapped by a hardware-isolated Keystore key"
        security == KeystoreSecurity.TEE ->
            "Hardware-backed (TEE) — vault key wrapped by a Keystore key inside the device's trusted environment"
        security == KeystoreSecurity.SOFTWARE ->
            "Software-backed — this device reports no hardware keystore; the key is still Keystore-wrapped"
        else -> "Unknown — the device did not report how the Keystore key is protected"
    }
}
