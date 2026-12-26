# AuthX launcher icon concepts (M8 review; **Option A — Open Ring selected & applied in M9**)

**Selected 2026-12-26: Option A — Open Ring.** Applied to `res/drawable/ic_launcher_background.xml`,
`ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`; `mipmap-anydpi-v26/ic_launcher[_round].xml`
keep background+foreground only and new `mipmap-anydpi-v33/ic_launcher[_round].xml` add the
`<monochrome>` layer for Android 13+ themed icons. Shipped in Android v0.9.0. B (Six Code) and C
(Arch A) stay here as unused alternatives for the record. The Quick Settings tile icon
(`res/drawable/ic_tile_authx.xml`) is still the stock lock glyph — not part of this pass.

Three directions authored on the 108×108 adaptive-icon viewport (centre 54,54; safe circle
r=33) using AuthX tokens (`#0F766E` teal, `#2DD4BF` bright, `#99F6E4` mint, `#070E14`/
`#0F1A22` ink, `#F2F7F8` porcelain).

Regenerate with `python3 generate.py` (uses `rsvg-convert`; no PIL). The script:

- writes `<option>-master.svg` (full 108 canvas in a rounded tile),
- writes `<option>-sheet.png` (hero launcher tile, circle mask on dark home, squircle mask
  on light home, 96/72/54/40 px ladder, monochrome themed-icon previews),
- writes `00-comparison.png` (all three rows),
- rasterises each glyph layer alone at 6× and asserts every non-transparent pixel sits inside
  the r=33 safe circle,
- prints ASCII luminance maps for a structural layout check (no eyes-on pass was possible).

| Option | Name | Plate | Glyph | Safe-zone max radius |
|---|---|---|---|---|
| A | **Open Ring** | midnight ink, soft teal glow top-right | 300° countdown arc with bright head dot around a white keyhole | 27.34 |
| B | **Six Code** | porcelain light, soft mint glow | six chunky pills in a 2×3 grid — the top-left one teal, rest ink (reads as a one-time code) | 28.41 |
| C | **Arch A** | deep teal gradient, mint glow top-left | rounded geometric A in porcelain white plus a floating mint pulse dot | 29.95 |

All three include a monochrome (themed-icon) silhouette as separate paths/shapes so Android 13+
can tint them with wallpaper colors. B uses the light plate; A is dark; C is a saturated teal
plate, so the pick is a real mood choice, not a recolor.

## Applying a pick (A is applied; this is the recipe for future changes)

1. Rewrite `apps/android/app/src/main/res/drawable/ic_launcher_background.xml` (full-bleed
   vector, `aapt:attr` gradients for plate + glow), `ic_launcher_foreground.xml` and
   `ic_launcher_monochrome.xml` from the chosen option's geometry in `generate.py`.
2. Keep the adaptive wiring split by API level: `mipmap-anydpi-v26/ic_launcher[_round].xml`
   reference background+foreground only (older platforms never see an unknown `<monochrome>`
   tag); `mipmap-anydpi-v33/ic_launcher[_round].xml` add the `<monochrome>` layer.
3. Mine the optional status-bar/Quick Settings glyph from the same mark if desired
   (`drawable/ic_tile_authx.xml` is currently a stock lock; not part of this pass).
4. Build, screenshot/structural-check, bump `versionCode`/`versionName`, release per
   `docs/build-apk.md`.
