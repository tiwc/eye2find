## Eye2Find 2.0.0 — multi-version + Nether coordinates + 20 config options

### Added
- **Six Minecraft versions:** 26.4.1 (newest), 1.21.11, 1.21.1, 1.20.1, 1.16.5, and 1.16.1. The two classic speedrunning versions (1.16.1 and 1.16.5) plus 1.21.1, 1.20.1, 1.21.11, and newest 26.4.1.
- **Nether coordinates** in estimates and `/eye2find status`, e.g. `Stronghold estimate — X 1584, Z -112 (±1 block) · Nether X 198, Z -14.` The Nether pair is independently click-to-copy. Configurable with `show_nether_coordinates`, `nether_coordinate_divisor` (default 8), and `coordinate_precision`.
- **20 config options in four sections:** general behaviour, solver thresholds, capture timing, and display. New options include dimension-change reset, close-throw policy, max eyes per search, refinement threshold, multi-ray solver toggle/minimum, minimum usable flight, very-close distance, minimum flight points, early-return ticks, match radius, Nether display/divisor, precision, and click-to-copy.
- Localized labels/tooltips and Nether messages in all six languages (English, Portuguese, Chinese, Spanish, Russian, Japanese).
- 1.16.1 client commands handled by a small LocalPlayer.chat mixin (Fabric API 0.18 has no client-command API); 1.16.5 uses v1; 1.20.1+ uses v2.

### Changed
- Refinement threshold still defaults to 3 blocks but is configurable (0.5–32.0); help and status quote the configured value.
- Capture ticks range expanded to 8–120; third-eye, multi-ray, warning and match-radius values now come from config.
- Nether coordinates are shown by default. Set `show_nether_coordinates = false` for the old 1.1.x estimate layout.
- Configured editor is wired only on 1.21.11 (Configured 2.7.4+) and 1.21.1 (Configured 2.6.3+); all other versions use the TOML file. Framework is not required anywhere.

### Requirements
Fabric Loader 0.20.1 and the matching Fabric API build:
- 26.4.1 — Fabric API `0.170.0+26.4.1`, Java 25+
- 1.21.11 — Fabric API `0.141.7+1.21.11`, Java 21+
- 1.21.1 — Fabric API `0.116.19+1.21.1`, Java 21+
- 1.20.1 — Fabric API `0.92.13+1.20.1`, Java 17+
- 1.16.5 — Fabric API `0.42.0+1.16`, Java 8+
- 1.16.1 — Fabric API `0.18.0+build.387-1.16.1`, Java 8+

### Upgrade
Replace the jar for your Minecraft version. Existing `config/eye2find-client.toml` is extended with new defaults; set `show_nether_coordinates = false` to restore the previous estimate layout. Old GitHub Release jars remain available.

**Changelog:** https://github.com/Lui-CEXcup/eye2find/blob/main/CHANGELOG.md
