# Eye2Find

Find a stronghold with two Eyes of Ender. Eye2Find is a client-side Fabric mod for Minecraft Java that records your throws, fits their bearings, and reports where to dig in chat - with click-to-copy **Overworld and Nether coordinates**, optional third-eye refinement, outlier-tolerant multi-ray consensus, optional per-stronghold map-mod waypoints, and 22 configurable settings.

![Eye2Find icon](src/main/resources/assets/eye2find/icon.png)

## Download

**Latest tagged release: [Eye2Find 2.0.0](https://github.com/tiwc/eye2find/releases/tag/v2.0.0)**. The `main` branch targets 26.4.1 and contains the unreleased improvements described below and in the [changelog](CHANGELOG.md#unreleased). Pick the jar for your Minecraft version; use Fabric Loader 0.20.1 and the matching Fabric API build. Client-only — the server needs nothing.

| Minecraft | Jar | Fabric API | Java |
|---|---|---|---|
| **26.4.1** | [eye2find-2.0.0+26.4.1.jar](https://github.com/tiwc/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B26.4.1.jar) | `0.170.0+26.4.1` | 25+ |
| **1.21.11** | [eye2find-2.0.0+1.21.11.jar](https://github.com/tiwc/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.21.11.jar) | `0.141.7+1.21.11` | 21+ |
| **1.21.1** | [eye2find-2.0.0+1.21.1.jar](https://github.com/tiwc/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.21.1.jar) | `0.116.19+1.21.1` | 21+ |
| **1.20.1** | [eye2find-2.0.0+1.20.1.jar](https://github.com/tiwc/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.20.1.jar) | `0.92.13+1.20.1` | 17+ |
| **1.16.5** | [eye2find-2.0.0+1.16.5.jar](https://github.com/tiwc/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.16.5.jar) | `0.42.0+1.16` | 8+ |
| **1.16.1** | [eye2find-2.0.0+1.16.1.jar](https://github.com/tiwc/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.16.1.jar) | `0.18.0+build.387-1.16.1` | 8+ |

1.16.1 and 1.16.5 are the classic speedrunning versions; 1.21.1 covers the current Any% Glitchless leaderboard. Every jar is attached to the [v2.0.0 release](https://github.com/tiwc/eye2find/releases/tag/v2.0.0), with source on `main` (26.4.1) and `mc/<version>` branches. Older downloads are under [Releases](https://github.com/tiwc/eye2find/releases); changes are in the [changelog](CHANGELOG.md).

## Use

1. **Throw an Eye of Ender.** Chat logs its launch point and bearing: `Eye 1 registered — X 9, Z 5, angle 86°.`
2. **Move 30–60 blocks sideways and throw a second eye.** Chat shows the estimate: `Stronghold estimate — X 1584, Z -112 (±1 block) · Nether X 198, Z -14.` Click either coordinate pair to copy it as `X Z`.
3. **Throw more eyes to tighten it.** A third eye, and further throws while the margin is above the refinement threshold (default ±3 blocks), refine the same estimate. Once enough eyes agree (three by default), the robust multi-ray solver fits their consensus and drops a disagreeing outlier aimed at a different stronghold. Throws closer than 16 blocks to a counted eye are not automatically accepted; click **`[Count it]`** to use one.
4. **Commands:** `/eye2find status`, `/eye2find reset`, `/eye2find undo`, `/eye2find waypoint`, `/eye2find config`, `/eye2find help` (alias `/e2f`). `/eye2find undo` removes the most recently counted eye and can restore a search that just completed; `/eye2find waypoint` creates or updates Eye2Find's own stronghold marker in a supported map mod; `/eye2find config [list | get <key> | set <key> <value> | reset]` reads and changes settings in-game.

## Map waypoints (optional)

If **JourneyMap** or **Xaero's Minimap** is installed, Eye2Find can publish its estimate as that map mod's own native waypoint:

- **JourneyMap** - through JourneyMap's official v2 plugin API under mod id `eye2find`.
- **Xaero's Minimap** - through Xaero's third-party waypoint container under the `eye2find:stronghold` origin. Xaero's World Map shows it when Xaero's Minimap is also installed; World Map installed alone cannot hold third-party waypoints.
- **One waypoint per stronghold.** The first estimate for a stronghold creates its waypoint; later estimates for the same stronghold update that same waypoint instead of stacking markers. An estimate in the same dimension farther than `waypoint_merge_radius_blocks` (default 64 blocks) from known strongholds is treated as a different stronghold and gets its own waypoint. Other strongholds' waypoints are left alone.
- **Deleted waypoints come back.** If you delete one of Eye2Find's waypoints in your map mod, the next estimate or `/eye2find waypoint` creates it again.
- With `create_waypoints = true` (default), the marker is created or updated whenever a new estimate is shown, and `/eye2find waypoint` updates it manually. Set `create_waypoints = false` to disable waypoints entirely (both automatic and `/eye2find waypoint`); `/eye2find waypoint` then reports that waypoints are disabled and shows how to re-enable them.
- Only Eye2Find-owned entries are created or replaced, and only the entry matching the current stronghold is touched. Player-created waypoints and other mods' waypoints are never listed, edited, or removed. Both integrations are optional soft dependencies; if neither map mod is installed, Eye2Find works normally and `/eye2find waypoint` reports that no supported map mod is available. JourneyMap integration is included in the 1.16.5, 1.20.1, 1.21.1, 1.21.11, and 26.4.1 builds; the 1.16.1 build supports Xaero's Minimap only.
- Eyes of Ender do not reveal the stronghold's Y coordinate, so the marker uses your current Y with the estimated X/Z in the throws' dimension.

## Configuration

Eye2Find reads `config/eye2find-client.toml` (created on first launch). The full commented reference, with all 22 settings and valid ranges, is [config/eye2find-client.toml](config/eye2find-client.toml). You can also inspect and change every setting in-game with `/eye2find config list`, `/eye2find config get <key>`, `/eye2find config set <key> <value>`, and `/eye2find config reset` (keys are accepted with or without their section prefix, e.g. `create_waypoints` or `display.create_waypoints`). The settings you are most likely to touch:

| Key | Default | Purpose |
|---|---|---|
| `show_nether_coordinates` | `true` | Append clickable Nether X/Z to estimates. Set `false` for the old layout. |
| `nether_coordinate_divisor` | `8.0` | Overworld-to-Nether X/Z divisor (vanilla portal ratio is 8). |
| `coordinate_precision` | `0` | Decimal places (0-2) shown and copied. |
| `click_to_copy` | `true` | Make estimate coordinates clickable copies. |
| `create_waypoints` | `true` | Create and update Eye2Find's own stronghold waypoints in JourneyMap or Xaero's Minimap. `false` disables automatic and manual waypoints. |
| `waypoint_merge_radius_blocks` | `64.0` | Estimates within this distance in the same dimension update the same stronghold waypoint; farther estimates create a new one (8-512). |
| `minimum_throw_separation` | `16` | Blocks from every counted eye before a new throw is auto-accepted. |
| `refinement_error_threshold_blocks` | `3.0` | Margin at or below which a 3+ eye search completes. |
| `enable_third_eye` | `true` | Allow third-eye and further refinement throws. |
| `capture_ticks` | `28` | Ticks spent tracking each eye while fitting its bearing (8-80). |

Values are re-read on the next throw, and `/eye2find config set` saves immediately. Existing configs are upgraded automatically. Invalid or missing values are corrected on load, as are conflicting combinations (for example `minimum_flight_points` and `early_return_ticks` are clamped to `capture_ticks`, and `very_close_warning_blocks` is kept below `minimum_throw_separation`). The optional [Configured](https://www.curseforge.com/minecraft/mc-mods/configured) editor exists only in the 1.21.11 (2.7.4+) and 1.21.1 (2.6.3+) builds; on 26.4.1 and other versions use `/eye2find config` or edit the TOML directly. Framework is never required.

## Notes

- Nether X/Z is Overworld X/Z divided by the configured divisor for portal placement — not a separate stronghold location, and rounded to the display precision.
- The solver uses only the measured launch points and bearings of your throws. It makes no assumptions about vanilla stronghold placement or ring behaviour, so it still works when a server or another mod changes where strongholds are located.
- X/Z is the triangulated estimate for the stronghold; it is not guaranteed to be the portal room, and Eyes of Ender do not reveal Y. Map waypoint markers use your current Y with the estimated X/Z and the throws' dimension.
- With three or more accepted eyes (at least `multi_ray_min_eyes`, default 3), the robust solver gives the largest agreeing consensus precedence over individual pairs, so a single bearing aimed at a different stronghold is ignored. With only two or three throws and no consensus, the lowest-margin pair fallback can still be affected by one bad bearing. Counted throws normally aim at the same stronghold.
- A confirmed `[Count it]` bypasses only minimum separation, not the crossing-angle check. New throws replace older confirmation offers, and a throw whose eye entity never appears times out after 60 ticks with a chat reminder.
- A dimension change resets the search by default; in-flight captures are always discarded. Missing or out-of-range config values are corrected on load.

## Build

`main` targets 26.4.1; other versions live on their `mc/<version>` branches. The build needs JDK 25 (Loom's requirement), and produces one jar per branch:

```powershell
.\gradlew.bat test    # 89 tests
.\gradlew.bat build   # jar in build/libs/ and dist/
```

## Credits and license

The icon builds on Minecraft's Eye of Ender item texture (© Mojang Studios / Microsoft, not covered by the MIT license); see [`tools/icon_assets/README.md`](tools/icon_assets/README.md) and [`tools/generate_icon.py`](tools/generate_icon.py). Code and documentation are [MIT licensed](LICENSE).
