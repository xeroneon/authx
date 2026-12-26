# apps/android — native AuthX client (M0 skeleton)

Kotlin + Jetpack Compose app for AuthX (`dev.xeroneon.authx`). Fully native — no WebView, no
Capacitor, no network permission. See [docs/PLAN.md](../../docs/PLAN.md) for the milestone
plan and [docs/build-apk.md](../../docs/build-apk.md) for builds and signed releases.

## What exists (M0)

- Compose shell: `MainActivity` → `AuthXApp` (placeholder home), theme tokens
  (`ui/theme/Tokens.kt`, `Theme.kt`), adaptive launcher icon placeholder.
- Pure Kotlin TOTP/HOTP engine: `core/TotpEngine.kt` (RFC 4226 HOTP + RFC 6238 TOTP,
  SHA-1/SHA-256/SHA-512, Base32) with RFC test vectors in
  `app/src/test/java/dev/xeroneon/authx/core/TotpEngineTest.kt`.
- Manifest requests **no permissions** (not even INTERNET).

## Layout

```
app/src/main/java/dev/xeroneon/authx/
  MainActivity.kt        entry point, edge-to-edge Compose
  core/TotpEngine.kt     pure Kotlin HOTP/TOTP + Base32 (no android.* imports)
  ui/AuthXApp.kt         M0 placeholder home
  ui/theme/              AuthX tokens + Material3 theme
```

## Build / test

```bash
cd apps/android
export ANDROID_HOME="$HOME/android-sdk" JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:testDebugUnitTest
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:assembleDebug
```
