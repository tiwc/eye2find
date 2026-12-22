# Eye2Find

Find a stronghold with two Eyes of Ender. Eye2Find is a client-side Fabric mod for Minecraft Java that records your throws, fits their bearings, and reports where to dig in chat — with click-to-copy **Overworld and Nether coordinates**, optional third-eye refinement, and 20 configurable settings.

![Eye2Find icon](src/main/resources/assets/eye2find/icon.png)

## Download

**Latest release: [Eye2Find 2.0.0](https://github.com/Lui-CEXcup/eye2find/releases/tag/v2.0.0)**. Pick the jar for your Minecraft version; use Fabric Loader 0.20.1 and the matching Fabric API build. Client-only — the server needs nothing.

| Minecraft | Jar | Fabric API | Java |
|---|---|---|---|
| **26.4.1** | [eye2find-2.0.0+26.4.1.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B26.4.1.jar) | `0.170.0+26.4.1` | 25+ |
| **1.21.11** | [eye2find-2.0.0+1.21.11.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.21.11.jar) | `0.141.7+1.21.11` | 21+ |
| **1.21.1** | [eye2find-2.0.0+1.21.1.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.21.1.jar) | `0.116.19+1.21.1` | 21+ |
| **1.20.1** | [eye2find-2.0.0+1.20.1.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.20.1.jar) | `0.92.13+1.20.1` | 17+ |
| **1.16.5** | [eye2find-2.0.0+1.16.5.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.16.5.jar) | `0.42.0+1.16` | 8+ |
| **1.16.1** | [eye2find-2.0.0+1.16.1.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.16.1.jar) | `0.18.0+build.387-1.16.1` | 8+ |

1.16.1 and 1.16.5 are the classic speedrunning versions; 1.21.1 covers the current Any% Glitchless leaderboard. Every jar is attached to the [v2.0.0 release](https://github.com/Lui-CEXcup/eye2find/releases/tag/v2.0.0), with source on `main` (26.4.1) and `mc/<version>` branches. Older downloads are under [Releases](https://github.com/Lui-CEXcup/eye2find/releases); changes are in the [changelog](CHANGELOG.md).

## Use

1. **Throw an Eye of Ender.** Chat logs its launch point and bearing: `Eye 1 registered — X 9, Z 5, angle 86°.`
2. **Move 30–60 blocks sideways and throw a second eye.** Chat shows the estimate: `Stronghold estimate — X 1584, Z -112 (±1 block) · Nether X 198, Z -14.` Click either coordinate pair to copy it as `X Z`.
3. **Throw more eyes to tighten it.** A third eye, and further throws while the margin is above the refinement threshold (default ±3 blocks), refine the same estimate. Throws closer than 16 blocks to a counted eye are not automatically accepted; click **`[Count it]`** to use one.
4. **Commands:** `/eye2find status`, `/eye2find reset`, `/eye2find help` (alias `/e2f`).

## Configuration

Eye2Find reads `config/eye2find-client.toml` (created on first launch). The full commented reference, with all 20 settings and valid ranges, is [config/eye2find-client.toml](config/eye2find-client.toml). The settings you are most likely to touch:

| Key | Default | Purpose |
|---|---|---|
| `show_nether_coordinates` | `true` | Append clickable Nether X/Z to estimates. Set `false` for the old layout. |
| `nether_coordinate_divisor` | `8.0` | Overworld-to-Nether X/Z divisor (vanilla portal ratio is 8). |
| `coordinate_precision` | `0` | Decimal places (0–2) shown and copied. |
| `click_to_copy` | `true` | Make estimate coordinates clickable copies. |
| `minimum_throw_separation` | `16` | Blocks from every counted eye before a new throw is auto-accepted. |
| `refinement_error_threshold_blocks` | `3.0` | Margin at or below which a 3+ eye search completes. |
| `enable_third_eye` | `true` | Allow third-eye and further refinement throws. |
| `capture_ticks` | `28` | Ticks spent tracking each eye while fitting its bearing. |

Values are re-read on the next throw. Existing 1.1.x configs are upgraded automatically. The optional [Configured](https://www.curseforge.com/minecraft/mc-mods/configured) editor works only on **1.21.11** (2.7.4+) and **1.21.1** (2.6.3+); edit the TOML on other versions. Framework is never required.

## Notes

- Nether X/Z is Overworld X/Z divided by the configured divisor for portal placement — not a separate stronghold location, and rounded to the display precision.
- X/Z is the stronghold's locate position; it is not guaranteed to be the portal room, and Eyes of Ender do not reveal Y. All counted throws must aim at the same stronghold.
- A confirmed `[Count it]` bypasses only minimum separation, not the crossing-angle check. New throws replace older confirmation offers. Missing or out-of-range config values are corrected on load.

## Build

`main` targets 26.4.1; other versions live on their `mc/<version>` branches. The build needs JDK 25 (Loom's requirement), and produces one jar per branch:

```powershell
.\gradlew.bat test    # 60 tests
.\gradlew.bat build   # jar in build/libs/ and dist/
```

## Credits and license

The icon builds on Minecraft's Eye of Ender item texture (© Mojang Studios / Microsoft, not covered by the MIT license); see [`tools/icon_assets/README.md`](tools/icon_assets/README.md) and [`tools/generate_icon.py`](tools/generate_icon.py). Code and documentation are [MIT licensed](LICENSE).
