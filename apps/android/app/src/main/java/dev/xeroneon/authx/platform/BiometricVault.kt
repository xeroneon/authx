package dev.xeroneon.authx.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import dev.xeroneon.authx.core.BiometricBlobCodec
import dev.xeroneon.authx.core.BiometricBlobException
import dev.xeroneon.authx.core.KeystoreSecurity
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore + BiometricPrompt wrapper for the vault DEK.
 *
 * The vault's 256-bit DEK is encrypted with an AES-256-GCM key that lives only in Android
 * Keystore, is marked user-authentication-required (per use) and is invalidated when new
 * biometrics are enrolled. Unwrapping therefore needs a successful system auth prompt
 * (fingerprint/face, or the device credential where the platform allows it). The passphrase
 * remains the portable fallback. No secret is logged; the DEK copy passed to [enroll] is
 * zeroed by the caller.
 */
class BiometricVault(context: Context) {

    private val appContext = context.applicationContext
    private val blobFile = File(appContext.filesDir, "vault/biometric.json")

    private val authenticators: Int
        get() = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ->
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            else -> 0
        }

    /** True when this device can run a per-use authenticated Keystore unlock right now. */
    fun supported(): Boolean {
        val auth = authenticators
        if (auth == 0) return false
        return try {
            BiometricManager.from(appContext).canAuthenticate(auth) == BiometricManager.BIOMETRIC_SUCCESS
        } catch (_: Exception) {
            false
        }
    }

    fun isEnrolled(): Boolean = blobFile.isFile && keyOrNull() != null

    /** Delete the wrapped-DEK blob and the Keystore key. */
    fun invalidate() {
        try {
            if (blobFile.exists()) blobFile.delete()
        } catch (_: Exception) {
        }
        deleteKey()
    }

    /**
     * Create a fresh Keystore key and wrap the DEK with it (system auth prompt). Must be
     * called from the main thread. [onResult] receives ok=false with a null message on
     * user cancellation (no error to show).
     */
    fun enroll(
        activity: FragmentActivity,
        dek: ByteArray,
        vaultSalt: String,
        onResult: (ok: Boolean, message: String?) -> Unit,
    ) {
        if (!supported()) {
            onResult(false, "Biometric unlock isn't available on this device")
            return
        }
        try {
            deleteKey()
            val key = createKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(appContext),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        try {
                            val authed = result.cryptoObject?.cipher ?: throw IllegalStateException("No cipher")
                            val ciphertext = authed.doFinal(dek)
                            val json = BiometricBlobCodec.encode(vaultSalt, authed.iv, ciphertext)
                            writeBlob(json)
                            onResult(true, null)
                        } catch (_: Exception) {
                            invalidate()
                            onResult(false, "Couldn't enable biometric unlock")
                        }
                    }

                    override fun onAuthenticationError(code: Int, message: CharSequence) {
                        deleteKey()
                        val cancelled = code == BiometricPrompt.ERROR_USER_CANCELED ||
                            code == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                            code == BiometricPrompt.ERROR_CANCELED
                        onResult(
                            false,
                            if (cancelled) null else message.toString().ifBlank { "Biometric authentication failed" },
                        )
                    }
                },
            )
            prompt.authenticate(
                promptInfo("Enable biometric unlock", "Confirm it's you to wrap the vault key"),
                BiometricPrompt.CryptoObject(cipher),
            )
        } catch (_: Exception) {
            invalidate()
            onResult(false, "Couldn't enable biometric unlock")
        }
    }

    /**
     * Prompt and unwrap the DEK. Must be called from the main thread.
     * [onError] with invalidated=true means the stored blob/key was discarded (vault changed,
     * key invalidated) and the user must use the passphrase. message=null means cancelled.
     */
    fun unlock(
        activity: FragmentActivity,
        vaultSalt: String?,
        onSuccess: (dek: ByteArray) -> Unit,
        onError: (message: String?, invalidated: Boolean) -> Unit,
    ) {
        if (!blobFile.isFile) {
            onError(null, true)
            return
        }
        val blob = try {
            BiometricBlobCodec.decode(blobFile.readText(Charsets.UTF_8))
        } catch (_: BiometricBlobException) {
            invalidate()
            onError("Biometric unlock needs to be set up again — use your passphrase", true)
            return
        }
        if (vaultSalt == null || blob.salt != vaultSalt) {
            invalidate()
            onError("Vault changed — use your passphrase, then re-enable biometric unlock", true)
            return
        }
        if (!supported()) {
            onError("Biometric unlock isn't available right now — use your passphrase", false)
            return
        }
        val key = keyOrNull()
        if (key == null) {
            invalidate()
            onError("Biometric unlock needs to be set up again — use your passphrase", true)
            return
        }
        val cipher = try {
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, blob.iv))
            }
        } catch (_: Exception) {
            // KeyPermanentlyInvalidatedException (new biometrics enrolled), key corruption, …
            invalidate()
            onError("Biometric data changed — use your passphrase, then re-enable biometric unlock", true)
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(appContext),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    try {
                        val authed = result.cryptoObject?.cipher ?: throw IllegalStateException("No cipher")
                        val dek = authed.doFinal(blob.ciphertext)
                        onSuccess(dek)
                    } catch (_: Exception) {
                        invalidate()
                        onError("Biometric unlock failed — use your passphrase, then re-enable biometric unlock", true)
                    }
                }

                override fun onAuthenticationError(code: Int, message: CharSequence) {
                    val cancelled = code == BiometricPrompt.ERROR_USER_CANCELED ||
                        code == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        code == BiometricPrompt.ERROR_CANCELED
                    onError(
                        if (cancelled) null else message.toString().ifBlank { "Biometric authentication failed" },
                        false,
                    )
                }
            },
        )
        prompt.authenticate(
            promptInfo("Unlock AuthX", "Confirm it's you to unlock the vault"),
            BiometricPrompt.CryptoObject(cipher),
        )
    }

    private fun promptInfo(title: String, subtitle: String): BiometricPrompt.PromptInfo {
        val builder = BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle(subtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
        } else {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setNegativeButtonText("Use passphrase")
        }
        return builder.build()
    }

    /**
     * How the Keystore protects the biometric-unlock key, or null when no key exists.
     * API 31+: KeyInfo.securityLevel (StrongBox / trusted environment / software);
     * API 26–30: KeyInfo.isInsideSecureHardware (true -> TEE, false -> software).
     */
    fun keySecurity(): KeystoreSecurity? {
        val key = keyOrNull() ?: return null
        return try {
            val factory = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
            val info = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (info.securityLevel) {
                    KeyProperties.SECURITY_LEVEL_STRONGBOX -> KeystoreSecurity.STRONGBOX
                    KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> KeystoreSecurity.TEE
                    KeyProperties.SECURITY_LEVEL_SOFTWARE -> KeystoreSecurity.SOFTWARE
                    else -> KeystoreSecurity.UNKNOWN
                }
            } else {
                @Suppress("DEPRECATION")
                if (info.isInsideSecureHardware) KeystoreSecurity.TEE else KeystoreSecurity.SOFTWARE
            }
        } catch (_: Exception) {
            KeystoreSecurity.UNKNOWN
        }
    }

    /** Create a Keystore key, preferring StrongBox on API 28+ devices that advertise it. */
    private fun createKey(): SecretKey {
        if (supportsStrongBox()) {
            try {
                return generateKey(strongBox = true)
            } catch (_: StrongBoxUnavailableException) {
                // Device advertised StrongBox but it is busy/unusable: fall back to a normal
                // Keystore key (TEE or software-backed, as the device provides).
            }
        }
        return generateKey(strongBox = false)
    }

    private fun supportsStrongBox(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

    private fun generateKey(strongBox: Boolean): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
            )
        } else {
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }
        generator.init(builder.build())
        return generator.generateKey()
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun keyOrNull(): SecretKey? = try {
        keyStore().getKey(ALIAS, null) as? SecretKey
    } catch (_: Exception) {
        null
    }

    private fun deleteKey() {
        try {
            keyStore().deleteEntry(ALIAS)
        } catch (_: Exception) {
        }
    }

    private fun writeBlob(text: String) {
        val parent = blobFile.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tmp = File(parent, blobFile.name + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (!tmp.renameTo(blobFile)) {
            blobFile.writeText(text, Charsets.UTF_8)
            tmp.delete()
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "authx.vault.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}
