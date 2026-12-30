# AuthX — Architecture & Plan

**Status:** v0.1 — **decisions locked 2026-12-25** · **M0 shipped 2026-12-25** · **M1 shipped 2026-12-25** · **M2 shipped 2026-12-25** · **M3 shipped 2026-12-25** · **M4 shipped 2026-12-25** · **M5 shipped 2026-12-26** · **M6 shipped 2026-12-26** · **M7 shipped 2026-12-26** · **M8 shipped 2026-12-26** · **M9 shipped 2026-12-26** · **M10–M12 shipped 2026-12-26 (v1.0.0)** · **M13 shipped 2026-12-29 (v1.1.0)** · **v1.1.1 Paper Signal icon shipped 2026-12-29**
**Date:** 2026-12-25
**Working name:** AuthX (workspace `~/.t3/projects/authx`)

**Goal:** a private, fully native Android authenticator (TOTP/HOTP) that replaces Ente Auth
with an app we own — no account, no server, no Google services, no telemetry. Secrets live
encrypted on the phone and nowhere else.

**Architecture in one line:** one native Kotlin/Compose Android app with a local encrypted
vault (keystore-backed key), a pure Kotlin TOTP engine, and user-initiated encrypted
import/export — no backend, no network permission.

### Decisions locked (2026-12-25)

| # | Decision | Answer |
|---|---|---|
| D1 | Platform | **Fully native Android** — Kotlin + Jetpack Compose, Material 3, `dev.xeroneon.authx`, minSdk 26 / compile+target 36. No Capacitor, no WebView, no PWA. |
| D2 | Architecture | **Local-only vault.** No server, no account, no sync service. The app ships **no INTERNET permission**; seeds can only leave via a user-initiated export file. |
| D3 | Crypto at rest | Random 256-bit data key (DEK) encrypts the vault (AES-256-GCM, 128-bit tag, per-save random IV); the DEK is wrapped by a PBKDF2-HMAC-SHA256 passphrase key (210 000 iterations, 16-byte salt) in the vault envelope. Since M3 the same DEK can **also** be wrapped by an Android Keystore AES-256-GCM key that requires user authentication per use (BiometricPrompt `CryptoObject`; biometrics and, on API 30+, device credential) — stored in `filesDir/vault/biometric.json`, bound to the vault's KDF salt. The passphrase remains the portable fallback; changing the passphrase re-wraps the DEK with a new salt and turns biometric unlock off (re-enable in Settings). Since M6 the Keystore key is requested in StrongBox on API 28+ devices that advertise it (falling back to TEE/software), and Settings reports the key's backing from `KeyInfo` (see `SECURITY.md`). |
| D4 | Import / export | QR scan from camera (CameraX + ZXing core), `otpauth://` paste, **Google Authenticator migration** (`otpauth-migration://`, pure-Kotlin protobuf; TOTP/HOTP, 6/8 digits, SHA1/SHA256/SHA512; unsupported entries skipped), **Aegis plain JSON** and **2FAS JSON** imports, **Ente Auth import** (encrypted export v1 via Argon2id + libsodium secretstream, or plain-text/HTML `otpauth://` export), and AuthX's own backup file. Any import that finds new accounts first shows an **Import preview** (new count · already-in-vault count · sample titles) and writes only after the user confirms; duplicates are skipped on (type, secret, issuer, label). Encrypted Aegis exports (scrypt) are rejected with a clear message. Export: encrypted backup JSON (own backup passphrase, preferred) + plain `otpauth://` list behind an explicit warning. Since M5 `otpauth://hotp` links are supported (a non-negative `counter` is required); plain-text export writes `otpauth://hotp/...&counter=N` for HOTP accounts. |
| D5 | Open source & distribution | AGPL-3.0 from day 1: Forgejo `xeroneon/authx` + public GitHub mirror. Signed APKs published to public Forgejo `xeroneon/authx-releases`, Obtainium-compatible (tag `android-v<semver>`, asset `authx-native-v<semver>.apk`, versionCode `major*10000+minor*100+patch`). Release builds are R8-minified (`isMinifyEnabled`/`isShrinkResources`; keep rules in `app/proguard-rules.pro`). |
| D6 | Third-party code | No Google/Play services, no Firebase, no analytics, no network stack (no OkHttp in the app). Only standard AndroidX + Compose + androidx.biometric/fragment (BiometricPrompt) + CameraX (preview/analysis) + ZXing core (QR decode) + BouncyCastle (Argon2id only, for Ente exports). M4's AutofillService and Quick Settings tile use platform APIs only; the manifest declares a launcher `<queries>` intent so app labels can be read for ranking (no `QUERY_ALL_PACKAGES`, no permissions). M7 bundles service brand glyph path data from Simple Icons (CC0-1.0) in `ui/theme/BrandGlyphs.kt` — compiled in, no runtime fetch (attribution in `CREDITS.md`). |
| D7 | Appearance & accessibility | **Paper Signal** (warm paper, carbon ink, acid lime) is the default look, shipped in v1.1.0; the previous teal theme is retired. **Settings → Appearance → Theme** selects `System` / `Paper` / `Carbon` (`authx_prefs` key `theme`, default `system`, so light/dark follows the device when System is chosen). **Material You accent** (`dynamic_accent`, Android 12+ only, on by default matching MailX/DriveX; legacy `dynamic_color` migrates) recolors the signal accent from the system dynamic palette while paper/ink stay Paper Signal; off uses Signal lime, and the accent is honored by the main app and Autofill auth activity. Below API 31 the accent row is disabled with the Android 12+ explanation. Single-choice controls expose radio semantics, the accent toggle exposes switch semantics, and interactive targets are at least 48dp tall; themed (monochrome) launcher-icon support stays required. Since M11 a **Privacy screen** switch (`authx_prefs`/`privacy_screen`, off by default) masks codes until tapped and hides tile codes; since M10 backup health is tracked in `authx_prefs` (`last_backup_at`). |

### Build status

- **M0 — shipped 2026-12-25.** Workspace `~/.t3/projects/authx` added to T3 Code as **AuthX**;
  Forgejo `xeroneon/authx` (public) + GitHub `xeroneon/authx` mirror + public releases repo
  `xeroneon/authx-releases`; AGPL-3.0; Gradle 8.14.3 wrapper, pinned toolchain (AGP 8.13.0 /
  Kotlin 2.0.21 / Compose BOM 1.7.6); native Compose shell (`MainActivity` → `AuthXApp`,
  theme tokens); pure-Kotlin `core/TotpEngine.kt` (RFC 4226 HOTP + RFC 6238 TOTP, SHA-1/256/
  512, Base32) with RFC test vectors; adaptive launcher icon placeholder; release keystore
  + signing env prepared; build/release runbook in [build-apk.md](build-apk.md).
  Manifest is permission-free (not even INTERNET).

- **M1 — shipped 2026-12-25.** Encrypted local vault + TOTP codes. Vault file
  `filesDir/vault/authx.vault` (envelope JSON: `kdf` = pbkdf2-sha256/210 000/16-byte salt,
  `key` = 256-bit DEK wrapped AES-256-GCM, `vault` = payload AES-256-GCM with fresh IV per
  save; AAD-bound, atomic tmp+rename write). Setup screen (create passphrase ≥8, confirm),
  unlock screen, account list sorted case-insensitively with live 6/8-digit codes, per-second
  countdown + progress bar, tap-to-copy (clipboard auto-clears after 30 s if unchanged),
  add account manual (issuer, label, Base32 secret, advanced algorithm/digits/period) or by
  pasting an `otpauth://totp/...` link, edit/delete with confirm dialog, lock button, and
  **auto-lock on app stop** (background/screen off wipes the DEK from memory); `FLAG_SECURE`
  blocks screenshots/screen recording. No new permissions (still no INTERNET/CAMERA).
  JVM tests: 52 total (7 TOTP + 11 vault crypto + 8 vault manager + 18 otpauth parser +
  8 models/format). E2E verified on an Android 14 (API 34) emulator: vault create, both
  accounts' codes matched an independent TOTP computation, tap-to-copy (clipboard content
  pasted back), `otpauth://` link import, edit, delete with confirm, lock, wrong-passphrase
  error, auto-lock on background; on-device vault file inspected (ciphertext only, no
  plaintext secret/issuer). **Released as Android v0.1.0** (`android-v0.1.0`, asset
  `authx-native-v0.1.0.apk`, 7,429,371 B, SHA-256
  `2aa299eafc88173043177ace077d641373668cfc49961e8ef865297713d626ae`, commit `8fce8ef`,
  release id 150 on `xeroneon/authx-releases`, verified anonymously).
- **M2 — shipped 2026-12-25.** QR scan + Ente import + encrypted backup.
  - **QR scanner** (`ui/screens/QrScannerScreen.kt`): CameraX `PreviewView` + `ImageAnalysis`
    (`KEEP_ONLY_LATEST`) → Y-plane luminance → `core/QrDecoder` (ZXing `MultiFormatReader`,
    QR only, `TRY_HARDER`); runtime `CAMERA` permission (manifest adds CAMERA + optional
    camera feature; still no INTERNET). Accepts only `otpauth://` QR payloads, shows inline
    errors for other codes, returns to the vault on success. Reachable from the Add screen
    ("Scan QR code" button).
  - **Ente Auth import** (`core/EnteBackup.kt`, `core/SecretStream.kt`, `core/ChaCha20.kt`):
    decrypts Ente export v1 JSON (`kdfParams` Argon2id: `memLimit/1024` KiB, `opsLimit`
    iterations, p=1, 32-byte key via BouncyCastle `Argon2BytesGenerator`; `encryptionNonce`
    = 24-byte libsodium `crypto_secretstream_xchacha20poly1305` header; `encryptedData` =
    single secretstream message; pure-Kotlin ChaCha20/HChaCha20 + Poly1305 per libsodium's
    wire format incl. its MAC padding quirk). Validates Ente's KDF bounds + caps memory at
    600 MiB for phones. Wrong password → "Incorrect password — try again" (retry in dialog).
    Also imports Ente plain-text/HTML exports (`otpauth://` lines / `<a href>` with `&amp;`).
  - **Backup & restore** (`ui/screens/SettingsScreen.kt`, `core/VaultBackup.kt`,
    `core/Imports.kt`): Settings screen (header ⋮ from the vault list) with
    - Export encrypted backup → backup passphrase dialog (≥8 + confirm) → SAF
      `CreateDocument("application/json")` `authx-backup-YYYYMMDD-HHmm.json`
      (`{format:"authx-backup", version:1, createdAt, kdf, key, vault}` — same PBKDF2-SHA256
      210k → KEK → wrapped random DEK → AES-256-GCM payload design as the vault, own
      passphrase).
    - Export plain text → warning confirm → SAF `CreateDocument("text/plain")`
      `authx-codes-YYYYMMDD-HHmm.txt` (one `otpauth://totp/...` URI per line incl.
      issuer/algorithm/digits/period; percent-encoded labels).
    - Import file → SAF `OpenDocument("*/*")` → `ImportDetector` picks AuthX backup (asks
      backup passphrase), Ente encrypted export (asks Ente password), or otpauth text
      (imports directly). Merge by (secret, issuer, label) case-insensitively; reports
      "Imported N account(s) · skipped M duplicate(s) · K unreadable entries skipped".
    SAF pickers run while the vault stays unlocked via a scoped external-flow flag
    (`beginExternalFlow`/`endExternalFlow`/`onResumed`), so auto-lock on app-stop remains
    active everywhere else.
  - **Back navigation**: `BackHandler` on Add/Edit (→ vault list), Settings (→ vault list),
    QR scanner (→ Add screen).
  - R8 minification enabled for release (BC/CameraX/ZXing shrink cleanly; APK 7.4 MB → 3.3 MB)
    with `proguard-rules.pro` keep rules for our `@Serializable` models/generated serializers.
  - JVM tests: **81 total** (+29: `VaultBackupTest` 7, `ImportsTest` 12, `EnteBackupTest` 7 —
    incl. fixtures generated independently with PyNaCl/libsodium secretstream + argon2-cffi
    at 64 KiB/t=1 and 64 MiB/t=2 — `QrDecoderTest` 3 with QRCodeWriter-generated codes).
  - Emulator E2E (Android 14, release APK): in-place upgrade from v0.1.0 kept the vault +
    account; Settings shows v0.2.0; encrypted backup exported via SAF (pulled file decrypted
    independently with Python `cryptography` PBKDF2+AES-GCM → GitHub account; wrong key
    rejected); plain-text export written; Ente encrypted export imported from Download
    (wrong password retry then correct password → "Imported 1 account · skipped 1 duplicate";
    ACME Co SHA-256/8-digit/60 s code matched an independent TOTP computation); AuthX backup
    re-import (wrong passphrase retry → "Nothing new — all 1 account already in the vault");
    txt import ("Imported 1 account · 1 unreadable entry skipped"); camera permission flow →
    scanner preview screen → BackHandler back to Add form → BackHandler back to vault list.
    Camera QR *scanning itself* is still manual QA on a physical phone (emulator virtual scene
    has no QR code; decoder is unit-tested against generated QR images).
  - **Released as Android v0.2.0** (`android-v0.2.0`, asset `authx-native-v0.2.0.apk`,
    3,293,229 B, SHA-256
    `1b87430604b07d24f588a4fbeed2a15eb9de92553ed99cb939e82ea12152978c`, commit `b7d4b6a`,
    release id 152 on `xeroneon/authx-releases`, verified anonymously; upgrades v0.1.0 in
    place).
- **M3 — shipped 2026-12-25.** Daily-driver polish: biometric unlock, passphrase change,
  auto-lock delay, search + folders, issuer badges, auto-time warning.
  - **Biometric unlock** (`core/BiometricBlob.kt`, `platform/BiometricVault.kt`,
    `VaultManager.unlockWithDek`): the vault DEK is encrypted with an AES-256-GCM key in
    AndroidKeyStore (alias `authx.vault.v1`, `setUserAuthenticationRequired(true)`,
    per-use auth via `setUserAuthenticationParameters(0, BIOMETRIC_STRONG or
    DEVICE_CREDENTIAL)` on API 30+, `setUserAuthenticationValidityDurationSeconds(-1)` +
    `BIOMETRIC_STRONG` prompt on API 28–29; option unavailable on API 26–27),
    `setInvalidatedByBiometricEnrollment(true)`. Wrapped blob
    `filesDir/vault/biometric.json` = `{version:1, salt, iv, ciphertext}` (12-byte IV,
    48-byte ct = 32-byte DEK + 16-byte tag), salt must equal the vault envelope's KDF
    salt; salt mismatch / missing key / invalidated key / failed decrypt discards the blob +
    keystore key and falls back to the passphrase. `MainActivity` now extends
    `FragmentActivity` (required by androidx BiometricPrompt). Unlock screen auto-launches the
    prompt when enrolled, also offers an "Unlock with biometrics" button + passphrase
    fallback; Settings has a "Biometric unlock" On/Off row (enrolling prompts once to wrap
    the DEK).
  - **Passphrase change** (`VaultManager.changePassphrase`, `VaultCrypto.wrapDek`): Settings →
    Change passphrase dialog (current + new ≥ 8 + confirm, inline retry errors). Verifies the
    current passphrase by unwrapping the DEK, derives a new salt + KEK, re-wraps the same DEK,
    re-encrypts and atomically replaces the vault; wrong current → "Current passphrase is
    incorrect" and the file is untouched. On success biometric unlock is turned off (blob is
    salt-bound) with a notice telling the user to re-enable it.
  - **Auto-lock delay** (Settings pill: Immediately / 15 s / 1 min, default Immediately;
    prefs `authx_prefs` key `lock_delay_seconds`): `onAppStopped()` schedules the lock timer
    (vault stays unlocked in memory during the grace period), `onAppResumed()` cancels it,
    SAF picker suppression and `onResumed` reset unchanged.
  - **Search + folders**: `VaultAccount.folder: String = ""` (optional; legacy payloads
    without the field decode fine), "Folder (optional)" field in the account form, card
    subtitle shows `label · folder`, `core/AccountQuery.kt` (`filterAccounts` matches
    issuer/label/folder case-insensitively; `foldersOf` sorted distinct folders), vault list
    search field + folder chips (All / folders) + "No matches" state with Clear.
  - **Issuer badges** (`core/IssuerBadges.kt`, `ui/theme/IssuerPalette.kt`,
    `IssuerBadgeTile`): deterministic 1–2 char monogram + palette index (20 curated
    keyword→color rules for common services, stable hash fallback, 20-color palette with
    luminance-based ink). Bundled, no network, no brand assets.
  - **Auto-time warning**: when `Settings.Global.AUTO_TIME == 0` the vault list shows
    "Automatic date & time is off — codes may be wrong if this device's clock drifts."
    (refreshed on `onAppResumed`).
  - Deps: `androidx.fragment:fragment:1.8.4`, `androidx.biometric:biometric:1.1.0`. aapt2
    permissions now: CAMERA, USE_BIOMETRIC, USE_FINGERPRINT (normal, library manifests) +
    self-scoped DYNAMIC_RECEIVER — still no INTERNET. R8 release APK 3,570,283 B.
  - JVM tests: **112 total** (+31: `AccountQueryTest` 8, `IssuerBadgesTest` 10,
    `BiometricBlobCodecTest` 7, `VaultManagerSecurityTest` 6; `ImportsTest` updated for the
    new `folder` field).
  - Emulator E2E (Android 14 release APK, over v0.2.0 with device PIN `1234` set via
    `locksettings set-pin`; system credential dialog driven with `input text` + ENTER):
    in-place upgrade kept vault/accounts; badges "AC/GI/TE" + search field shown; search
    "git" filtered to GitHub; folder "Work" added to GitHub → subtitle `octocat · Work`,
    chips All/Work, chip Work filtered, searching "work" matched; AUTO_TIME=0 warning shown
    after resume and gone when restored; passphrase change wrong-current → inline error,
    correct → "Passphrase changed", old passphrase rejected, new accepted; biometric enroll
    via device-credential prompt → "Biometric unlock enabled", blob on disk verified (v1,
    salt == envelope salt, iv 12 B, ct 48 B, mode 600); lock → auto prompt → PIN → unlocked
    without passphrase; prompt cancelled → manual "Unlock with biometrics" button works;
    vault salt tampered while locked → relaunch showed "Vault changed — use your passphrase,
    then re-enable biometric unlock" and blob deleted, re-enroll succeeded; passphrase change
    with biometric on → notice "…· biometric unlock turned off — re-enable it in Settings",
    blob deleted, row Off; auto-lock 15 s → returned after 4 s stayed unlocked, relaunch
    after 18 s locked; set Immediately → pref 0, HOME + relaunch locked at once; final state
    passphrase `testpass123`, biometric off, 3 accounts (GitHub folder Work).
    Not exercised: real fingerprint/face sensor UI on a physical phone (same CryptoObject
    code path was driven through the device-credential prompt); API 26–29 behavior (their
    prompt combos are coded but untested on those OS versions).
  - **Released as Android v0.3.0** (`android-v0.3.0`, asset `authx-native-v0.3.0.apk`,
    3,570,283 B, SHA-256
    `fffbeaece22df5c9caa714ec236d3c4a078813e4b9e1c3fd36efd7a2b08930ba`, commit `45ec8b4`,
    release id 155 on `xeroneon/authx-releases`, verified anonymously; upgrades v0.2.0 in
    place).
- **M4 — shipped 2026-12-25.** Optional native integrations: AutofillService + Quick Settings tile.
  - **Process-wide vault session** (`platform/VaultSession.kt`): volatile snapshot of the
    account list set after unlock / create / edit / import / passphrase change, cleared in
    `lock()` and whenever a new `AuthXController` is constructed (a freshly created controller
    always starts locked). Read by the tile and AutofillService (same process).
  - **AutofillService** (`autofill/AuthxAutofillService.kt`, `AutofillResponses.kt`,
    `AutofillAuthActivity.kt`, `core/OtpFieldMatcher.kt`, `res/layout/autofill_dataset.xml`,
    `res/xml/autofill_service.xml`): detects OTP fields via AutofillHints (otp/totp/2fa/
    one-time/smsOTPCode/verificationCode…) or numeric fields whose hint / id / content
    description mentions otp, one-time, 2fa/mfa, verification/verify/auth/login/sign-in code
    (excludes credit-card/CVV/password hints & text, non-editable views, own package).
    - Unlocked: one `Dataset` per account (RemoteViews row: `AuthX · title (subtitle)` +
      formatted code; cap 20; code computed fresh per fill; never stored — `onSaveRequest`
      is a no-op). Accounts are ranked by the requesting app's label (`OtpFieldMatcher.
      rankAccountsForApp`: issuer/label match first, stable order otherwise); app label is
      resolved via PackageManager thanks to the launcher `<queries>` block (before that it
      fell back to the package name). `AppLabel` passed to the auth flow for the subtitle.
    - Locked: `FillResponse.setAuthentication` with an "Unlock AuthX / Tap to verify" row →
      `AutofillAuthActivity` (FragmentActivity + Compose, FLAG_SECURE, passphrase or
      biometric via `BiometricVault`, auto biometric prompt when enrolled) → builds the same
      datasets, returns them via `AutofillManager.EXTRA_AUTHENTICATION_RESULT`, closes the
      vault, finishes; never warms the session (the process stays locked).
    - Compatibility: API 30+ uses `setAuthentication(AutofillId[], IntentSender,
      RemoteViews)`; API 26–29's `(AutofillId[], PendingIntent)` overload is no longer in
      SDK 36 stubs, so it is called reflectively there (fallback: no suggestions if the call
      fails). `ViewNode` has no `isEditable()`: editable = `inputType != 0` or class contains
      `EditText`.
    - With the default Immediate auto-lock, switching to another app locks the vault so
      autofill uses the unlock flow; choosing a 15 s / 1 min auto-lock grace enables direct
      dataset suggestions right after using AuthX.
  - **Quick Settings tile** (`tile/AuthxTileService.kt`, `res/drawable/ic_tile_authx.xml`):
    `onStartListening` runs a 1 s render loop (cancelled in `onStopListening`). Unlocked →
    `Tile.STATE_ACTIVE`, subtitle `<formatted code> · <first sorted account title>`; tap
    copies that code (`platform/ClipboardSupport.kt`, auto-clears after 30 s) + toast.
    Locked → `Tile.STATE_INACTIVE`, subtitle "Locked — tap to open"; tap launches
    `MainActivity` (`startActivityAndCollapse(PendingIntent)` on API 34+, intent below).
  - **Shared clipboard** (`platform/ClipboardSupport.kt`): `AuthXController.copyCode` and the
    tile share the 30 s auto-clear logic (moved out of the controller).
  - Manifest: `<queries>` MAIN/LAUNCHER; `AutofillAuthActivity` (exported,
    excludeFromRecents); `AuthxAutofillService` (BIND_AUTOFILL_SERVICE, meta-data
    android.autofill); `AuthxTileService` (BIND_QUICK_SETTINGS_TILE). **No new permissions**
    (aapt2 still shows only CAMERA, USE_BIOMETRIC, USE_FINGERPRINT + self-scoped receiver).
  - Tests: **121 JVM** (+9: `OtpFieldMatcherTest` — hint/text detection, exclusions,
    non-numeric/non-editable guards, ranking order, single-letter issuer guard).
  - Emulator E2E (Android 14, release APK; a scratch-only QA target app
    `dev.xeroneon.otptarget` with a numeric "Verification code" field and label
    "GitHub Test", built in `~/.hermes/cache/scratch/authx-qa/otptarget` — NOT in the repo):
    - Tile: `cmd statusbar add-tile dev.xeroneon.authx/dev.xeroneon.authx.tile.
      AuthxTileService`; while unlocked the QS tile read `AuthX, 6877 6028 · ACME Co`
      (matched an independent SHA-256/8-digit/60 s TOTP); `cmd statusbar click-tile` copied
      the code (pasted into a field → `68776028`); after locking, the tile read
      `AuthX, Locked — tap to open` and click-tile brought the app's unlock screen forward.
    - Autofill: `settings put secure autofill_service dev.xeroneon.authx/dev.xeroneon.
      authx.autofill.AuthxAutofillService` (dumpsys showed "Service Label: AuthX").
      Username field → no suggestions. Verification-code field, locked → "Unlock AuthX / Tap
      to verify" row → auth screen "…in GitHub Test." → passphrase → datasets ordered
      GitHub first (app-label ranking), ACME Co, TextImport → tapping GitHub filled
      `078758` and tapping ACME (second run) filled `78736782`, both matching independent
      TOTPs. Unlocked path (auto-lock 1 min): datasets appeared directly (no unlock row),
      GitHub ranked first, tapping filled `708319` (verified); a temporary debug log
      confirmed the service saw `accounts=3` in the unlocked branch (log removed before
      release).
    - Not exercised: third-party OTP fields in real apps (Chrome/banks), inline suggestions,
      API 26–29 legacy auth overload, tile editor/long-press (system UI).
  - **Released as Android v0.4.0** (`android-v0.4.0`, asset `authx-native-v0.4.0.apk`,
    3,573,112 B, SHA-256
    `7472fecd14f8d831bcf4970c52a92c4cbe6fac73dc6b61ca1dc3412bb62697f3`, commit `e877be3`,
    release id 160 on `xeroneon/authx-releases`, verified anonymously; upgrades v0.3.0 in
    place).
- **M5 — HOTP accounts (counter-based codes). shipped 2026-12-26.** RFC 4226 support end to end.
  - **Model** (`core/VaultModels.kt`): `@Serializable enum class OtpType { TOTP("totp"),
    HOTP("hotp") }`; `VaultAccount` appends `type: OtpType = TOTP` and `counter: Long = 0L`
    after `createdAt` (both defaulted → pre-M5 encrypted payloads and backups decode as TOTP
    counter 0 with no migration; payload version stays 1). `isHotp`; `codeAt(epochSeconds)`
    branches: TOTP unchanged, HOTP = `TotpEngine.hotp(secret, counter, digits, algorithm)`
    (device clock ignored). `secondsRemainingAt` stays TOTP-only.
  - **Parser** (`OtpAuthParser`): accepts `otpauth://hotp/...`. `counter` is required and must
    be a non-negative 64-bit integer (`HOTP link is missing its counter` / `Counter must be
    a whole number` / `Counter can't be negative`); period is ignored for HOTP (only parsed
    for totp). `OtpAuthParams.counter: Long = 0` (TOTP links ignore any counter param).
  - **Export / import / merge** (`core/Imports.kt`): `OtpAuthExporter` writes
    `otpauth://hotp/...&counter=N` (no `period`; TOTP lines unchanged with `&period=`).
    `OtpAuthTextParser` (paste, Ente plain text/HTML exports) and `accountFromParams` carry
    type + counter; `mergeAccounts` dedupe key now includes `type` (same secret as TOTP is a
    distinct account), case-insensitive on secret/issuer/label; **existing accounts always
    win**, so re-importing never resets a live HOTP counter.
  - **UI** (`VaultScreen`, `AccountFormScreen`, `AuthXController`):
    - Card: HOTP cards show the code with no countdown/progress bar; below the code a
      `HOTP · Counter N` row and a **Next code** `TextButton` → `controller.advanceHotpCounter(id)`
      (increments counter by 1, re-encrypts + atomically writes, updates `VaultSession`;
      no-op at Long.MAX_VALUE or for TOTP). Tapping the card copies the code without
      incrementing. Live-code recompute keys include `type` + `counter`.
    - Form (Manual): **Type** `PillToggle("TOTP", "HOTP")` after Secret; HOTP reveals a
      digits-only **Counter** field (default 0, helper notes counter-based RFC 4226 and
      Next code). Invalid/empty counter → inline `Counter must be a whole number (0 or more)`.
      Counter is essential so it's in the main form; Advanced shows Period only for TOTP.
      Paste-link mode calls `addAccountFromParams` so type/counter survive (previously
      rebuilt fields via `addAccount`). `addAccount`/`updateAccount` take trailing
      `type: OtpType = TOTP, counter: Long = 0L` (counter stored only for HOTP).
  - **Services**: `AutofillResponses.datasetTitle` appends ` · HOTP #N` for HOTP; codes come
    from `codeAt` (current counter). Autofill/tile/copy **never** advance a counter
    (Android's autofill API has no dataset-selection callback); the user advances with
    **Next code** in the app. Tile subtitle appends ` #N` when the first sorted account is HOTP.
  - **Tests: 134 JVM (+13, FAILED 0):** OtpAuthParserTest +3 (hotp link/counter, totp
    ignores counter, counter validation incl. Long.MAX_VALUE + ignored period);
    ImportsTest +5 (hotp export/import round-trip with counter, text parser counts missing
    counter as skipped, merge separates TOTP/HOTP, keeps existing counter, dedupes
    case-insensitively); VaultModelsAndFormatTest +2 (RFC 4226 counter 0..9 vectors
    755224…520489; RFC 6238 SHA1/SHA256/SHA512 8-digit counter-1 vectors 94287082 /
    46119246 / 90693936); VaultManagerTest +2 (HOTP counter survives reload = 162583 at
    counter 7; legacy payload without type/counter loads TOTP with 287082); VaultBackupTest
    +1 (HOTP account round-trips encrypted backup with large counter).
  - **Emulator E2E (Android 14, release APK, upgrade from v0.4.0):**
    - Upgrade kept the vault + 3 TOTP accounts. Paste-link add
      `otpauth://hotp/HOTP%20Co:alice?secret=<RFC>&counter=5` → card `HOTP Co`, `254 676`,
      `HOTP · Counter 5`; tap **Next code** → `287 922`, `HOTP · Counter 6`; lock/unlock
      kept counter 6. On-disk vault 1617 B `-rw-------`, grep for the secret and `HOTP`
      = 0 hits (ciphertext only).
    - Manual add `Manual HOTP` (RFC secret, HOTP toggle, counter 0) → `755 224`,
      `HOTP · Counter 0`; edit with emptied counter → inline
      `Counter must be a whole number (0 or more)`; set counter 9 + save → `520 489`,
      `HOTP · Counter 9`.
    - SAF plain-text export → 5 lines: 2 `otpauth://hotp/` lines with `counter=6`/`9` and
      no `period`, 3 `totp` lines with `period` and no counter (structure checked in Python
      without printing secrets). SAF re-import of that file → `Nothing new — all 5 accounts
      already in the vault`; counters stayed 6 and 9.
    - Autofill (auto-lock set to 1 min, QA target app label "GitHub Test"): popup rows
      showed GitHub first, ACME Co second, `AuthX · HOTP Co (alice) · HOTP #6` with `287 922`
      (visible rows of the 5 dataset list) → tapping the HOTP row filled `287922`; counter
      stayed 6 afterwards; auto-lock restored to Immediately (pref `lock_delay_seconds`=0).
    - Not exercised: HOTP QR scan on a camera (same parser path as paste; QR decode itself
      is covered by QrDecoderTest), tile with a HOTP account sorted first, locked-auth
      autofill with HOTP (same builder as unlocked), real third-party OTP fields.
  - **Released as Android v0.5.0** (`android-v0.5.0`, asset `authx-native-v0.5.0.apk`,
    3,573,112 B, SHA-256
    `9da623c27ba9d08a1e8ed46cc94140ab046faa4713efc2c23194be7db4723856`, commit `9cf0d53`,
    release id 164 on `xeroneon/authx-releases`, verified anonymously; upgrades v0.4.0 in
    place).
- **M6 — hardware-backed key protection & attestation notes. shipped 2026-12-26.**
  - `platform/BiometricVault.kt`: `createKey()` prefers StrongBox on API 28+ when
    `PackageManager.FEATURE_STRONGBOX_KEYSTORE` is advertised (`setIsStrongBoxBacked(true)`);
    on `StrongBoxUnavailableException` falls back to a normal Keystore key (TEE/software).
    Existing keys are not migrated (alias stays `authx.vault.v1`). New
    `keySecurity(): KeystoreSecurity?` reads `KeyInfo`: API 31+ `securityLevel` →
    StrongBox / TEE / Software / Unknown; API 26–30 `isInsideSecureHardware` → TEE / Software
    (via `SecretKeyFactory.getInstance(alg, "AndroidKeyStore").getKeySpec(key,
    KeyInfo::class.java)`).
  - `core/KeystoreProtection.kt` (pure Kotlin, no android imports) + `KeystoreProtectionTest`:
    labels and Settings subtitles for each backing and for "not enrolled".
  - Controller: `keystoreSecurity` state (init + `refreshEnvironment()`, set on enroll
    success, cleared on disable / biometric invalidation).
  - Settings → Security: read-only `InfoRow` **Keystore key protection** under Biometric
    unlock — `Off — enable biometric unlock to wrap the vault key in Android Keystore`,
    `StrongBox — …`, `Hardware-backed (TEE) — …`,
    `Software-backed — this device reports no hardware keystore; the key is still
    Keystore-wrapped`, or `Unknown — …`.
  - `SECURITY.md`: new "Key protection" and "Hardware-backed key protection & attestation
    notes (M6)" sections — StrongBox preference + fallback, what Keystore enforces (DEK
    wrapped, per-use auth `CryptoObject`, biometric-enrollment invalidation, blob bound to
    vault KDF salt), what Settings reports (local KeyInfo; emulators read Software-backed),
    attestation scope (Android key-attestation cert chains are for remote verifiers; AuthX has
    no server/INTERNET and trusts the OS KeyInfo report), out-of-scope (rooted/compromised
    OS, same-user malicious system components, non-hardware-bound passphrase path).
  - Tests: **137 JVM** (+3 KeystoreProtectionTest; FAILED 0).
  - Emulator E2E (Android 14, release APK upgraded from v0.5.0; AVD advertises
    `android.hardware.hardware_keystore=300`, no StrongBox feature):
    - Upgrade kept the vault + 5 accounts (HOTP counters 6/9 intact).
    - Settings before enrollment: Keystore row
      `Off — enable biometric unlock to wrap the vault key in Android Keystore`.
    - Enroll (device PIN 1234): `Biometric unlock enabled`; Keystore row
      `Software-backed — this device reports no hardware keystore; the key is still
      Keystore-wrapped`; `biometric.json` 151 B `-rw-------` present.
    - Lock → biometric prompt → PIN → vault unlocked; Settings label still Software-backed.
    - Disable: `Biometric unlock turned off`, Keystore row back to Off, `biometric.json`
      deleted.
  - Not exercised on hardware: StrongBox-backed key creation, a TEE-backed report, and the
    `StrongBoxUnavailableException` fallback (the emulator exposes neither StrongBox nor a
    hardware-backed keystore, so it honestly reports Software-backed). API 26–30
    `isInsideSecureHardware` path not exercised (AVD is API 34).
  - **Released as Android v0.6.0** (`android-v0.6.0`, asset `authx-native-v0.6.0.apk`,
    3,573,112 B, SHA-256
    `984c07dcb2e859ef1dbc9a3aa395b3f992d80c4629236375e6cfe31e7f4997eb`, commit `923f73a`,
    release id 166 on `xeroneon/authx-releases`, verified anonymously; upgrades v0.5.0 in
    place).
- **M7 — visual refresh: brand icons, smooth progress bar, modern design. shipped 2026-12-26.**
  - **Bundled brand glyphs (offline).** `ui/theme/BrandGlyphs.kt` (38 KB generated table)
    carries Simple Icons v16.41.0 (CC0-1.0) 24×24 path data + brand tile colors for 48
    services (google/gmail/youtube, github/gitlab/bitbucket, microsoft/outlook, apple,
    amazon/aws, discord, instagram/whatsapp/facebook, dropbox, reddit, steam, twitch, x,
    proton, cloudflare, paypal, binance, coinbase, slack, openai, netlify, spotify, netflix,
    pinterest, npm, snapchat, bitwarden, 1password, digitalocean, heroku, vercel, notion,
    docker, zoom, jira, atlassian, okta, auth0, linkedin, telegram, signal). Attribution in
    new `CREDITS.md`. Nothing fetched at runtime; still no INTERNET permission.
    `IssuerBadge(brand: String? = null)` + `IssuerBadges.badgeFor/brandFor`; rules extended
    (gmail/youtube/outlook/aws split out, 28 extra services) while keeping the original 20
    palette indices and `PALETTE_SIZE` (existing color tests unchanged).
    `IssuerBadgeTile` draws the glyph from a cached `ImageVector`
    (`PathParser().parsePathString(path).toNodes()` → `ImageVector.Builder`, `Image` with
    `ColorFilter.tint`), ink by tile luminance, subtle border on near-black tiles; monogram
    fallback for unknown issuers.
  - **Smooth TOTP bar.** `VaultScreen.TotpProgressRail(periodMs, periodIndex)`: per-card
    `Animatable(1f)` snaps to the true remaining fraction and linearly `tween`s to 0 over the
    remaining milliseconds, restarted at the period boundary from the 200 ms ticker. Canvas
    reads the animatable inside the draw scope (draw invalidation per frame, no per-frame
    recomposition), draws a 5 dp rounded track + gradient fill (fixed full-width gradient,
    strong teal → soft tail). Replaces `LinearProgressIndicator` stepped on the 200 ms tick.
  - **Design pass.** Tokens: deeper ink dark (`bgDark #070E14`, `surfaceDark #0F1A22`,
    `surfaceContainer`, `outlineSoft`) and cool porcelain light (`#F2F7F8` / white), teal
    accent; `AuthXTheme` custom typography weights and rounded `Shapes`
    (12/16/20/26/32 dp), full M3 surface/outline roles. `Modifier.vaultBackground()`: vertical
    wash + radial teal glow top-right (+ faint cyan glint bottom-left in dark). Reworked:
    `VaultScreen` (emblem header + “N accounts · unlocked”, filled rounded search, capsule
    folder chips, 24 dp bordered cards, 44 dp brand tile, 28 sp monospace code hero,
    `StatusPill` timer/Copied, HOTP counter pill + filled tonal “Next code”, tonal circular
    icon buttons, rounded FAB, richer empty state), `UnlockScreen`/`SetupScreen` (hero tile
    + bordered form card + rounded fields/buttons), `SettingsScreen` (vaultBackground, 20 dp
    bordered rows, teal section labels, notice cards with border), `AccountFormScreen`
    (filled rounded fields via `authxFieldColors()`, segmented `PillToggle` with selected
    primary pill, shaped buttons), `Controls.kt` (`IssuerBadgeTile`, tonal `GlyphButton`
    circle, gradient `VaultMark`, `authxFieldColors()`), scanner permission button shape.
    All QA strings preserved (`Lock vault`, `Settings`, `Search accounts`, `Next code`,
    `HOTP · Counter N`, etc.).
  - Tests: **140 JVM** (+1 IssuerBadgesTest brand assertions incl. near-miss Xero/null and
    pinterest/zoom/notion slugs; +2 `BrandGlyphsTest`: every curated service has a bundled
    glyph, all paths are non-trivial `M`-starting SVG data; FAILED 0).
  - Emulator QA (Android 14): a temporary QA-only build with `FLAG_SECURE` disabled took
    light/dark screenshots (scratch `shots/01..09`) — pixel checks confirmed GitHub tile
    `#24292F` + white glyph, ACME palette tile purple with “AC” monogram, teal FAB with white
    plus, dark surface/bg `#0E1920`/`#050B10` with `#2DD4BF` accents; tesseract OCR + bounds
    check showed no clipped labels on vault/unlock/settings/add in light mode; 6 rapid
    `screencap`s showed the progress bar edge advancing continuously (x ≈ 964 → 774 → 590 →
    492; screencap itself costs ~2 s on this emulator). `FLAG_SECURE` was then restored for
    the release build. Vision-analyze was unavailable (OpenRouter ZDR guardrail), so visual
    review used pixel/OCR probes instead of a model's eyes.
  - **Released as Android v0.7.0** (`android-v0.7.0`, asset `authx-native-v0.7.0.apk`,
    3,628,288 B, SHA-256
    `d1171c2658286c934faf6bf50bd745196a41ff14403f23ffba55646dccc9be8c`, commit `9a61a1d`,
    release id 172 on `xeroneon/authx-releases`, verified anonymously; final APK restores
    `FLAG_SECURE` (screencap 0 bytes) and upgrades v0.6.0 keeping the vault).
- **M8 — Material You appearance option + accessibility pass. shipped 2026-12-26.**
  - **Material You colors option:** Settings → Appearance → “Material You colors” switch
    (off by default). `core/Appearance.kt` (pure: `KEY_DYNAMIC_COLOR = "dynamic_color"`,
    `DYNAMIC_COLOR_MIN_SDK = 31`, `dynamicColorSupported(sdkInt)`,
    `dynamicColorSubtitle(supported, enabled)`); `ui/theme/ThemeStore.kt` persists in the
    existing `authx_prefs` file. `AuthXTheme(dark, dynamicColor, content)` uses Material 3
    `dynamicLightColorScheme(context)` / `dynamicDarkColorScheme(context)` on API 31+ and
    the custom teal/ink schemes otherwise. Controller exposes `dynamicColorSupported`,
    `dynamicColor`, `setDynamicColorEnabled()`; `MainActivity` passes
    `controller.dynamicColor` so toggling applies live; `AutofillAuthActivity` reads the
    same pref for its unlock theme. `vaultBackground()` derives its bottom wash with
    `lerp(background, black/primary)` and its dark glint from `colorScheme.tertiary` (the
    custom schemes now define cyan/mint tertiaries), so backdrop + glow follow wallpaper
    colors. On Android 11 and older the row is disabled with “Not available on this Android
    version — needs Android 12 or newer”. System light/dark still followed always; no new
    dependency/permission; default stays AuthX teal.
  - **Accessibility pass:** `PillToggle` rebuilt to `selectableGroup()` +
    per-option `selectable(role = Role.RadioButton)`, 48 dp rows (was 38 dp), 14 dp segment
    corners in an 18 dp container — uiautomator now reports checkable/checked for radio
    controls (`Immediately` checked, `15 s`/`1 min` not; TOTP/HOTP; Manual/Paste link).
    New `SwitchRow` uses `toggleable(role = Role.Switch)` around title + state-describing
    subtitle with a single `Switch(onCheckedChange = null)` target. All appearance state is
    stated in text too (not color alone). Icon concepts use high-contrast plates, the r=33
    safe zone verified by raster, and separate monochrome shapes for themed icons.
  - Tests: **143 JVM** (+3 `AppearanceTest`: support threshold, subtitles, stable pref key;
    FAILED 0).
  - Emulator QA (Android 14; QA release build with `FLAG_SECURE` temporarily disabled for
    screenshots, then restored before the final build): Settings → Appearance showed
    `Material You colors` Off; tapping the row flips checked=true and subtitle to `On —
    following your wallpaper and system colors`, prefs `dynamic_color=true`; screenshot
    pixels confirmed the scheme change in light mode (primary `#0F766E` → `#495D92`,
    background `#EFF5F5` → `#F7F5FD`, cards `#FCFDFD` → `#F8F7FE`) and dark mode
    (surfaces `#121317`, primary `#B2C5FF`); force-stop/relaunch kept On; toggling off
    reverted to teal (`#2DD4BF` dark accents / `#0F766E` light) and persisted
    `dynamic_color=false` across a restart. Add-account form: Manual checked=true / Paste
    link false; TOTP checked=true / HOTP false; tapping HOTP flipped both; Cancel returned
    to vault. Not run: TalkBack spoken-output session, 200% font scale, RTL, API 26–30
    (row disabled path is unit-tested only), OEM wallpaper palettes.
  - **Launcher icon redesign:** three concepts + previews/masters in
    `docs/icon-concepts/` (A Open Ring, B Six Code, C Arch A) with raster safe-zone proofs
    (27.34 / 28.41 / 29.95 ≤ 33.00), monochrome shapes and comparison sheet. **`res/`
    untouched — awaiting the user's pick before applying.**
  - QA screenshots contain live test-vault codes — scratch only, never committed.
  - **Released as Android v0.8.0** (`android-v0.8.0`, asset `authx-native-v0.8.0.apk`,
    3,644,672 B, SHA-256
    `4cc089105c4256c11fd17569592195ac461e4b531dd6e06d46227bf0f6a78da0`, commit `096f84a`,
    release id 177 on `xeroneon/authx-releases`, verified anonymously; final signed APK
    upgrades v0.7.0 keeping the vault and keeps `FLAG_SECURE` (screencap is an all-black
    frame); live toggle re-verified on the release APK).
- **M9 — launcher icon redesign: Open Ring applied. shipped 2026-12-26.**
  - Picked **Option A — Open Ring** from the M8 concepts (`docs/icon-concepts/`,
    `generate.py` geometry: 300° countdown arc r=21.5 stroke 8.5 + bright head dot r=5.8 +
    white keyhole, max glyph radius 27.34 < 33 safe zone).
  - `res/drawable/ic_launcher_background.xml`: full-bleed 108dp vector, `aapt:attr`
    linear gradient `#0D1F29 → #04090D` plus radial glow `#0F766E` (α .58/.16/0).
    `ic_launcher_foreground.xml`: arc `#2DD4BF`, head dot `#99F6E4`, keyhole `#F2F7F8`.
    `ic_launcher_monochrome.xml`: same silhouette all `#FFFFFF` for themed icons.
  - Adaptive wiring split by API level: `mipmap-anydpi-v26/ic_launcher[_round].xml` carry
    background+foreground only (older platforms don't see an unknown `<monochrome>` tag);
    new `mipmap-anydpi-v33/ic_launcher[_round].xml` add `<monochrome>` (Android 13+
    themed icons, accessible monochrome silhouette / wallpaper tint).
  - `ic_tile_authx.xml` (Quick Settings tile) stays the stock lock glyph (not part of this
    pass); B/C concepts kept only as documentation of rejected alternatives.
  - Verified on Android 14 emulator: 143 JVM tests pass; signed release installed over
    v0.8.0 keeping the vault; Settings → App info showed the new adaptive icon rendered
    (pixel probes + ASCII map: dark ink plate, `#2DD4BF` arc, `#99F6E4` head dot, `#F2F7F8`
    keyhole). `aapt2 dump resources` shows `mipmap/ic_launcher` default (`anydpi`, from the
    v26 file) + `anydpi-v33`; xmltree of the default has background+foreground only while
    v33 adds `<monochrome>`; same for round. App launch still locked on the vault and
    `FLAG_SECURE` holds (screencap empty). Not visually checked on device: themed
    (monochrome) launcher icon rendering and launcher home-screen cache refresh.
  - **Released as Android v0.9.0** (`android-v0.9.0`, asset `authx-native-v0.9.0.apk`,
    3,646,660 B, SHA-256
    `aa45b6dfd6b34081e3dbe501f3d27a6c8c6d9279b6b6e27682184e6a97ce2bfb`, commit `74192ea`,
    release id 181 on `xeroneon/authx-releases`, verified anonymously).
- **M10 — importers, import preview, backup health. shipped 2026-12-26 (v1.0.0).**
  - `core/GoogleMigration.kt`: pure-Kotlin decoder for Google Authenticator's
    `otpauth-migration://offline?data=…` payload (URL-safe/base64 accepted, minimal
    protobuf wire reader for MigrationPayload/OtpParameters with unknown-field skipping;
    TOTP/HOTP, 6/8 digits, SHA1/SHA256/SHA512, counter; unsupported entries counted as
    skipped; malformed input → IllegalArgumentException with a short message). Added
    `Base32.encode(bytes)` (no padding) for GA's raw secret bytes. Verified in Add account
    → Scan QR and Paste link, and via Settings → Import file.
  - `core/ExtraImports.kt`: tolerant **Aegis plain JSON** (`db.entries`, `info.secret/algo/
    digits/period/counter`, name/issuer normalization, steam/unknown skipped) and **2FAS
    JSON** (`services[].otp.token/account/issuer/period/digits/algorithm`, HOTP counter,
    legacy top-level secret) parsers; encrypted Aegis (`db` is a string) is detected and
    rejected with “Encrypted Aegis backups aren't supported — export an unencrypted Aegis
    backup from Aegis”. `ImportKind` extended with `AegisPlain`, `AegisEncrypted`,
    `TwoFasPlain`, `GoogleMigration`; `ImportDetector` unchanged for existing kinds.
  - **Import preview:** core `planImport(existing, incoming) → ImportPlan(toImport,
    duplicates)` shares the merge key with `mergeAccounts`. Controller `ImportPreview`
    state holds incoming accounts + counts + up to 6 sample titles; every new import path
    (text, Google migration file/link, Aegis, 2FAS, decrypted AuthX backup, decrypted Ente
    export) goes through `queueImport` and shows the shared `ImportPreviewDialog` (rendered
    from AuthXApp so it works over Settings, vault, paste form or scanner). Nothing is
    written until “Import N”; Cancel leaves the vault untouched; all-duplicate imports
    still show the old “Nothing new — all N accounts already in the vault” notice.
  - **Backup health:** `core/BackupHealth.kt` (`last_backup_at`, relative status, 7-day
    stale threshold, nudge text). Successful encrypted export records the timestamp;
    Settings → Backup adds a `Backup health` `InfoRow`; the vault list shows a clickable
    nudge when there is no encrypted backup yet or it is ≥7 days old. Plain-text exports
    do not update the timestamp.
  - Emulator QA (Android 14, signed release over v0.9.0 keeping 6-account vault): started
    “No encrypted backup yet” nudge + Settings `Never`; exported encrypted backup with a
    passphrase through SAF → notice “Encrypted backup saved (6 accounts)”, Settings
    `Backup health` `Last backup: just now`, vault nudge gone. Aegis preview (`2 new
    accounts will be imported`, sample titles, `1 unsupported or unreadable entry skipped`)
    → Cancel left vault at 6; Aegis confirm → 8; 2FAS confirm → 10; Google migration file
    confirm (2 new, 1 MD5 entry skipped) → 12; re-import 2FAS → `Nothing new — all 2
    accounts already in the vault`; encrypted Aegis error shown; paste-link migration URI
    (1 new `Paste Test — paste@example.com`) previewed → 13, repeat paste showed `Nothing
    new — all 1 account already in the vault`; deleted GitHub then imported the exported
    AuthX backup with its passphrase → preview `1 new account will be imported · 5 already
    in your vault` → `Imported 1 account · skipped 5 duplicates` → back to 13 accounts.
    Not exercised: camera QR scanning of a real GA QR (same `GoogleMigration.parse` path
    covered by paste/file + JVM tests), real Aegis/2FAS exports from their apps.
- **M11 — privacy screen, sensitive clipboard, tile glyph, About & licenses, unlock
  throttling. shipped 2026-12-26 (v1.0.0).**
  - **Privacy screen:** `core/PrivacyMode.kt` (`KEY_PRIVACY_SCREEN="privacy_screen"`,
    settings subtitles, `maskCode`, tile text), persisted in `authx_prefs`; controller
    `privacyScreen`/`setPrivacyScreenEnabled`; Settings → Appearance switch row. Vault
    cards mask the code as `••• •••` / `•••• ••••` / `••••• •••••` and show a `Tap to
    reveal` pill until tapped; first tap reveals only that account, second tap copies;
    revealed state resets on lock/relock. HOTP counter + `Next code` remain visible. The
    Quick Settings tile reads the same pref and shows `Hidden — tap to open`, copying
    nothing and opening the app when tapped (locked tile unchanged; normal tile still
    shows the first code).
  - **Clipboard:** `ClipboardSupport.copyCode` flags clips with
    `ClipDescription.EXTRA_IS_SENSITIVE` on API 33+ (system clipboard previews don't show
    the code) while keeping 30 s auto-clear; added `copyText()` for non-secret URLs.
  - **Quick Settings tile glyph:** `res/drawable/ic_tile_authx.xml` replaced with the
    Open Ring mark scaled to 24dp (arc + head dot + keyhole, single-colour white).
  - **About & licenses:** `core/AboutInfo.kt` + `ui/screens/AboutScreen.kt` +
    `AppScreen.About` (open from Settings → About → About & licenses, Back returns to
    Settings): version/build, description, privacy line, AGPL-3.0 license + URL, Simple
    Icons CC0 credit, Forgejo and GitHub source URLs with Copy buttons (`copyText`, local
    feedback, no network).
  - **Unlock throttling:** `core/UnlockThrottle.kt` — first two wrong passphrase attempts
    fail immediately; 3rd imposes 5 s, 4th 15 s, 5th+ 30 s; attempts during the window
    return `Too many attempts — try again in N s` without running PBKDF2; success resets.
    Applied to passphrase unlock (not biometric unlock); in-memory only (app restart
    clears it). `AuthXController.unlock`/`unlockWithDek` updated.
  - Emulator QA: Privacy screen on → every visible card masked + `Tap to reveal` and no
    live digits (scroll also checked), tapping a card revealed exactly one code and left
    others hidden; lock/re-unlock re-hid all; Settings subtitle changed Off/On; Quick
    Settings showed `AuthX, Hidden — tap to open`, click opened app; with privacy off the
    tile showed `AuthX, 1684 8329 · 2FAS HOTP #5`. About screen showed `Version 1.0.0
    (build 10000)`, AGPL, Simple Icons credit, source URLs; Copy URL pasted into the
    vault search field (`https://www.gnu.org/licenses/agpl-3.0.html`) and search cleared.
    Throttle: wrong #1/#2 → plain wrong message; #3 → `Wrong passphrase or damaged vault —
    try again in 5 s`; immediate retry in the window → `Too many attempts — try again in N
    s`; after waiting, correct passphrase unlocked to 13 accounts. Not exercised: tile
    glyph pixels (text/state verified via uiautomator; XML compiled), sensitivity flag in
    system clipboard preview on a real Android 13+ device, TalkBack/200% text.
- **M12 — robustness tests, build integrity, device QA checklist. shipped 2026-12-26
  (v1.0.0).**
  - `core/RobustnessTest.kt` adds deterministic seeded fuzz-style checks:
    `ImportDetector` never throws on 600 random strings + 5000-deep JSON opener;
    `OtpAuthParser`, `GoogleMigration` (random URIs + random base64 protobuf bytes),
    `AegisImport`, `TwoFasImport` throw only typed IllegalArgumentException on malformed
    input; `OtpAuthTextParser`/`QrDecoder` never throw; malformed AuthX backups throw
    VaultCryptoException and malformed Ente files EnteImportException; `planImport`
    matches merge semantics. Totals: **177 JVM tests** (143 prior + GoogleMigration 8 +
    ExtraImports 7 + BackupHealth 4 + UnlockThrottle 4 + PrivacyMode 4 + Robustness 7).
  - **Build integrity:** `dependencyLocking { lockAllConfigurations() }` in
    `apps/android/app/build.gradle.kts` with committed `app/gradle.lockfile` (265 lines),
    and committed `gradle/verification-metadata.xml` (~3370 lines of SHA-256 checksums)
    covering app deps, plugin classpath, aapt2 and lint-vital's detached configuration
    (generated with `--write-verification-metadata sha256 :app:testDebugUnitTest` plus
    `:app:lintVitalAnalyzeRelease`; verify by running the normal build — lint failed once
    until lint's artifacts were included). No new runtime dependencies.
  - **Device QA:** `docs/device-qa.md` checklist for what the API-34 emulator can't cover:
    StrongBox/TEE key, real fingerprint/face, themed monochrome launcher icon, QS tile UI,
    real GA camera QR, third-party autofill fields, API 26–30 paths. This host has only the
    API-34 image and no phone attached, so those items remain pending real hardware.
  - **Released as Android v1.0.0** (`android-v1.0.0`, asset `authx-native-v1.0.0.apk`,
    3,687,656 B, SHA-256
    `e924dfa0d0d77faa5276e58ece4f4a3b49975838acc257acee58bfe3da87cb67`, commit `a6396da`,
    release id 191 on `xeroneon/authx-releases`, verified anonymously: download + sha256 +
    badging 10000/1.0.0 + apksigner cert + permissions).
- **M13 — Paper Signal restyle + appearance modes. shipped 2026-12-29 (v1.1.0).**
  - Approved `design/paper-signal/` mockup implemented in Compose: `AxPaperSignal` /
    `AxCarbonSignal` tokens (`AxPaper #F0EFE8`, `AxPaperHi #FBFAF4`, `AxInk #0A0B09`,
    `AxLimeDefault #C8FF14`, `AxAlert #FF5A1F`), bundled Archivo variable + Anton + IBM
    Plex Mono fonts, die-cut `AxCut` cards/tickets/slabs, hard offset shadows, grain,
    compact corner wedge, `LOCAL ONLY` ticket sticker, proof barcode and the Open Ring
    mark kept inside its die-cut tile. Every screen restyled: Setup, Unlock, Vault
    (compact ink receipt slab sized to account count, accent/lime top rail, search,
    chips, copied row), Add/Edit account, Settings, About, QR scanner, Autofill auth
    and Import preview dialog.
  - Appearance follows MailX/DriveX: `Appearance.ThemeMode` = `System` (default) /
    `Paper` (light) / `Carbon` (dark) stored as `theme`; `Material You accent`
    (`dynamic_accent`, Android 12+ only, on by default matching MailX/DriveX) runs
    `materialYouAccent()` over the system dynamic primary while paper/ink stay Paper
    Signal, off uses Signal lime; `dynamic_color` migrates; below API 31 the switch is
    disabled with the Android 12+ explanation. Controller exposes `themeMode`,
    `dynamicAccent`, `updateThemeMode`, `setDynamicAccentEnabled`; MainActivity applies
    live; AutofillAuthActivity reads ThemeStore. Segmented control uses radio semantics
    (checkable/checked verified), accent switch uses switch semantics.
  - QA: **178 JVM tests** (AppearanceTest rewritten: ThemeMode parsing/labels, dynamic
    accent support at 31, subtitles, keys). Lint-vital + R8 release build pass with
    dependency locks/verification. Emulator: signed v1.1.0 installed over signed
    v1.0.0 keeping vault + GitHub test account; default fresh prefs show System +
    Material You accent On; toggling Carbon + Material You off persists
    `theme=dark`, `dynamic_accent=false` across force-stop/relaunch and shows `Off —
    using the Signal lime accent`; Paper/System and Material You on/off behaved live
    in the debug QA build (FLAG_SECURE temporarily off for visual captures, restored
    before release). Visual QA covered Unlock, Vault, Settings, Add account, About and
    QR camera/permission states in Paper + Material You and Carbon + lime; enabling
    the final release restored FLAG_SECURE (app content blocked in screencap; only the
    system navigation gesture bar visible). No screenshots of an unlocked vault are
    committed. Not exercised: physical-device hardware/API 26–30 paths (see
    `docs/device-qa.md`).
  - **Released as Android v1.1.0** (`android-v1.1.0`, asset `authx-native-v1.1.0.apk`,
    4,232,441 bytes, SHA-256
    `7e6bf18de1864ff7e436af34e7bfb4cfc3d2aebe864cc73d2effc005addc5a4c`, source commit
    `fc57bcc`, release id 253 on `xeroneon/authx-releases`, verified anonymously:
    download + sha256 + badging 10100/1.1.0 + apksigner cert + permissions — same cert
    `b6a7369f…d7be`, no INTERNET).
- **v1.1.1 — Paper Signal launcher icon + T3 Code project icon. shipped 2026-12-29.**
  - `docs/icon-concepts/` Option D: adaptive `ic_launcher_background` = warm paper
    (`#F0EFE8`) + acid-lime (`#C8FF14`) `M108,0 V108 H0 Z` wedge; `ic_launcher_foreground`
    = ×0.93 chamfered ink (`#0A0B09`) slab + lime Open Ring (head dot at arc end
    `#FBFAF4`, paper keyhole `#F0EFE8`); `ic_launcher_monochrome` = slab outline + ring +
    keyhole white alpha mask (themed icons); glyph max radius **29.11 dp** inside r=33
    safe circle. Quick Settings `ic_tile_authx` keeps the bold 24 dp Open Ring with the
    head dot moved to the upper-right arc end. `assets/icon.svg` is the MailX/DriveX-style
    family tile (104-unit rounded-square clip, paper + lime wedge, x0.93 mark) and is also
    the T3 Code project icon. `generate.py` now writes Option D master/sheet and a 4-row
    comparison; docs icon README and root README updated.
  - **T3 Code project** `4166ff68-3f8a-4921-bbd2-3a857a7e8b66`: `t3_project_update` set
    `faviconPath=/home/hermes/.t3/projects/authx/assets/icon.svg` and cleared
    `projectIcon` (`null`; old lucide shield-check teal) — verified in
    `projection_projects`.
  - QA: **178 JVM tests**; lint-vital + R8 release build with dependency locks/verification.
    Android 14 emulator: signed v1.1.1 installed over signed v1.1.0 keeping vault, GitHub
    account and `theme=system` / `dynamic_accent=true`; Unlock shows `AUTHX V1.1.1`;
    Settings → Apps → AuthX rendered the new adaptive tile — pixel probes confirm paper
    `#F0EFE8`, lime `#C8FF14`, ink `#0A0B09`; 106 px tile and 73 px ink slab share the same
    center (no clipping/offset). `FLAG_SECURE` still blocks app content. QS tile geometry
    compiled; physical launcher/themed-icon and QS UI rendering remain in
    `docs/device-qa.md`.
  - **Released as Android v1.1.1** (`android-v1.1.1`, asset `authx-native-v1.1.1.apk`,
    4,231,629 bytes, SHA-256
    `3d599104be560a4f42f04855da3f2b4969513b090270f93bd3d7a6f92d688951`, source commit
    `3ae51b0`, release id 255 on `xeroneon/authx-releases`, verified anonymously: download
    + sha256 + badging 10101/1.1.1 + apksigner cert `b6a7369f…d7be` + permissions, no
    INTERNET; installed device APK hash matches the published asset).
- **Next: backlog** (none open — all extra suggestions implemented in v1.0.0). **Play Store
  distribution: skipped for now (owner decision, 2026-12-26)** — stay Forgejo / Obtainium.
  Any cloud sync remains a new product decision (would add a network permission).

### Milestone ladder

- **M1 — encrypted vault + codes.** DONE 2026-12-25 (see above).
- **M2 — QR scan + Ente import + backup.** DONE 2026-12-25 (see above).
- **M3 — daily-driver polish.** DONE 2026-12-25 (see above).
- **M4 — optional native integrations.** DONE 2026-12-25 (see above).
- **M5 — HOTP accounts.** DONE 2026-12-26 (see above).
- **M6 — hardware-backed key protection & attestation notes.** DONE 2026-12-26 (see above).
- **M7 — visual refresh: brand icons, smooth progress, modern design.** DONE 2026-12-26 (see above).
- **M8 — Material You appearance option + accessibility pass.** DONE 2026-12-26 (see above);
  launcher icon concepts picked in M9.
- **M9 — launcher icon redesign (Open Ring).** DONE 2026-12-26 (see above).
- **M10 — importers (Google migration, Aegis, 2FAS), import preview, backup health.**
  DONE 2026-12-26 (see above).
- **M11 — privacy screen, sensitive clipboard, tile glyph, About & licenses, unlock
  throttling.** DONE 2026-12-26 (see above).
- **M12 — parser robustness tests, dependency verification/locks, device QA checklist.**
  DONE 2026-12-26 (see above).
- **Play Store distribution:** skipped for now (owner decision, 2026-12-26).
- **Backlog:** none open. Cloud sync remains a new product decision (would add a network
  permission).
- **Dropped from scope (owner decision, 2026-12-26):** Wear OS companion and iOS client.
  AuthX stays an Android-only app.

### Invariants any AuthX change must keep

- **No secret or code in plaintext at rest, in logs, or in crash output.** Never `Log.d` a
  secret/code/URI; the vault file on disk is ciphertext only.
- **No INTERNET permission** unless a milestone explicitly adds a transport — and that is a
  product decision, not an implementation detail. The app must stay fully functional offline
  and with airplane mode on. Since M3 the permissions are `CAMERA` (QR scanner), normal
  library perms `USE_BIOMETRIC`/`USE_FINGERPRINT` (BiometricPrompt) + androidx's self-scoped
  receiver permission; never add INTERNET or storage permissions (use SAF).
- **`core/` has no `android.*` imports** and is unit-tested on the JVM. Crypto (incl. pure
  Kotlin ChaCha20/secretstream, Argon2 via BouncyCastle), Base32, `otpauth://` parsing,
  import/export formats, formatting, models, QR decode (ZXing core) and the vault file
  manager (`java.io` only) live there; Android code only wraps them.
- **Release keystore is single and permanent** for `dev.xeroneon.authx`; never regenerate it
  (existing installs could not update otherwise). Secrets live outside the repo in
  `~/.secrets/`, chmod 600, never committed or logged.
- **Codes screen screenshots blocked** (`FLAG_SECURE` on the activity) and clipboard auto-cleared
  30 s after a copy if unchanged (both shipped in M1).
- **Device clock** drives TOTP. No code is ever generated on a server.
- **Honest QA:** JVM tests + local release build + APK badging/cert/sha256 checks on this
  host; device-only flows (camera, biometrics) are flagged as manual QA when no phone is
  attached.

### Environment facts

- Build host: Hermes VM; `ANDROID_HOME=~/android-sdk` (platform 36, build-tools 36.0.0),
  `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`, serialize Gradle with
  `flock /tmp/orb-gradle.lock`.
- Release signing: `~/.secrets/authx/authx.keystore` (PKCS12, alias `authx`) and
  `~/.secrets/xeroneon-authx-android-signing.env` (`AUTHX_*` vars).
- Releases repo: `xeroneon/authx-releases` on Forgejo; publish via Forgejo API with a token
  from the `origin` remote (never printed).
