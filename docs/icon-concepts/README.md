# AuthX launcher icon concepts (M8 review; **Option D — Paper Signal applied in v1.1.1**)

**Current (2026-12-29): Option D — Paper Signal.** The approved Paper Signal app mark is now
the launcher icon: warm paper (`#F0EFE8`) split by the acid-lime (`#C8FF14`) wedge, chamfered
carbon-ink (`#0A0B09`) slab with the lime Open Ring, paper-highlight head dot at the arc end
and paper keyhole. Applied to `res/drawable/ic_launcher_background.xml`,
`ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml` (0.93 scale like the MailX/DriveX
tiles; monochrome keeps the slab outline + ring + keyhole for Android 13+ themed icons).
`mipmap-anydpi-v26/ic_launcher[_round].xml` keep background+foreground only and
`mipmap-anydpi-v33/ic_launcher[_round].xml` add the `<monochrome>` layer. The Quick Settings
tile (`res/drawable/ic_tile_authx.xml`) keeps the bold 24dp Open Ring with the head dot moved
to the arc end to match. The family brand icon lives at `assets/icon.svg` and is also the T3
Code project icon (`faviconPath`).

**Historical (2026-12-26): Option A — Open Ring** (midnight ink plate, teal glow) shipped in
Android v0.9.0 and was replaced by Option D in v1.1.1.

Four directions authored on the 108×108 adaptive-icon viewport (centre 54,54; safe circle
r=33). Options A–C used the earlier teal tokens (`#0F766E` teal, `#2DD4BF` bright, `#99F6E4`
mint, `#070E14`/`#0F1A22` ink, `#F2F7F8` porcelain); Option D uses the Paper Signal tokens.

Regenerate with `python3 generate.py` (uses `rsvg-convert`; no PIL). The script:

- writes `<option>-master.svg` (full 108 canvas in a rounded tile),
- writes `<option>-sheet.png` (hero launcher tile, circle mask on dark home, squircle mask
  on light home, 96/72/54/40 px ladder, monochrome themed-icon previews),
- writes `00-comparison.png` (all four rows),
- rasterises each glyph layer alone at 6× and asserts every non-transparent pixel sits inside
  the r=33 safe circle,
- prints ASCII luminance maps for a structural layout check (no eyes-on pass was possible).

| Option | Name | Plate | Glyph | Safe-zone max radius |
|---|---|---|---|---|
| A | **Open Ring** | midnight ink, soft teal glow top-right | 300° countdown arc with bright head dot around a white keyhole | 27.34 |
| B | **Six Code** | porcelain light, soft mint glow | six chunky pills in a 2×3 grid — the top-left one teal, rest ink (reads as a one-time code) | 28.41 |
| C | **Arch A** | deep teal gradient, mint glow top-left | rounded geometric A in porcelain white plus a floating mint pulse dot | 29.95 |
| D | **Paper Signal** (current) | warm paper + acid-lime wedge, scaled x0.93 | chamfered carbon-ink slab + lime 300° Open Ring, paper head dot at arc end + paper keyhole | 29.11 |

All four include a monochrome (themed-icon) silhouette as separate paths/shapes so Android 13+
can tint them with wallpaper colors. B uses the light plate; A is dark; C is a saturated teal
plate, so A→C were real mood choices, not recolors. D brings the approved Paper Signal system
to the launcher and matches the MailX/DriveX brand tile construction (`assets/icon.svg`).

## Applying a pick (D is applied; this is the recipe for future changes)

1. Rewrite `apps/android/app/src/main/res/drawable/ic_launcher_background.xml` (full-bleed
   vector), `ic_launcher_foreground.xml` and `ic_launcher_monochrome.xml` from the chosen
   option's geometry in `generate.py`. For Option D: background = paper rect + lime
   `M108,0 V108 H0 Z` wedge; foreground = `scale 0.93` group with the chamfered slab, ring arc,
   head dot and keyhole; monochrome = slab outline + ring + keyhole in white.
2. Keep the adaptive wiring split by API level: `mipmap-anydpi-v26/ic_launcher[_round].xml`
   reference background+foreground only (older platforms never see an unknown `<monochrome>`
   tag); `mipmap-anydpi-v33/ic_launcher[_round].xml` add the `<monochrome>` layer.
3. Mine the optional status-bar/Quick Settings glyph from the same mark if desired
   (`drawable/ic_tile_authx.xml` is currently a stock lock; not part of this pass).
4. Build, screenshot/structural-check, bump `versionCode`/`versionName`, release per
   `docs/build-apk.md`.
