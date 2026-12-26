# apps/android — native AuthX client (M1)

Kotlin + Jetpack Compose app for AuthX (`dev.xeroneon.authx`). Fully native — no WebView, no
Capacitor, no network permission. See [docs/PLAN.md](../../docs/PLAN.md) for the milestone
plan and [docs/build-apk.md](../../docs/build-apk.md) for builds and signed releases.

## What exists (M1)

- **Encrypted vault** at `filesDir/vault/authx.vault`: AES-256-GCM payload encrypted with a
  random 256-bit data key (DEK), DEK wrapped by a PBKDF2-HMAC-SHA256 passphrase key
  (210 000 iterations, per-vault salt). Atomic write, fresh IV every save.
- **Setup + unlock screens** (passphrase ≥ 8 chars, masked with eye toggle). No recovery —
  the passphrase is the only way to decrypt the vault.
- **Account list**: live 6/8-digit TOTP codes (SHA-1/256/512), per-second countdown bar,
  case-insensitive sort, tap a card to copy (clipboard auto-clears after 30 s if unchanged),
  pencil button to edit.
- **Add / edit / delete**: manual entry (issuer, label, Base32 secret, advanced
  algorithm/digits/period) or paste an `otpauth://totp/...` link; delete behind a confirm
  dialog.
- **Security**: `FLAG_SECURE` (no screenshots/recording), auto-lock when the app is stopped
  (home/recents/screen off) by zeroing the data key, `allowBackup="false"`, manifest requests
  **no permissions** (not even INTERNET).

## Layout

```
app/src/main/java/dev/xeroneon/authx/
  MainActivity.kt         entry point; FLAG_SECURE; onStop -> lock
  AuthXController.kt      state machine: setup/unlock/vault/forms, clipboard clear timer
  core/TotpEngine.kt      pure Kotlin HOTP/TOTP + Base32 (no android.* imports)
  core/VaultCrypto.kt     envelope JSON + PBKDF2 + AES-256-GCM wrap/encrypt helpers
  core/VaultModels.kt     VaultAccount / VaultPayload, display + sort helpers
  core/VaultManager.kt    vault file lifecycle (create/unlock/write, atomic replace)
  core/OtpAuthParser.kt   otpauth:// link parser
  core/CodeFormat.kt      code display formatting + Base32 secret normalization
  ui/AuthXApp.kt          screen navigation
  ui/screens/             SetupScreen, UnlockScreen, VaultScreen, AccountFormScreen
  ui/components/          Glyphs (Canvas), VaultMark, PasswordField, PillToggle, GlyphButton
  ui/theme/               AuthX tokens + Material3 theme
```

## Build / test

```bash
cd apps/android
export ANDROID_HOME="$HOME/android-sdk" JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:testDebugUnitTest
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:assembleDebug
```

JVM tests: 52 (RFC 4226/6238 vectors, vault crypto round-trip + tamper detection, vault file
lifecycle, `otpauth://` parser, models/format).
