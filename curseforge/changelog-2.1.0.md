## Eye2Find 2.1.0 - per-stronghold waypoints + config command

### Added
- **Per-stronghold map waypoints (optional):** JourneyMap (official v2 plugin API) and Xaero's Minimap (third-party waypoint container under the `eye2find:stronghold` origin). Each distinct stronghold gets its own waypoint with a stable id, so a refined estimate updates the same marker while a farther estimate (beyond `waypoint_merge_radius_blocks`, default 64) creates a new one. If you delete an Eye2Find waypoint, the next estimate or `/eye2find waypoint` recreates it. Only Eye2Find-owned entries are touched; player and other-mod waypoints are never edited or removed. JourneyMap integration is included in the 1.16.5, 1.20.1, 1.21.1, 1.21.11, and 26.4.1 builds; 1.16.1 supports Xaero's Minimap only.
- **Waypoint config switch:** `display.create_waypoints` (default `true`) enables automatic and manual waypoints; `false` disables both, and `/eye2find waypoint` reports how to re-enable them.
- **In-game config command:** `/eye2find config` (or `config list`) lists every setting, `get <key>` shows one value, `set <key> <value>` validates and saves a change, and `reset` restores defaults. Keys work with or without their section prefix and case-insensitively; booleans accept `true`/`false` in any case. Cross-field rules are applied after every change. Tab completion suggests keys and boolean values on every version except 1.16.1.
- **Undo command:** `/eye2find undo` removes the most recently counted eye and can restore a search that just auto-completed.
- **Outlier-tolerant multi-ray consensus:** with enough accepted eyes, the highest-support agreeing fit takes precedence over individual pairs, so one eye aimed at a different stronghold is ignored instead of pulling the estimate away.
- **22 config options in four sections**, including the new `waypoint_merge_radius_blocks` (8-512, default 64). Config files are upgraded automatically and conflicting values are normalized on load.
- New localized messages in all six languages (English, Portuguese, Chinese, Spanish, Russian, Japanese).

### Changed
- `capture_ticks` range is now 8-80 and `minimum_flight_points` is now 2-8; out-of-range values are corrected on load.
- Chat feedback now reports timed-out throws, undo results, and map waypoint updates or unavailability.
- The Configured in-game editor remains wired on 1.21.11 (Configured 2.7.4+) and 1.21.1 (Configured 2.6.3+) and now applies cross-field normalization before saving. Framework is not required anywhere.

### Fixed
- With `max_eyes_per_search = 1`, the first accepted eye now completes and clears the search instead of leaving a stuck single-eye state; `/eye2find undo` can restore it.

### Requirements
Fabric Loader 0.20.1 and the matching Fabric API build:
- 26.4.1 - Fabric API `0.170.0+26.4.1`, Java 25+
- 1.21.11 - Fabric API `0.141.7+1.21.11`, Java 21+
- 1.21.1 - Fabric API `0.116.19+1.21.1`, Java 21+
- 1.20.1 - Fabric API `0.92.13+1.20.1`, Java 17+
- 1.16.5 - Fabric API `0.42.0+1.16`, Java 8+
- 1.16.1 - Fabric API `0.18.0+build.387-1.16.1`, Java 8+

### Upgrade
Replace the jar for your Minecraft version. Existing `config/eye2find-client.toml` files are extended with new defaults automatically. Optional map mods and Configured remain soft dependencies; Eye2Find works without them. Old GitHub Release jars remain available.

**Changelog:** https://github.com/tiwc/eye2find/blob/main/CHANGELOG.md
