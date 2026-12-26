# Security policy — AuthX

AuthX protects second-factor seeds. Treat every change as security-sensitive.

- Report vulnerabilities privately (open a draft advisory on Forgejo/GitHub); do not file a
  public issue for an exploitable bug.
- The vault is local-only: the app requests **no INTERNET permission**, so secrets cannot
  leave the device except through a user-initiated export file.
- Never commit secrets, signing keys, keystores, or exported vaults. Signing material lives
  in `~/.secrets/` (chmod 600) and CI secrets, never in git.
- Never log secrets, TOTP codes, `otpauth://` URIs, or decrypted vault contents.
- Cryptographic code lives in pure Kotlin under `core/` behind unit tests; review changes to
  key handling, unlock, export and import with extra care.
- Scope: the Android app in `apps/android`. The TOTP engine (RFC 4226/6238) is tested against
  the RFC vectors in `app/src/test`.
