# Changelog

All notable user-visible changes to Eye2Find. Versions follow
[Semantic Versioning](https://semver.org/). Each version also has a GitHub Release with its
jar attached and a matching Git tag.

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
