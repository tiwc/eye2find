# Changelog

All notable user-visible changes to Eye2Find. Versions follow
[Semantic Versioning](https://semver.org/). Each version also has a GitHub Release with its
jar attached and a matching Git tag.

## [2.0.0] - 2026-12-20

[Release page](https://github.com/Lui-CEXcup/eye2find/releases/tag/v2.0.0) ·
[Download all jars](https://github.com/Lui-CEXcup/eye2find/releases/tag/v2.0.0)

### Added

- **Six Minecraft versions:** 26.4.1, 1.21.11, 1.21.1, 1.20.1, 1.16.5, and 1.16.1, with
  separate `mc/<version>` source branches and tags. 1.16.1/1.16.5 cover the two classic
  speedrunning versions; 1.21.1 is included as the current leaderboard version.
- **Nether coordinates in estimates and `/eye2find status`** by default: e.g.
  `Stronghold estimate — X 1584, Z -112 (±1 block) · Nether X 198, Z -14.` The Nether pair
  is independently click-to-copy.
- **Expanded customization: 20 settings across `general`, `solver`, `capture`, and
  `display`.** New options cover dimension-change reset, close-throw policy, maximum eyes
  per search, refinement threshold, multi-ray solver controls, minimum usable flight,
  very-close warning distance, minimum flight points, early-return ticks, match radius,
  Nether display/divisor, coordinate precision, and click-to-copy.
- New labels, tooltips, and chat localized in the six shipped languages. 1.16.1 client
  commands use a small `LocalPlayer.chat` mixin; 1.16.5 uses Fabric's v1 command API, and
  1.20.1+ uses v2.

### Changed

- Refinement threshold still defaults to 3 blocks but is configurable (0.5–32.0); capture
  ticks expanded to 8–120; other thresholds moved into the config.
- Nether coordinates are shown by default; set `show_nether_coordinates = false` for the
  1.1.x layout.
- Configured editor is wired only on 1.21.11 (Configured 2.7.4+) and 1.21.1 (2.6.3+);
  every other version uses the TOML file. `main` now targets 26.4.1. Framework is not
  required.

### Upgrade notes

- Replace the jar for your Minecraft version and keep the matching Fabric API build.
  Existing configs gain the new defaults automatically. Requirements are in the
  [README download table](README.md#download). Older v1.x releases remain available.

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
