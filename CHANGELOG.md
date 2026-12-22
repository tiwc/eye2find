# Changelog

All notable user-visible changes to Eye2Find. Versions follow
[Semantic Versioning](https://semver.org/). Each version also has a GitHub Release with its
jar attached and a matching Git tag.

## [2.1.2] - 2026-12-22

[Release page](https://github.com/tiwc/eye2find/releases/tag/v2.1.2) ·
[Download all jars](https://github.com/tiwc/eye2find/releases/tag/v2.1.2)

### Fixed

- **Xaero's Minimap / World Map waypoints now publish reliably in production Fabric
  instances.** 2.1.1 discovered Minecraft's identifier type from Xaero's API signature, but
  converted the displayed world's dimension key by taking the first identifier-returning
  accessor. A `ResourceKey` exposes both its registry (`minecraft:dimension`) and its
  location (`minecraft:overworld`), and reflection order is not fixed, so the dimension
  check could reject every waypoint update silently. The adapter now compares the target
  dimension against every identifier exposed by the dimension key. Verified in a live
  1.21.11 Fabric instance with Xaero's Minimap 26.6.2 and World Map 1.47.2: both automatic
  estimates and `/eye2find waypoint` create the per-stronghold waypoint under the
  `eye2find:stronghold` origin. Added identifier-accessor regression coverage (95 tests
  total).

## [2.1.1] - 2026-12-22

[Release page](https://github.com/tiwc/eye2find/releases/tag/v2.1.1) ·
[Download all jars](https://github.com/tiwc/eye2find/releases/tag/v2.1.1)

### Fixed

- **Xaero's Minimap / World Map waypoints now generate in production Fabric instances.**
  The Xaero adapter now discovers Minecraft's mapping-dependent resource identifier type
  from Xaero's own API signature and matches identifier accessors by return type, instead
  of looking up named Minecraft classes and invoking named Minecraft methods that are
  remapped to intermediary names at runtime. In 2.1.0 that lookup failed silently (logged
  only at debug level), so Xaero waypoints were never created while JourneyMap worked.
  Added reflection regression tests (95 tests total).

## [2.1.0] - 2026-12-22

[Release page](https://github.com/tiwc/eye2find/releases/tag/v2.1.0) ·
[Download all jars](https://github.com/tiwc/eye2find/releases/tag/v2.1.0)

### Added

- **Undo command:** `/eye2find undo` removes the most recently counted eye. If the search
  just auto-completed, undo restores the pre-clear search and re-emits its estimate, so a
  too-eager completion can be corrected with another throw.
- **Optional native map waypoints** for JourneyMap and Xaero's Minimap, using each mod's own
  API and never touching player or other-mod waypoints:
  - JourneyMap via a soft `journeymap` plugin entrypoint (JourneyMap API v2; API classes are
    compile-only and never bundled). Only waypoints registered under mod id `eye2find` are
    managed, and only the entry matching the current stronghold is replaced.
  - Xaero's Minimap via Xaero's third-party waypoint container under the
    `eye2find:stronghold` origin. Xaero's World Map displays Eye2Find's markers when Xaero's
    Minimap is installed; World Map alone cannot hold third-party waypoints.
  - **Per-stronghold waypoints:** each distinct stronghold gets its own waypoint with a
    stable id. Estimates within `display.waypoint_merge_radius_blocks` (new setting,
    default 64, range 8-512) of a known stronghold in the same dimension update that
    stronghold's waypoint; farther estimates create another waypoint, leaving the first
    untouched. If the player deletes one of Eye2Find's waypoints, the next estimate or
    `/eye2find waypoint` recreates it.
  - New `display.create_waypoints` setting (default `true`) automatically creates or
    updates Eye2Find's waypoints whenever a new estimate is shown; `/eye2find waypoint`
    updates them manually. Setting `create_waypoints = false` disables waypoints entirely,
    both automatic and manual; `/eye2find waypoint` then reports that waypoints are
    disabled and how to re-enable them. Waypoints use the estimate X/Z, the player's
    current Y (eyes do not reveal stronghold Y), the throws' dimension, and the localized
    name.
- **In-game config command:** `/eye2find config` (or `config list`) lists every setting,
  `/eye2find config get <key>` shows one value, `/eye2find config set <key> <value>` validates
  and saves a change, and `/eye2find config reset` restores all defaults. Keys work with or
  without their section prefix (for example `create_waypoints` or
  `display.create_waypoints`), case-insensitively; boolean values accept `true`/`false` in
  any case. Cross-field rules are applied after every change. On versions with the client
  command API (all except 1.16.1), tab completion suggests keys and boolean values.
- **Outlier-tolerant multi-ray consensus:** the multi-ray solver now seeds candidate
  intersections from ray pairs, classifies agreeing inliers, refits each distinct inlier
  set with weighted least squares, removes remaining worst violations and expands the
  consensus. With enough accepted eyes, the highest-support agreeing fit takes precedence
  over individual pairs, so one eye aimed at a different stronghold is ignored instead of
  dragging the estimate away; without a consensus the lowest-margin pair fallback remains.
- Cross-field config normalization on load: `minimum_flight_points` and
  `early_return_ticks` are clamped to `capture_ticks`, `early_return_ticks` is raised to
  at least `minimum_flight_points`, and `very_close_warning_blocks` is kept below
  `minimum_throw_separation`. Corrected configs are saved and logged.
- New unit tests covering the extracted search state machine (undo, confirmations, timeout,
  dimension changes, guidance, listener isolation, config commands), robust solver
  outlier/consensus cases, waypoint registry fan-out/failure isolation, per-stronghold
  waypoint tracking and matching, config cross-field normalization and sample config parity
  (89 tests total).

### Changed

- Tightened validated config ranges: `capture_ticks` is now 8–80 (was 8–120) and
  `minimum_flight_points` is now 2–8 (was 2–12). Configs with out-of-range values are
  corrected on load.
- Chat feedback now reports a timed-out pending throw, undo results, and map-waypoint
  updates or unavailability. Help text lists `undo`, `waypoint`, and `config`, and notes
  that settings can be changed with `/eye2find config` or in the TOML file.
- Estimate listener failures (optional waypoint backends) are logged and isolated from the
  search state machine. The dimension of each shown estimate is captured with it so manual
  waypoint updates never use an estimate from another dimension.
- Simplified generated config header/comment wording (no Configured claim on 26.4.1);
  new labels, messages, and solver tooltip are translated in all six shipped locales.
- README, CurseForge description, config reference, and changelog now document 22 settings
  and the new commands, per-stronghold waypoints, config disable switch, and optional
  waypoint integrations.

### Fixed

- With `max_eyes_per_search = 1`, the first accepted eye now completes and clears the
  search instead of leaving a stuck single-eye state, and `/eye2find undo` can restore it.

## [2.0.0] - 2026-12-20

[Release page](https://github.com/tiwc/eye2find/releases/tag/v2.0.0) ·
[Download all jars](https://github.com/tiwc/eye2find/releases/tag/v2.0.0)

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

[Release page](https://github.com/tiwc/eye2find/releases/tag/v1.1.2) ·
[Download eye2find-1.1.2.jar](https://github.com/tiwc/eye2find/releases/download/v1.1.2/eye2find-1.1.2.jar)

### Changed

- New pixel-art mod icon built around Minecraft's actual 16×16 Eye of Ender item texture,
  scaled 3× inside a hand-built flat 64px pixel badge. The badge adds amber/aqua
  triangulation bearings, throw-point gems, a 1px dark sprite outline, and a flat
  two-tone background — no gradients, glows, blurs, or sparkles.
- `tools/generate_icon.py` now reproducibly builds the icon from
  `tools/icon_assets/ender_eye.png`; README adds an icon credit note.

No gameplay, config, or compatibility changes. Requirements are unchanged from 1.1.1.

## [1.1.1] - 2026-12-20

[Release page](https://github.com/tiwc/eye2find/releases/tag/v1.1.1) ·
[Download eye2find-1.1.1.jar](https://github.com/tiwc/eye2find/releases/download/v1.1.1/eye2find-1.1.1.jar)

### Changed

- Refreshed the mod icon: a cleaner Eye of Ender with a clearer vertical slit pupil,
  brighter iris, tidier triangulation bearings and throw-point markers, a subtle survey
  reticle, and a less cluttered background. It stays legible at 32–64 px.
- `tools/generate_icon.py` was rewritten to produce the new artwork reproducibly.

No gameplay, config, or compatibility changes. Existing config files and translations work
unchanged.

## [1.1.0] - 2026-12-20

[Release page](https://github.com/tiwc/eye2find/releases/tag/v1.1.0) ·
[Download eye2find-1.1.0.jar](https://github.com/tiwc/eye2find/releases/download/v1.1.0/eye2find-1.1.0.jar)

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

[Release page](https://github.com/tiwc/eye2find/releases/tag/v1.0.0) ·
[Download eye2find-1.0.0.jar](https://github.com/tiwc/eye2find/releases/download/v1.0.0/eye2find-1.0.0.jar)

Initial public release.

- Client-side triangulation from Eye of Ender throws, with click-to-copy estimated
  coordinates and an error margin.
- Clickable `[Count it]` confirmation for throws below the minimum separation.
- Optional third-eye refinement, continuing until the error margin is ±3 blocks or less.
- Configurable TOML settings through Framework, with Configured 2.7.4+ and Mod
  Menu/Catalogue for the in-game editor.
- **Requirements for this version:** Minecraft 1.21.11, Fabric Loader 0.20.1+, Fabric API
  0.141.7+1.21.11, Java 21+, and **Framework 0.13.6+** (required for the config system).
