# AuthX — real-device & old-API verification checklist

The JVM suite and the Android 14 emulator cover the core logic, UI flows, resource
variants and signing. Some paths can only be confirmed on physical hardware or older
Android versions; run this checklist after installing a release build on a phone (and
ideally one API 26–30 emulator/device). Record date, device model, Android version and
notes next to each item. Never attach an unlocked-vault screenshot as evidence — live
codes belong in scratch space only.

## 1. Install / upgrade
- [ ] Install over the previous signed release (same signing key): vault, accounts, HOTP
      counters and all preferences survive (`authx_prefs`: `lock_delay_seconds`,
      `dynamic_color`, `privacy_screen`, `last_backup_at`).
- [ ] Fresh install on a clean device/profile completes Setup and unlocks.
- [ ] `adb shell dumpsys package dev.xeroneon.authx | grep -i permission` shows only
      CAMERA + USE_BIOMETRIC/USE_FINGERPRINT (+ the self-scoped DYNAMIC_RECEIVER
      permission); no INTERNET, no storage.
- [ ] Launcher shows the Open Ring icon; enable **Themed icons** (Android 13+) and confirm
      the monochrome silhouette (arc + head dot + keyhole) is tinted by the wallpaper, and
      the round mask looks right.

## 2. Security / unlock
- [ ] `screencap`/screen recording of the unlocked vault is blocked (FLAG_SECURE) on both
      the app list and AutofillAuthActivity.
- [ ] Wrong passphrase twice: immediate “Wrong passphrase or damaged vault”. Third wrong:
      message adds “try again in 5 s”; immediate retry shows “Too many attempts — try again
      in N s”. Wait 5 s → fourth wrong → 15 s; fifth → 30 s. Correct passphrase before the
      wait clears the lockout.
- [ ] Biometric unlock on real fingerprint/face: enroll, lock, unlock with biometrics;
      adding/removing a fingerprint invalidates the binding (fall back to passphrase).
- [ ] Settings → Keystore key protection reports **StrongBox-backed** on a StrongBox device
      (or Hardware-backed (TEE) / Software-backed honestly). Disabling biometric unlock
      deletes `filesDir/vault/biometric.json`.
- [ ] Auto-lock (Immediately / 15 s / 1 min) behaves when backgrounding and returning.

## 3. Quick Settings tile (now Open Ring glyph)
- [ ] Add the AuthX tile from the Quick Settings edit screen; icon is the Open Ring mark.
- [ ] Locked: “Locked — tap to open” → opens the app.
- [ ] Unlocked with a normal pref: shows `<code> · <first title>` (HOTP adds `#N`), tap
      copies and shows the “AuthX code copied” toast.
- [ ] Unlocked with **Privacy screen** on: shows “Hidden — tap to open”, tapping opens the
      app and copies nothing; turning Privacy screen off restores code display.

## 4. Privacy screen
- [ ] Settings → Appearance → Privacy screen switch states On/Off in words and persists
      across force-stop/relaunch.
- [ ] With it on, every card shows the masked placeholder (`••• •••` / `•••• ••••`) and a
      “Tap to reveal” pill, never live digits; tapping once reveals that account only;
      tapping again copies (still auto-clears after 30 s).
- [ ] Leaving/locking the vault re-hides every code; restarting the app is still hidden.
- [ ] Text size 200% and TalkBack: the switch has a switch role; hidden state is announced
      via the visible “Tap to reveal” text; masked code does not leak digits.

## 5. Clipboard sensitivity
- [ ] Copy a code on Android 13+: the system clipboard preview/overlay does not display
      the code (sensitive flag); paste into a text field still pastes the same code.
- [ ] After 30 s the clipboard is cleared if it still holds that code (changing the
      clipboard first leaves the new content alone).

## 6. Imports & preview
- [ ] **Google Authenticator migration QR**: via Add account → Scan QR (camera) and via
      Paste link (paste the migration URI). A real GA export QR shows the Import preview listing new accounts;
      Cancel leaves the vault unchanged; Import adds exactly those accounts (TOTP/HOTP,
      6/8 digits, SHA1/SHA256/SHA512). Re-scanning says “Nothing new — all N accounts
      already in the vault”.
- [ ] Google migration file/link via Settings → Import file also previews; unsupported
      entries (e.g. MD5/SHA224) are counted as skipped.
- [ ] **Aegis plain JSON** via Settings → Import file: preview + counts; encrypted Aegis
      export shows the clear “Encrypted Aegis backups aren't supported — export an
      unencrypted Aegis backup from Aegis” error.
- [ ] **2FAS JSON** via Settings → Import file: preview shows correct issuers, accounts,
      HOTP counters and SHA variants.
- [ ] AuthX encrypted backup and Ente encrypted export still decrypt, then show the Import
      preview (nothing written before Import); wrong passphrase retries inline.
- [ ] Import preview shows “N new accounts · M already in your vault”, up to 6 sample
      titles and “Nothing changes until you tap Import.” Import button reads “Import N”.
- [ ] Malformed/truncated JSON/base64 files show a readable error and never crash.

## 7. Backup health
- [ ] With no encrypted backup ever: vault list shows “No encrypted backup yet — create
      one in Settings → Backup” (tapping it opens Settings); Settings → Backup → Backup
      health says “Never — export an encrypted backup you can restore from”.
- [ ] Export encrypted backup: notice appears, Settings backup-health row switches to
      “Last backup: just now”, vault nudge disappears, survives relaunch (`last_backup_at`
      in `authx_prefs`).
- [ ] Plain-text export does not update the encrypted-backup timestamp.
- [ ] Clock/date older than 7 days (or set `last_backup_at` back): nudge returns “Last
      encrypted backup was N days ago — create a fresh one in Settings”.

## 8. About & licenses
- [ ] Settings → About → About & licenses shows version/build, AGPL-3.0, privacy line,
      Simple Icons CC0 credit and Forgejo/GitHub source URLs; Copy sets the clipboard and
      the button reads Copied briefly. No network request occurs (no INTERNET permission).

## 9. Autofill on real third-party OTP fields
- [ ] Locked → AutofillAuthActivity → passphrase/biometric → dataset fills the OTP field.
- [ ] Unlocked → datasets ranked by requesting app label; HOTP row shows `· HOTP #N` and
      fills without advancing the counter.
- [ ] Privacy screen on does not block explicit autofill selection, but codes stay masked
      in the app list/tile.

## 10. API 26–30 paths (old emulator or device)
- [ ] App installs/launches with the adaptive icon (the `monochrome` tag lives only in the
      `anydpi-v33` resource; API 26–32 must inflate the background+foreground icon).
- [ ] Settings Appearance shows the Material You row disabled with the Android 12+
      explanation; Privacy screen and Backup health rows work.
- [ ] Clipboard clear path uses the pre-API-28 fallback (`setPrimaryClip("", "")`).
- [ ] Autofill locked-auth flow uses the legacy `setAuthentication(AutofillId[],
      PendingIntent)` reflection overload.
- [ ] Biometric/Keystore behavior: API 26–27 has no biometric unlock row action (passphrase
      only); API 28–29 uses validity-duration prompt; API 30+ uses per-use auth.
- [ ] `isInsideSecureHardware` reports Hardware-backed (TEE) or Software-backed honestly.

## Automated coverage already in the repo
- 177 JVM unit tests (crypto/RFC vectors, imports, Google migration protobuf, Aegis/2FAS,
  backup health, throttle, privacy mode, deterministic malformed-input robustness tests).
- Android 14 emulator QA on the signed release build (resource/config checks, UI flows,
  pixel/text probes; FLAG_SECURE verified via empty/black screencap).
- `gradle/verification-metadata.xml` + `app/gradle.lockfile` enforce dependency checksums
  and versions for every build.
