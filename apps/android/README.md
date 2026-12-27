# apps/android — native AuthX client (v1.0.0)

Kotlin + Jetpack Compose app for AuthX (`dev.xeroneon.authx`). Fully native — no WebView, no
Capacitor, no network permission (CAMERA + normal USE_BIOMETRIC/USE_FINGERPRINT only). See
[docs/PLAN.md](../../docs/PLAN.md) for the milestone plan and
[docs/build-apk.md](../../docs/build-apk.md) for builds and signed releases.

## What exists (M1–M12)

- **v1.0.0 additions (M10–M12):**
  - **Importers & preview (M10):** `core/GoogleMigration.kt` decodes Google Authenticator
    `otpauth-migration://` payloads (pure-Kotlin protobuf, QR/paste/file); `core/ExtraImports.kt`
    parses Aegis plain JSON and 2FAS JSON (encrypted Aegis gives a clear error);
    `core/Imports.kt` gains `ImportKind` values and `planImport`; every import previews new vs.
    existing accounts in `ui/components/ImportPreviewDialog.kt` before writing. `core/BackupHealth.kt`
    tracks `last_backup_at`; Settings shows `Backup health` and the vault list shows a stale-backup
    nudge.
  - **Privacy & polish (M11):** `core/PrivacyMode.kt` + Settings switch mask codes until tapped
    (`Tap to reveal`) and hide tile codes (`Hidden — tap to open`); `platform/ClipboardSupport.kt`
    flags code clips sensitive on API 33+ and adds `copyText`; `res/drawable/ic_tile_authx.xml`
    is the Open Ring glyph; `ui/screens/AboutScreen.kt` + `core/AboutInfo.kt` provide the offline
    About & licenses screen; `core/UnlockThrottle.kt` imposes escalating waits after repeated wrong
    passphrases.
  - **Hardening (M12):** `core/RobustnessTest.kt` fuzz/robustness tests (177 JVM tests total);
    dependency locks (`app/gradle.lockfile`) and checksum verification
    (`gradle/verification-metadata.xml`); real-device checklist in `docs/device-qa.md`.

- **Appearance & accessibility (M8):** Settings → Appearance → `Material You colors` switch
  (off by default; Android 12+) uses `dynamicLightColorScheme`/`dynamicDarkColorScheme`
  through `AuthXTheme(dynamicColor = …)`; persisted by `ui/theme/ThemeStore.kt` under
  `authx_prefs`/`dynamic_color`; pure rules + copy in `core/Appearance.kt`. `vaultBackground()`
  derives its gradient/glint from the active scheme. `PillToggle` uses radio semantics
  (`Role.RadioButton`, 48 dp targets); the appearance row uses `Role.Switch` toggle semantics.
  Launcher icon: adopted Option A (Open Ring) from `docs/icon-concepts/` in M9; `res/drawable/ic_launcher_{background,foreground,monochrome}.xml` + v26/v33 adaptive XMLs.

- **Visual refresh & brand glyphs (M7):** `ui/theme/BrandGlyphs.kt` bundles Simple Icons
  (CC0-1.0) path data + brand tile colors for 48 services; `IssuerBadges` returns a `brand`
  slug (palette fallback unchanged); `IssuerBadgeTile` renders the glyph via a cached
  `ImageVector` or monogram. `TotpProgressRail` in `VaultScreen` animates the countdown bar
  with a per-card linear `Animatable` at frame rate. New tokens, gradient backdrop
  (`vaultBackground()`), rounded shapes, restyled vault/unlock/setup/settings/form screens.
  See [CREDITS.md](../../CREDITS.md).

- **Hardware-backed key protection (M6):** `platform/BiometricVault.kt` creates the
  biometric-unlock Keystore key in StrongBox when the device advertises it (API 28+; falls
  back to TEE/software on `StrongBoxUnavailableException`), and `keySecurity()` reports the
  `KeyInfo` backing; `core/KeystoreProtection.kt` holds labels; Settings → Security shows a
  read-only **Keystore key protection** row. Details/limits in
  [SECURITY.md](../../SECURITY.md).
- **Encrypted vault** at `filesDir/vault/authx.vault`: AES-256-GCM payload encrypted with a
  random 256-bit data key (DEK), DEK wrapped by a PBKDF2-HMAC-SHA256 passphrase key
  (210 000 iterations, per-vault salt). Atomic write, fresh IV every save.
- **Setup + unlock screens** (passphrase ≥ 8 chars, masked with eye toggle). No recovery —
  the passphrase is the only way to decrypt the vault.
- **Biometric unlock** (optional): the same DEK is wrapped by a per-use authenticated
  AES-256-GCM key in Android Keystore (`platform/BiometricVault.kt`); the wrapped key lives in
  `filesDir/vault/biometric.json` (salt-bound, invalidated by new biometric enrolments or a
  changed vault). Unlock screen auto-prompts + has an "Unlock with biometrics" button;
  passphrase always works. Available on API 28+ (biometric) and API 30+ (biometric or device
  credential). Enroll/turn off in Settings → Security.
- **Security settings** (Settings screen): biometric unlock, auto-lock delay
  (Immediately / 15 s / 1 min), change passphrase (re-wraps the DEK with a fresh salt; turns
  biometric unlock off), backup & restore.
- **Account list**: live 6/8-digit TOTP codes (SHA-1/256/512), per-second countdown bar,
  case-insensitive sort, bundled monogram badges + palette (no network), search field,
  folder chips, tap a card to copy (clipboard auto-clears after 30 s if unchanged), pencil
  button to edit, automatic-date-&-time warning when the device disables auto time.
- **Add / edit / delete**: manual entry (issuer, label, folder, Base32 secret, advanced
  algorithm/digits/period), paste an `otpauth://totp/...` link, or **scan a QR code**
  (CameraX + ZXing core); delete behind a confirm dialog.
- **Settings — Backup & restore**:
  - Export encrypted backup (`authx-backup-*.json`, backup passphrase, PBKDF2 + AES-256-GCM).
  - Export plain text (`authx-codes-*.txt`, `otpauth://` lines) behind a warning.
  - Import file: AuthX backup, **Ente Auth encrypted export** (Argon2id + libsodium
    secretstream v1) or otpauth text (Ente plain text / HTML or generic). Merges by
    (secret, issuer, label) and skips duplicates; reports counts.
- **Security**: `FLAG_SECURE` (no screenshots/recording), auto-lock when the app is stopped
  (immediately or after the configured grace period; suppressed only while our SAF file
  picker is in front), `allowBackup="false"`, permissions: `CAMERA` (QR) +
  `USE_BIOMETRIC`/`USE_FINGERPRINT` (normal, BiometricPrompt) — no INTERNET, no storage.
- **HOTP accounts (M5):** `VaultAccount.type: OtpType` (`TOTP`/`HOTP`), `counter: Long`.
  `codeAt` uses `TotpEngine.hotp` for HOTP; parser accepts `otpauth://hotp/…&counter=N`
  (required non-negative counter); exporter emits `counter=` for HOTP; merge is type-aware
  and never resets an existing counter. Cards show `HOTP · Counter N` + **Next code**
  (advances + saves); form has Type TOTP/HOTP and a Counter field; autofill rows carry
  `· HOTP #N` (no auto-increment — advance in the app).
- **AutofillService** (`autofill/`): offers TOTP codes for OTP fields in other apps — one
  dataset per account (ranked by the requesting app's label via a launcher `<queries>`
  declaration) when the vault is unlocked in the running app, or an "Unlock AuthX" dataset
  that opens `AutofillAuthActivity` (passphrase / biometric) and returns datasets without
  keeping the vault open. Never saves credentials; `core/OtpFieldMatcher.kt` holds the
  field/ranking heuristics.
- **Quick Settings tile** (`tile/AuthxTileService.kt`): while unlocked shows the first
  account's live code (`<code> · <title>`) and copies it on tap (30 s clipboard auto-clear
  shared via `platform/ClipboardSupport.kt`); when locked shows "Locked — tap to open" and
  launches the app.
- **Process-wide session** (`platform/VaultSession.kt`): unlocked account snapshot shared
  with the tile/autofill; cleared on lock and at controller creation.
- **Back navigation** (system back) on forms, settings and scanner.

## Layout

```
app/src/main/java/dev/xeroneon/authx/
  MainActivity.kt          FragmentActivity entry; FLAG_SECURE; onStop -> onAppStopped; onResume -> onAppResumed
  AuthXController.kt       state machine: screens, vault ops, backup/import, biometric, passphrase, auto-lock timer
  platform/BiometricVault.kt  Android Keystore key + BiometricPrompt CryptoObject wrap/unwrap
  platform/VaultSession.kt    process-wide unlocked account snapshot for tile/autofill
  platform/ClipboardSupport.kt  copy code + clear clipboard after 30 s
  autofill/AuthxAutofillService.kt  AutofillService for OTP fields
  autofill/AutofillResponses.kt     dataset/FillResponse builder, app label lookup
  autofill/AutofillAuthActivity.kt  unlock-for-autofill activity (passphrase/biometric)
  tile/AuthxTileService.kt    Quick Settings tile (live code / copy / open app)
  core/OtpFieldMatcher.kt  OTP field heuristics + account ranking
  core/KeystoreProtection.kt  Keystore backing labels + Settings subtitles (M6)
  ui/theme/BrandGlyphs.kt  bundled service brand glyph path data + tile colors (M7)
  ui/theme/ThemeStore.kt   persists appearance choice (dynamic_color) in authx_prefs (M8)
  core/Appearance.kt       Material You support rule + Settings subtitles (M8)
  core/TotpEngine.kt       pure Kotlin HOTP/TOTP + Base32
  core/VaultCrypto.kt      envelope JSON + PBKDF2 + AES-256-GCM wrap/encrypt helpers
  core/VaultModels.kt      VaultAccount / VaultPayload, display + sort helpers
  core/VaultManager.kt     vault file lifecycle (create/unlock/unlockWithDek/changePassphrase/write)
  core/VaultBackup.kt      encrypted AuthX backup encode/decode
  core/BiometricBlob.kt    biometric.json format codec + validation
  core/AccountQuery.kt     search filter + folder listing
  core/IssuerBadges.kt     deterministic monogram + curated color index
  core/OtpAuthParser.kt    otpauth:// link parser
  core/Imports.kt          import detection, otpauth text import/export, merge logic
  core/EnteBackup.kt       Ente Auth encrypted export (Argon2id + secretstream)
  core/SecretStream.kt     libsodium crypto_secretstream_xchacha20poly1305 reader
  core/ChaCha20.kt         pure-Kotlin ChaCha20 / HChaCha20 primitives
  core/QrDecoder.kt        ZXing QR decode over a luminance plane
  core/CodeFormat.kt       code display formatting + Base32 secret normalization
  ui/AuthXApp.kt           screen navigation
  ui/screens/              Setup, Unlock, Vault, AccountForm, Settings, QrScanner
  ui/components/           Glyphs (Canvas), VaultMark, IssuerBadgeTile, PasswordField, PillToggle, GlyphButton
  ui/theme/                AuthX tokens + Material3 theme + IssuerPalette
```

## Build / test

```bash
cd apps/android
export ANDROID_HOME="$HOME/android-sdk" JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:testDebugUnitTest
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:assembleDebug
# release is R8-minified (app/proguard-rules.pro) — see docs/build-apk.md
```

JVM tests: 143 (RFC 4226 HOTP + RFC 6238 TOTP vectors, vault crypto round-trip + tamper
detection, vault file lifecycle + passphrase change + DEK unlock, otpauth parser incl. HOTP
counter validation, models/format, backup round-trip/tamper incl. HOTP, Ente export
fixtures from libsodium/PyNaCl, text import/export + type-aware merge, QR decode of
generated QR images, search/folder filtering, issuer badges, bundled brand glyph coverage,
biometric blob codec, OTP field detection + account ranking, Keystore backing labels,
appearance rules/subtitles).

Note: the manifest also registers `AutofillAuthActivity`, `AuthxAutofillService`
(`BIND_AUTOFILL_SERVICE`) and `AuthxTileService` (`BIND_QUICK_SETTINGS_TILE`); these add no
`uses-permission` entries.
