# Security policy — AuthX

AuthX protects second-factor seeds. Treat every change as security-sensitive.

- Report vulnerabilities privately (open a draft advisory on Forgejo/GitHub); do not file a
  public issue for an exploitable bug.
- The vault is local-only: the app requests **no INTERNET permission**, so secrets cannot
  leave the device except through a user-initiated export file.
- Never commit secrets, signing keys, keystores, or exported vaults. Signing material lives
  in `~/.secrets/` (chmod 600) and CI secrets, never in git.
- Never log secrets, TOTP/HOTP codes, `otpauth://` URIs, or decrypted vault contents.
- Cryptographic code lives in pure Kotlin under `core/` behind unit tests; review changes to
  key handling, unlock, export and import with extra care.
- Scope: the Android app in `apps/android`. The OTP engines (RFC 4226/6238) are tested
  against the RFC vectors in `app/src/test`.

## Key protection

- Vault payload at rest: AES-256-GCM under a random 256-bit DEK (fresh IV per save, AAD
  bound), written atomically to `filesDir/vault/authx.vault`; file mode `0600`.
- Passphrase path: the DEK is wrapped by a PBKDF2-HMAC-SHA256 key (210 000 iterations,
  16-byte salt) in the vault envelope. This is the portable fallback and is not bound to
  hardware.
- Biometric path (optional, M3): the same DEK is also wrapped by an Android Keystore
  AES-256-GCM key (alias `authx.vault.v1`) with `setUserAuthenticationRequired(true)`, per-use
  authentication via `BiometricPrompt.CryptoObject` (biometric + device credential on API 30+;
  biometric only on API 28–29; unavailable below API 26–27), and
  `setInvalidatedByBiometricEnrollment(true)`. The wrapped blob (`filesDir/vault/biometric.json`,
  mode 600) contains only salt (bound to the vault KDF salt), IV and ciphertext — never the
  DEK in the clear. Changing the vault passphrase turns biometric unlock off (new salt); a
  key invalidated by new biometric enrollment falls back to the passphrase and is deleted.

## Hardware-backed key protection & attestation notes (M6)

- **StrongBox preference.** On Android 9+ (API 28+) devices that advertise
  `FEATURE_STRONGBOX_KEYSTORE`, AuthX asks Keystore to generate the biometric-unlock key
  inside StrongBox (`setIsStrongBoxBacked(true)`). If the platform throws
  `StrongBoxUnavailableException` (StrongBox busy/unusable) it falls back to a normal
  Keystore key (TEE where the device provides one, otherwise software-backed). On API 26–28
  and devices without StrongBox the key is generated in the device's Keystore without the
  StrongBox flag. A key created before this change stays where it was — AuthX does not
  re-wrap an existing key just to move it.
- **What is protected.** The DEK is encrypted/decrypted only inside the Keystore (via the
  `CryptoObject` cipher); the app never sees raw Keystore key material. The user-auth binding
  and biometric-enrollment invalidation are enforced by the platform keystore. The wrapped
  blob is useless without a successful system auth prompt on that device.
- **What Settings reports.** `Settings → Security → Keystore key protection` shows the
  backing reported by the OS for the current key: `KeyInfo.securityLevel` on API 31+
  (StrongBox / trusted environment / software) and `KeyInfo.isInsideSecureHardware` on
  API 26–30 (TEE vs software). It is informational and read locally; nothing is sent
  anywhere. On emulators this usually shows **Software-backed**, which reflects the
  emulator's software keymaster rather than an unlock-flow failure. When biometric unlock is
  off, the row says so.
- **Attestation scope.** Android Keystore can emit a key-attestation certificate chain that
  proves to a *remote* party which hardware/security level generated a key. AuthX has no
  server and no INTERNET permission, so there is no remote verifier and AuthX does not
  verify an attestation chain; it trusts the Android OS/Keystore's own report
  (`KeyInfo.securityLevel`). Claims about hardware backing are only as trustworthy as the
  device's TEE/StrongBox implementation and OS integrity.
- **Out of scope.** A compromised or rooted OS, a malicious system component running as the
  same user, physical extraction outside Keystore, or malicious exports the user approves
  are not defended against; the PBKDF2 passphrase path is inherently not hardware-bound.
  Never log the DEK, Keystore blobs, or key material.
