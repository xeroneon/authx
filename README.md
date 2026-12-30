# AuthX

Private, **fully native** Android authenticator (TOTP & HOTP) — a self-owned replacement for Ente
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
Real-device & old-API checklist: [docs/device-qa.md](docs/device-qa.md).

## Repo layout

```
apps/android/    Native Android app (:app, Kotlin + Compose, minSdk 26 / target 36)
docs/            PLAN.md (source of truth), build-apk.md, device-qa.md
```

## Status

Latest: **v1.1.1 — Paper Signal launcher icon** (Android v1.1.0 shipped the Paper Signal
restyle). M1–M3 shipped:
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

- **Launcher icon redesign (M9 → M13):** the **Open Ring** mark became the Android launcher
  icon in M9 (midnight ink plate + teal glow); since v1.1.1 it sits on the Paper Signal tile
  (paper + lime wedge, chamfered ink slab) with adaptive foreground/background and an
  Android 13+ monochrome layer for themed icons. `assets/icon.svg` is the same mark used as
  the T3 Code project icon.
- **Paper Signal restyle & appearance (M13, v1.1.0):** warm paper / carbon ink / acid lime
  design system across every screen with bundled Archivo, Anton and IBM Plex Mono;
  Settings → Appearance → **Theme** (`System` / `Paper` / `Carbon`) plus the **Material You
  accent** switch (on by default on Android 12+, matching MailX/DriveX; off uses Signal
  lime). Option D — Paper Signal replaces the M9 teal Open Ring launcher icon in v1.1.1;
  historical icon concepts (A/B/C) are archived in
  [docs/icon-concepts/](docs/icon-concepts/README.md).

- **Imports & backup health (M10):** **Google Authenticator migration QR/link** import
  (`otpauth-migration://`, pure-Kotlin protobuf parser, works from Scan QR, Paste link or a
  file), **Aegis plain JSON** and **2FAS JSON** importers, encrypted-Aegis clear error, and an
  **import preview** dialog showing new vs. already-in-vault accounts before anything is
  written. Settings → Backup → **Backup health** shows the last encrypted-backup time; a vault
  banner nudges when there is no encrypted backup yet or it is >7 days old.
- **Privacy & polish (M11):** **Privacy screen** hides all codes in the account list and
  Quick Settings tile until tapped to reveal; copied codes are flagged sensitive on Android
  13+; Quick Settings tile uses the Open Ring glyph; offline **About & licenses** screen
  (version, AGPL-3.0, Simple Icons credit, copyable Forgejo/GitHub source URLs); escalating
  failed-passphrase throttling (3rd wrong → 5 s, 4th → 15 s, then 30 s).
- **Hardening (M12):** deterministic malformed-input robustness tests across the parsers
  (177 JVM tests total), Gradle dependency checksum verification
  (`gradle/verification-metadata.xml`) + dependency locks (`app/gradle.lockfile`), plus a
  real-device/old-API checklist in [docs/device-qa.md](docs/device-qa.md).

Backlog: none open — see [docs/PLAN.md](docs/PLAN.md).
