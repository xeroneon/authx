# AuthX — Paper Signal

Design study and source mockup for AuthX in the **Paper Signal** visual language
(the Graphic Realism system built for MailX, DriveX, and ContactsX). Approved and
implemented in the Android app in v1.1.0 — the files here remain the visual
reference for the shipped Compose screens.

- `index.html` — self-contained interactive board of all three 390×844 screens.
  Open directly in a browser (fonts are local in `fonts/`).
- `gallery.html` — compact image gallery used for inline review.
- `shots/` — 390×844 PNG captures of the three screens.
- `fonts/` — Archivo variable, Anton, IBM Plex Mono 400/500/600 (copied from
  MailX's public fonts; latin woff2).

## Design lineage

| | Source (MailX Paper Signal) | AuthX application |
|---|---|---|
| Palette | paper `#F0EFE8`, paper-hi `#FBFAF4`, ink `#0A0B09`, signal lime `#C8FF14`, alert `#FF5A1F` | Same ratios; lime only for live signals, selected/copy state and active controls |
| Type | Archivo 100–900 UI, Anton display, IBM Plex Mono metadata | Archivo wordmark/rows, Anton screen titles, Plex Mono codes/labels |
| Geometry | zero radius, die-cut chamfers on tickets/slabs/cards, hard offset shadows | Cut-corner ticket on Unlock, ink receipt slab on Vault, ink-header cards on Settings |
| Material | paper grain, flat ink slabs, acid-lime edge shape, sticker, barcode | Grain overlay, lime wedge with hard offset, `LOCAL ONLY` sticker on ticket, proof barcode |
| Mark | MailX envelope on chamfered slab + lime wedge | AuthX **Open Ring** kept intact: lime arc + head dot + paper keyhole on the same chamfered ink slab + lime wedge |

## Screen map

1. **Unlock** — large Anton `AUTHX` + Open Ring; ink status strip
   (`VAULT LOCKED / PASSPHRASE REQUIRED`); die-cut passphrase ticket with
   biometrics secondary action; bottom proof slip with local-only copy and
   barcode. All copy mirrors the real Unlock screen.
2. **Vault** — paper masthead with Open Ring, settings/lock squares and ink
   `+` add slab; cut search field; folder chips; an ink receipt slab with a 3px
   lime top rule and 8 visible accounts (7 TOTP + 1 HOTP). Codes use Plex Mono;
   issuer/folder metadata uses lime + paper; the copied row flips to a full lime
   slab with ink text and a `COPIED` stamp.
3. **Settings** — Anton `SETTINGS`; five `SECURITY / APPEARANCE / BACKUP /
   RESTORE / ABOUT` cards with ink header bars + lime titles and lime terminal
   squares. Square switches, lime active segment for auto-lock, TEE kept as a
   technical tag. Copy is taken from the current AuthX `SettingsScreen` strings
   with the teal references changed to Signal lime.

## Interactions in `index.html`

- Folder chips filter the vault rows and update `NN SHOWN / 13`.
- Tapping an account row moves the lime copied state; tapping `NEXT →` on ACME
  VPN advances the RFC 4226 HOTP counter/code.
- Settings switches toggle visual state and rewrite their subtitle; the
  auto-lock segmented control is clickable; `UNLOCK` shows a busy/confirm state.
- URL params for captures: `?only=vault|unlock|settings&raw=1`.

## Compose implementation (shipped in v1.1.0)

- Tokens live in `ui/theme/Tokens.kt`: `AxPaperSignal` / `AxCarbonSignal` with
  `AxPaper #F0EFE8`, `AxPaperHi #FBFAF4`, `AxInk #0A0B09`, `AxLimeDefault
  #C8FF14`, `AxAlert #FF5A1F` and `LocalAx`. No teal tokens remain.
- Shapes use `AxCut` (`CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp)`) and
  `AxCutSmall` / `AxCutTiny`; tickets, cards, slabs, inputs and chips are die-cut
  rectangles. The vault add action is the header ink `+` slab.
- Fonts are bundled in `res/font/`: Archivo (variable), Anton, and IBM Plex Mono
  regular/medium/semibold. Anton is used for display titles; Plex Mono for codes
  and metadata.
- Appearance follows MailX/DriveX: **Settings → Appearance → Theme** selects
  `System` / `Paper` / `Carbon` (`theme` pref, default `system`), and the
  **Material You accent** switch (`dynamic_accent`, default on for Android 12+,
  off below API 31) recolors the signal accent while paper/ink stay Paper
  Signal. Legacy `dynamic_color` values migrate. Both the main app and the
  Autofill auth activity honor the stored choices.
- All Compose screens are restyled: Setup, Unlock, Vault, Account form, Settings,
  About, QR scanner, Autofill auth and the Import preview dialog.
- Preserved invariants: `FLAG_SECURE` (screenshots blocked in release), no
  INTERNET permission, lock on stop, import preview confirmation, privacy
  masking, 30 s clipboard clear, HOTP explicit advancement.
- The launcher icon is now the Paper Signal tile (Option D in
  `docs/icon-concepts/`): warm paper + lime wedge behind the chamfered ink slab
  with the lime Open Ring, paper-highlight head dot at the arc end and paper
  keyhole. `assets/icon.svg` is the family brand tile and T3 Code project icon;
  the Quick Settings tile keeps the bold 24dp Open Ring with the same head-dot
  position.

Mockup data (accounts/codes) in `index.html` is illustrative only; the live app
screenshots stay out of the repo because unlocked vaults show live codes.
