# AuthX

Private, **fully native** Android authenticator (TOTP) — a self-owned replacement for Ente
Auth. No account, no server, no cloud: the vault and every secret stay encrypted on the device.

- **App:** Kotlin + Jetpack Compose, Material 3, `dev.xeroneon.authx` — no Capacitor, no WebView.
- **Local-only by design:** the manifest requests **no INTERNET permission** (the only runtime
  permission is `CAMERA` for QR scanning). Seeds only leave the device through files the user
  explicitly exports.
- **License:** AGPL-3.0. Source on Forgejo (`xeroneon/authx`) + public GitHub mirror.
- **Releases:** signed APKs on `https://git.xeroneon.dev/xeroneon/authx-releases`
  (Obtainium-compatible).

Design and decisions: [docs/PLAN.md](docs/PLAN.md).
Building / signing an APK: [docs/build-apk.md](docs/build-apk.md).

## Repo layout

```
apps/android/    Native Android app (:app, Kotlin + Compose, minSdk 26 / target 36)
docs/            PLAN.md (source of truth), build-apk.md
```

## Status

M1–M3 shipped:
- **Vault & codes:** passphrase setup/unlock, local AES-256-GCM vault, live TOTP codes with
  countdown, tap-to-copy (auto-clearing clipboard), add manual / `otpauth://` link / QR scan,
  edit/delete, screenshot blocking. Optional **biometric unlock** (Android Keystore-wrapped
  key via BiometricPrompt, passphrase always available), configurable **auto-lock** after
  leaving the app, **change passphrase**, **search** and **folders**, bundled monogram issuer
  badges, and an automatic-date-&-time warning.
- **Import/export:** QR scanner (CameraX + ZXing), import Ente Auth encrypted exports
  (Argon2id + secretstream) and plain-text/HTML exports, encrypted AuthX backup (own backup
  passphrase), plain-text export behind a warning, restore with duplicate skipping.
- **Native integrations (M4):** **AutofillService** for one-time-code fields (offers account
  codes when the vault is unlocked, or an "Unlock AuthX" passphrase/biometric step when
  locked; accounts matching the requesting app appear first) and a **Quick Settings tile**
  showing the first account's live code when unlocked (tap to copy) or "Locked — tap to
  open".
- **HOTP (counter-based) accounts (M5):** RFC 4226 codes from a stored counter. Paste
  `otpauth://hotp/…&counter=N` links, scan them, or choose HOTP in the manual form; cards
  show `HOTP · Counter N` with a **Next code** button that advances and persists the
  counter. Plain-text export writes `otpauth://hotp/…&counter=N`; encrypted backups keep
  type + counter; autofill shows HOTP codes too (counter advances only via Next code).
- **Hardware-backed key protection (M6):** the biometric-unlock key asks for StrongBox on
  supporting devices (TEE/software fallback); Settings → Security shows the Keystore
  backing the OS reports for the key. Attestation scope and limits are documented in
  [SECURITY.md](SECURITY.md).
- **Visual refresh (M7):** offline bundled brand glyphs for ~48 services (GitHub, Google,
  Gmail, Microsoft/Outlook, Apple, Amazon/AWS, Discord, Slack, Proton, Cloudflare, PayPal,
  Bitwarden, OpenAI, Notion, …) with monogram fallback for everything else; smoother TOTP
  drain bar (frame-rate linear animation instead of 200 ms steps); redesigned vault, unlock,
  setup, settings and form screens with a deeper ink/porcelain palette and gradient
  backdrop. Glyph attribution in [CREDITS.md](CREDITS.md).

- **Launcher icon redesign (M9):** the **Open Ring** mark is now the Android launcher icon
  (midnight ink plate, teal glow, countdown arc + head dot + keyhole) with adaptive
  foreground/background and an Android 13+ monochrome layer for themed icons.
- **Appearance & accessibility (M8):** Settings → Appearance → **Material You colors** switch
  (off by default, Android 12+) makes AuthX follow the wallpaper/system dynamic palette in
  light and dark mode; the main vault, lock/autofill auth screens and backdrop all follow it.
  Single-choice pills expose radio semantics with 48 dp targets; the appearance row is a
  proper switch. Launcher icon redesign: three concepts are drawn in
  [docs/icon-concepts/](docs/icon-concepts/README.md) awaiting a pick (not yet applied).

Backlog: none open — see [docs/PLAN.md](docs/PLAN.md).
