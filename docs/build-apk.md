# Building the AuthX native Android APK yourself

The Android app is **native** (`apps/android`): Kotlin + Jetpack Compose, Material 3 with
AuthX tokens. No Capacitor/WebView, no server. It is a local-only authenticator: the
manifest declares no INTERNET permission.

## Prerequisites

- **JDK 21** (AGP 8.13.0 / Kotlin 2.0.21)
- **Android SDK** with **platform 36** and **build-tools 36.0.0** (`ANDROID_HOME=~/android-sdk`)
- A **PKCS12/JKS release keystore** for `dev.xeroneon.authx`. **Never regenerate it** for an
  existing application id — installs signed with a new key cannot update in place. On the
  build host it lives at `~/.secrets/authx/authx.keystore` (alias `authx`) with credentials
  in `~/.secrets/xeroneon-authx-android-signing.env` (chmod 600, never committed).
- `flock` (serializes Gradle with other local Android builds).

## 1. Signing configuration

`apps/android/app/build.gradle.kts` reads release signing from Gradle `-P` properties or
`AUTHX_*` environment variables at build time — nothing is hardcoded or committed:

| Gradle `-P` property | Environment variable | Meaning |
|---|---|---|
| `signingStoreFile` | `AUTHX_KEYSTORE_PATH` | Path to the keystore |
| `signingStorePassword` | `AUTHX_KEYSTORE_PASSWORD` | Keystore password |
| `signingKeyAlias` | `AUTHX_KEY_ALIAS` | Key alias (`authx`) |
| `signingKeyPassword` | `AUTHX_KEY_PASSWORD` | Key password (PKCS12: same as store password) |

Release certificate SHA-256: `b6a7369fbe9aa4fa7f8758a5568d4d971b35bb87173909e3aecf0c1b16a7d7be`
(DN `CN=AuthX, O=xeroneon, C=US`).

## 2. Version gate

Version identity is injected at build time with `-PversionCode` / `-PversionName`:

- `versionName` = semantic version (`0.1.0`)
- `versionCode` = `major*10000 + minor*100 + patch` (`0.1.0` → 100)

## 3. Build + test

Release builds are **R8-minified** (`isMinifyEnabled = true`, `isShrinkResources = true`,
rules in `apps/android/app/proguard-rules.pro` — keeps our `@Serializable` models and
generated serializers, silences optional BouncyCastle deps). This shrinks BouncyCastle /
CameraX / ZXing dramatically (v0.2.0 APK is ~3.3 MB vs 7.4 MB unminified in v0.1.0). If a
release build ever crashes at runtime with a serialization or reflection error, check the
keep rules first, and remember the very first release that enabled R8 (v0.2.0) was exercised
end-to-end on an Android 14 emulator (vault unlock, backup export/import, Ente import, QR
scanner permission flow).

```bash
cd apps/android
export ANDROID_HOME="$HOME/android-sdk" JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64

# JVM unit tests (RFC 4226/6238 vectors, vault/parser tests as they land)
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:testDebugUnitTest

# Debug build (no signing needed)
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:assembleDebug

# Signed release APK
set -a; . ~/.secrets/xeroneon-authx-android-signing.env; set +a
export AUTHX_KEYSTORE_PATH="$ANDROID_SIGNING_KEYSTORE_PATH"
export AUTHX_KEYSTORE_PASSWORD="$ANDROID_SIGNING_KEY_PASSWORD"
export AUTHX_KEY_ALIAS="$ANDROID_SIGNING_KEY_ALIAS"
export AUTHX_KEY_PASSWORD="$ANDROID_SIGNING_KEY_PASSWORD"
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:assembleRelease \
  -PversionCode=100 -PversionName=0.1.0
```

The signed APK lands at `apps/android/app/build/outputs/apk/release/app-release.apk`.

Verification (mandatory before publishing):

```bash
APK=apps/android/app/build/outputs/apk/release/app-release.apk
~/android-sdk/build-tools/36.0.0/aapt2 dump badging "$APK" | head -4
~/android-sdk/build-tools/36.0.0/apksigner verify --print-certs "$APK"
sha256sum "$APK"
~/android-sdk/build-tools/36.0.0/aapt2 dump permissions "$APK"
# expect: android.permission.CAMERA, android.permission.USE_BIOMETRIC,
# android.permission.USE_FINGERPRINT (normal, from androidx.biometric) + androidx's
# self-scoped dev.xeroneon.authx.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION — never INTERNET
# or storage.
```

## 4. Release channel & publishing

Public downloads live in **`xeroneon/authx-releases`** on `git.xeroneon.dev` (code stays in
`xeroneon/authx`):

- Tag: `android-v<semver>` — e.g. `android-v0.1.0`
- Release title: `AuthX Native v<semver>`
- Asset name: `authx-native-v<semver>.apk`
- Published non-draft, non-prerelease

Use the Forgejo API with a write token (from the `origin` remote on the build host — never
print it). Upload the APK as a **raw body** (`Content-Type: application/octet-stream`), not
multipart. Verify anonymously: release lists with `draft: false`, asset downloads,
`sha256sum` matches, `apksigner verify` passes.

## 5. Installing / Obtainium

Add the channel as an Obtainium source:

```
https://git.xeroneon.dev/xeroneon/authx-releases
```

Source type Forgejo, regex `[.]apk`, version by tag name. Or sideload
`authx-native-v<semver>.apk` directly.

## 6. Build integrity (dependency locks + checksum verification)

The build verifies every dependency, plugin, Gradle-internal artifact (aapt2) and lint
artifact against committed SHA-256 checksums, and resolves dependencies from committed
lockfiles:

- `apps/android/gradle/verification-metadata.xml` — Gradle dependency verification
  metadata (default verify mode; an unlisted or modified artifact fails the build).
- `apps/android/app/gradle.lockfile` and `apps/android/settings-gradle.lockfile` — written
  because `app/build.gradle.kts` enables `dependencyLocking { lockAllConfigurations() }`.

After an intentional dependency or plugin version change, regenerate both and commit the
results:

```bash
cd ~/.t3/projects/authx/apps/android
./gradlew --no-daemon :app:dependencies --write-locks
./gradlew --no-daemon --write-verification-metadata sha256 \
  :app:testDebugUnitTest :app:lintVitalAnalyzeRelease
```

Then run the normal test + release build (no flags) to confirm verification passes;
`:app:testDebugUnitTest` is not enough on its own — `assembleRelease` runs
`lintVitalAnalyzeRelease`, whose detached configuration (lint 31.x + aapt2) also needs
checksum entries. Do not disable verification or commit generated build outputs.
