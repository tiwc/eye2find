# Changelog

All notable user-visible changes to Eye2Find. Versions follow
[Semantic Versioning](https://semver.org/). Each version also has a GitHub Release with its
jar attached and a matching Git tag.

## [2.0.0] - 2026-12-20

[Release page](https://github.com/Lui-CEXcup/eye2find/releases/tag/v2.0.0) ·
[Download all jars](https://github.com/Lui-CEXcup/eye2find/releases/tag/v2.0.0)

### Added

- **Multi-version support.** One release includes jars for Minecraft **26.4.1** (newest),
  **1.21.11**, **1.21.1**, **1.20.1**, **1.16.5**, and **1.16.1**. The two classic
  speedrunning versions (1.16.1 and 1.16.5), the current 1.21.1 leaderboard version, the
  existing 1.21.11 line, and the requested 1.20.1 and newest 26.4.1 targets are all built
  from separate `mc/<version>` branches and tagged for source downloads.
- **Nether coordinates in estimates and `/eye2find status`** by default: e.g.
  `Stronghold estimate — X 1584, Z -112 (±1 block) · Nether X 198, Z -14.` The Nether pair
  is independently click-to-copy. Control it with `show_nether_coordinates`,
  `nether_coordinate_divisor` (default 8, vanilla portal ratio), and `coordinate_precision`.
- **Expanded customization: 20 settings in four sections** (`general`, `solver`, `capture`,
  `display`). New options cover dimension-change reset, close-throw confirmation policy,
  maximum eyes per search, refinement threshold, multi-ray solver toggle/minimum, minimum
  usable flight, very-close warning distance, minimum flight points, early-return ticks,
  eye match radius, Nether display/divisor, coordinate precision, and click-to-copy.
- Localized labels/tooltips and chat for all new settings and Nether output in the six
  shipped languages. English config reference regenerated at
  `config/eye2find-client.toml`; old 1.1.x configs gain defaults automatically on load.
- 1.16.1 client commands via a small `LocalPlayer.chat` mixin (Fabric API 0.18 predates
  client commands); 1.16.5 uses Fabric client command API v1; 1.20.1+ uses v2.

### Changed

- The default refinement threshold is still 3 blocks, but is now configurable
  (`refinement_error_threshold_blocks`, 0.5–32.0). Help and status messages quote the
  configured value.
- Capture range expanded to 8–120 ticks; third-eye, pair, multi-ray, match-radius and
  very-close thresholds now come from config instead of hard-coded constants.
- Nether coordinates are shown by default for every estimate (new behaviour). Set
  `show_nether_coordinates = false` for the 1.1.x message layout.
- Configured integration in 2.0.0 is included only on 1.21.11 (Configured 2.7.4+) and
  1.21.1 (Configured 2.6.3+); no compatible Fabric Configured build was wired for 26.4.1,
  1.20.1, or 1.16.x. The TOML config and all mod features work without Configured.
- `main` now targets the newest 26.4.1; previous 1.21.11 work continues on `mc/1.21.11`.

### Requirements

| Minecraft | Fabric API | Java | Jar |
|---|---|---|---|
| 26.4.1 | `0.170.0+26.4.1` | 25+ | `eye2find-2.0.0+26.4.1.jar` |
| 1.21.11 | `0.141.7+1.21.11` | 21+ | `eye2find-2.0.0+1.21.11.jar` |
| 1.21.1 | `0.116.19+1.21.1` | 21+ | `eye2find-2.0.0+1.21.1.jar` |
| 1.20.1 | `0.92.13+1.20.1` | 17+ | `eye2find-2.0.0+1.20.1.jar` |
| 1.16.5 | `0.42.0+1.16` | 8+ | `eye2find-2.0.0+1.16.5.jar` |
| 1.16.1 | `0.18.0+build.387-1.16.1` | 8+ | `eye2find-2.0.0+1.16.1.jar` |

Fabric Loader `0.20.1` is required by all six builds. Framework is never required.

### SHA-256

- `26.4.1`: `F87E24809649BFCB446E06B0034F9164445A6DCC28DD6FA3124F5986E99D3B62`
- `1.21.11`: `C4269A19DC3E431C7CBF4143B3ED76668F52CB68C2CAF6B7D3A681D24C2333BF`
- `1.21.1`: `11063193164F1D156A31F8B8C1940ED177CB8A70ED77992DD51FFD389ADF6934`
- `1.20.1`: `C81B09C8737CECF4F0138590F137B101BC630663664803B908B0140D25DE0BD5`
- `1.16.5`: `B07A9470651D9D1F9C40EED0A406FE5781FC3BCF25FE1043C9A0A2D99B23F185`
- `1.16.1`: `7F7705522507ABEED5FC63D0415146D9EEB9B02522236EEE33C2ED65C872C82E`

### Upgrade notes

- Replace the jar for your Minecraft version; keep the matching Fabric API build.
- Existing `config/eye2find-client.toml` is read and extended with new defaults. To restore
  the old estimate layout, set `show_nether_coordinates = false`.
- Old v1.1.2 release jars remain available for 1.21.11; v1.0.0 still requires Framework.

## [1.1.2] - 2026-12-20

[Release page](https://github.com/Lui-CEXcup/eye2find/releases/tag/v1.1.2) ·
[Download eye2find-1.1.2.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v1.1.2/eye2find-1.1.2.jar)

### Changed

- New pixel-art mod icon built around Minecraft's actual 16×16 Eye of Ender item texture,
  scaled 3× inside a hand-built flat 64px pixel badge. The badge adds amber/aqua
  triangulation bearings, throw-point gems, a 1px dark sprite outline, and a flat
  two-tone background — no gradients, glows, blurs, or sparkles.
- `tools/generate_icon.py` now reproducibly builds the icon from
  `tools/icon_assets/ender_eye.png`; README adds an icon credit note.

No gameplay, config, or compatibility changes. Requirements are unchanged from 1.1.1.

## [1.1.1] - 2026-12-20

[Release page](https://github.com/Lui-CEXcup/eye2find/releases/tag/v1.1.1) ·
[Download eye2find-1.1.1.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v1.1.1/eye2find-1.1.1.jar)

### Changed

- Refreshed the mod icon: a cleaner Eye of Ender with a clearer vertical slit pupil,
  brighter iris, tidier triangulation bearings and throw-point markers, a subtle survey
  reticle, and a less cluttered background. It stays legible at 32–64 px.
- `tools/generate_icon.py` was rewritten to produce the new artwork reproducibly.

No gameplay, config, or compatibility changes. Existing config files and translations work
unchanged.

## [1.1.0] - 2026-12-20

[Release page](https://github.com/Lui-CEXcup/eye2find/releases/tag/v1.1.0) ·
[Download eye2find-1.1.0.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v1.1.0/eye2find-1.1.0.jar)

### Added

- **Localization** for Brazilian Portuguese (`pt_br`), Simplified Chinese (`zh_cn`),
  European Spanish (`es_es`), Russian (`ru_ru`), and Japanese (`ja_jp`), alongside English
  (`en_us`). Chat, command help/status, clickable confirmation labels, and Configured
  labels/tooltips are translated; Russian uses one/few/many plural forms.
- A translation-consistency test that fails if a locale is missing keys or has different
  format placeholders from English.
- Tests for the config store: defaults, valid/invalid ranges, round-trip save, and raw-file
  reload.
- A README Download table, manual in-game test checklist, and this changelog.

### Changed

- **Framework is no longer required.** Eye2Find now owns its TOML config
  (`config/eye2find-client.toml`) and exposes it to Configured through its own optional
  custom provider. The previous Framework-based config implementation was removed.
- Configured, Mod Menu, and Catalogue are clearly documented as optional: the mod and its
  config file work without them; Mod Menu or Catalogue is only needed to open Configured's
  config list.
- Version bumped to `1.1.0`.

### Upgrade notes

- Existing `config/eye2find-client.toml` settings are read by the new config store with the
  same keys and ranges; no config rewrite is required.
- Framework can be removed if Eye2Find was its only user.
- Configured is still supported (2.7.4+); open its mod list with Mod Menu or Catalogue,
  then select Eye2Find.

## [1.0.0] - 2026-12-20

[Release page](https://github.com/Lui-CEXcup/eye2find/releases/tag/v1.0.0) ·
[Download eye2find-1.0.0.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v1.0.0/eye2find-1.0.0.jar)

Initial public release.

- Client-side triangulation from Eye of Ender throws, with click-to-copy estimated
  coordinates and an error margin.
- Clickable `[Count it]` confirmation for throws below the minimum separation.
- Optional third-eye refinement, continuing until the error margin is ±3 blocks or less.
- Configurable TOML settings through Framework, with Configured 2.7.4+ and Mod
  Menu/Catalogue for the in-game editor.
- **Requirements for this version:** Minecraft 1.21.11, Fabric Loader 0.20.1+, Fabric API
  0.141.7+1.21.11, Java 21+, and **Framework 0.13.6+** (required for the config system).
