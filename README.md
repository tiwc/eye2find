# Eye2Find

**Find a stronghold with two Eyes of Ender.** Eye2Find is a client-side Fabric mod for Minecraft Java that records the launch point and horizontal angle of each eye you throw, intersects the bearings, and tells you where to dig in chat. An optional third eye — and further throws while the margin is still wide — tightens the estimate. Estimates also include **Nether portal coordinates** by default.

Repository: [Lui-CEXcup/eye2find](https://github.com/Lui-CEXcup/eye2find)

![Eye2Find icon](src/main/resources/assets/eye2find/icon.png)

## Download

**Latest release: Eye2Find 2.0.0** — one release with a jar for every supported Minecraft version.

[All releases](https://github.com/Lui-CEXcup/eye2find/releases) · [Changelog](CHANGELOG.md) · [Install instructions](#install)

| Minecraft | Download | Fabric API | Java |
|---|---|---|---|
| **26.4.1** (newest) | [eye2find-2.0.0+26.4.1.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B26.4.1.jar) | `0.170.0+26.4.1` | 25+ |
| **1.21.11** | [eye2find-2.0.0+1.21.11.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.21.11.jar) | `0.141.7+1.21.11` | 21+ |
| **1.21.1** | [eye2find-2.0.0+1.21.1.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.21.1.jar) | `0.116.19+1.21.1` | 21+ |
| **1.20.1** | [eye2find-2.0.0+1.20.1.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.20.1.jar) | `0.92.13+1.20.1` | 17+ |
| **1.16.5** | [eye2find-2.0.0+1.16.5.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.16.5.jar) | `0.42.0+1.16` | 8+ |
| **1.16.1** | [eye2find-2.0.0+1.16.1.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v2.0.0/eye2find-2.0.0%2B1.16.1.jar) | `0.18.0+build.387-1.16.1` | 8+ |

Choose the row for the Minecraft version you play, and use the Fabric API build listed for that
version. **Eye2Find 1.16.1 and 1.16.5 cover the two classic speedrunning versions; 1.21.1 is included
as the current Any% Glitchless leaderboard version; 1.21.11 is kept for continuity; 1.20.1 and
26.4.1 are the requested modding/newest targets.** All six jars are attached to the
[v2.0.0 release](https://github.com/Lui-CEXcup/eye2find/releases/tag/v2.0.0); each target also has
its own source branch and tag (see [Releases and versioning](#releases-and-versioning)).

Previous releases: [1.1.2](https://github.com/Lui-CEXcup/eye2find/releases/tag/v1.1.2) ·
[1.1.1](https://github.com/Lui-CEXcup/eye2find/releases/tag/v1.1.1) ·
[1.1.0](https://github.com/Lui-CEXcup/eye2find/releases/tag/v1.1.0) ·
[1.0.0](https://github.com/Lui-CEXcup/eye2find/releases/tag/v1.0.0) (requires Framework 0.13.6+).

## What it does

- Automatically records every accepted Eye of Ender **you** throw: X/Z, angle, and whether it was forced in with a click-to-confirm.
- Keeps chat short: one line per counted eye, then the estimated X/Z with a `±` margin **and Nether portal coordinates**.
- Makes the estimated Overworld **and Nether** coordinate pairs click to copy separately.
- Stops any throw that is too close to a registered eye from counting automatically and offers a clickable **`[Count it]`** chat action instead.
- After two counted eyes, gives an estimate. With third-eye refinement on, a third eye (and further throws while the margin is above the configured threshold) tightens it. All counted eyes stay in the fit.
- **20 configurable options** across four sections: completion behaviour, solver thresholds, flight capture, and display (Nether coordinates, precision, click-to-copy, and more).
- Localized in-game chat and config labels for English, Brazilian Portuguese, Simplified Chinese, Spanish, Russian, and Japanese.
- Ignores other players' eyes, needs no server install, and uses no custom rendering.

## Requirements

**Required:** a Minecraft version from the table above, Fabric Loader `0.20.1`, the matching Fabric API version, and the listed Java version. The mod is client-only (`"environment": "client"`); the server does not need Eye2Find.

**Optional in-game editor:** [Configured](https://www.curseforge.com/minecraft/mc-mods/configured) plus Mod Menu or Catalogue. In this release Eye2Find's custom Configured provider is bundled for **1.21.11** (Configured 2.7.4+) and **1.21.1** (Configured 2.6.3+). Configured is not required to run Eye2Find on any version; on 26.4.1, 1.20.1, 1.16.5, and 1.16.1 there was no compatible Fabric Configured build wired up, so edit `config/eye2find-client.toml` directly. Framework is not required.

Configured here means **MrCrayfish's Configured** (the configuration-screen mod), not the unrelated server-rules project of the same name.

## Install

1. Install Fabric Loader `0.20.1` for your chosen Minecraft version.
2. Put the matching [Fabric API](https://modrinth.com/mod/fabric-api) build from the download table in your `mods` folder.
3. Download the matching Eye2Find jar from the [v2.0.0 release](https://github.com/Lui-CEXcup/eye2find/releases/tag/v2.0.0) and put it in the same `mods` folder.
4. Optional (1.21.1 / 1.21.11 only): also install Configured and Mod Menu or Catalogue to edit settings in-game.
5. Start the game with the Fabric profile.

## Use

1. **Throw an Eye of Ender** like normal. Wait for the chat confirmation:
   `Eye 1 registered — X ..., Z ..., angle ...°.`
2. **Move away from the first throw**, mostly *sideways*. By default the next throw must be at least 16 blocks from every registered eye; 30–60 blocks sideways gives a tighter estimate.
3. **Throw a second Eye of Ender.** Once counted, chat shows:
   `Stronghold estimate — X ..., Z ... (±N blocks) · Nether X ..., Z ...`
4. **Click either coordinate pair** to copy it as `X Z`. Hovering shows exactly what will be copied, e.g. `Click to copy: 1584 -112` or `Click to copy: 198 -14`.
5. **Optional: throw more eyes to tighten it.** See [More throws](#more-throws-and-the-refinement-threshold) below.

### Example chat

From a real run (values from before Nether coordinates were added; 2.0.0 appends `· Nether X ...`):

```text
[Eye2Find] Eye 1 registered — X 9, Z 5, angle 86°.
[Eye2Find] Eye 2 registered — X 26, Z 28, angle 85°.
[Eye2Find] Stronghold estimate — X 1583, Z -112 (±11 blocks) · Nether X 198, Z -14.
[Eye2Find] Eye 3 registered — X 1579, Z -106, angle 37°.
[Eye2Find] Stronghold estimate — X 1584, Z -112 (±1 block) · Nether X 198, Z -14.
```

The Nether pair is the Overworld estimate divided by `nether_coordinate_divisor` (8 by default, matching vanilla's Nether portal ratio). It is a portal-coordinate convenience, not a claim that the stronghold itself is in the Nether. Disable it with `show_nether_coordinates = false`.

### Too-close throws and `[Count it]`

A throw is **too close** when its launch point is less than `minimum_throw_separation` blocks (default 16) from **any** already registered eye in the search.

- A too-close throw is **not counted automatically** and gets no eye number.
- Chat offers a clickable **`[Count it]`** action. Clicking counts the throw as the next eye and allows pairs involving it to be closer than the minimum; the minimum ray-angle rule still applies. Set `confirm_close_throws = false` to ignore close throws instead (the chat shows `... Not counted.`).
- Throws at or below `very_close_warning_blocks` (default 10) from the nearest eye use `Very close to eye #N (...)`; between that and the minimum they use `Too close to eye #N (...)`. Both are clickable.
- Starting a new throw replaces the previous offer; a stale click says `That throw confirmation has expired.`

### More throws and the refinement threshold

With `enable_third_eye = true` (default):

- Two counted eyes produce an estimate and the session stays open for an optional third eye.
- A third (and any later) counted eye is added to the same search; **all counted eyes are kept**.
- Once **at least three counted eyes** give an error margin at or below `refinement_error_threshold_blocks` (default **3**, range 0.5–32.0), the estimate is shown and the search completes.
- If the margin is still above the threshold, the search stays open for more eyes. Continue until the margin reaches the threshold, `max_eyes_per_search` is hit (0 = unlimited), or you run `/eye2find reset`.
- The chat value is the error margin rounded up to a whole block; `±3` with the default threshold completes, `±4` keeps refining.
- Setting `use_multi_ray_solver = false` limits estimates to pairs; `multi_ray_min_eyes` (default 3) controls when the joint multi-ray fit joins the comparison.
- With `enable_third_eye = false`, only two accepted eyes are used; the search clears after the second accepted eye is processed. When `max_eyes_per_search` is non-zero, the search clears after that many accepted eyes; if no estimate is usable yet, the guidance message is shown first.

### Where to dig

- **X/Z** is the point the eyes aim at: Minecraft's stronghold *locate position* for the stronghold's chunk. It is normally near the middle of the complex but **not guaranteed to be the portal room**.
- **Y is not revealed by Eyes of Ender.** Mine down near the reported X/Z and explore the stone-brick corridors.
- **Nether X/Z** is Overworld X/Z divided by the configured divisor (8 by default) for portal placement. Use it to build a portal at the equivalent Nether location; the portal ratio is approximate at the edges of the world and coordinates are rounded for display.
- **Accuracy** is an estimate of triangulation uncertainty, not a guarantee. Wider separation (30+ blocks, mostly sideways) and an extra useful angle tighten it. Mine a small area around the estimate.
- All counted throws must aim at the **same** stronghold. If an estimate looks implausible, `/eye2find reset` and throw fresh eyes.

### Tips

- Angles are compass bearings: **0° = north, 90° = east, 180° = south, 270° = west**.
- Eye2Find follows each eye for `capture_ticks` ticks (28 by default) before fitting its bearing.
- Throwing the next eye before the previous finishes is fine; each is tracked independently.
- Minimum separation is horizontal; moving only vertically does not help.
- If chat says the bearings are too close to parallel, move sideways (perpendicular to the eyes' flight direction).
- Eye2Find only tracks the local player's own throws.

## Configuration

Eye2Find owns its config; no config library is required. The file is:

```text
<game directory>/config/eye2find-client.toml
```

On a standard Fabric client that is `.minecraft/config/eye2find-client.toml`. It is created on first launch; [`config/eye2find-client.toml`](config/eye2find-client.toml) in the repository is the default reference. Values are read on demand; raw edits apply on the next throw. Existing 1.1.x configs are upgraded automatically: missing keys get their defaults and the file is rewritten with comments.

On **1.21.11** and **1.21.1**, Configured can edit the same settings in-game (labels/tooltips translated). On 26.4.1, 1.20.1, and 1.16.x, edit the TOML directly.

| Section | Key | Default | Range | What it does |
|---|---|---:|---|---|
| `general` | `enable_third_eye` | `true` | boolean | Allow a third eye and further throws while the margin is above the refinement threshold. |
| `general` | `idle_reset_seconds` | `300` | 0–3600 | Start a new search after this many seconds without a throw; 0 disables. |
| `general` | `reset_on_dimension_change` | `true` | boolean | Start a new search on world/dimension change. If false, accepted eyes are kept and only in-flight captures are discarded. |
| `general` | `confirm_close_throws` | `true` | boolean | Offer clickable `[Count it]` for close throws; if false they are ignored instead. |
| `general` | `max_eyes_per_search` | `0` | 0–32 | Clear the search after this many accepted eyes; 0 = unlimited. |
| `solver` | `minimum_throw_separation` | `16` | 4–64 | Minimum horizontal distance in blocks from every registered eye for automatic counting. |
| `solver` | `minimum_ray_angle_degrees` | `0.35` | 0.05–10.0 | Minimum acute angle between two bearings for a two-eye estimate. |
| `solver` | `refinement_error_threshold_blocks` | `3.0` | 0.5–32.0 | Margin at or below which a 3+ eye search completes. |
| `solver` | `use_multi_ray_solver` | `true` | boolean | Include the joint least-squares fit for enough eyes. |
| `solver` | `multi_ray_min_eyes` | `3` | 3–8 | Minimum accepted eyes before the joint fit is considered. |
| `solver` | `minimum_usable_flight_blocks` | `0.5` | 0.1–10.0 | Flights shorter than this are rejected as unreadable. |
| `solver` | `very_close_warning_blocks` | `10.0` | 0.0–64.0 | Distance at or below which the stronger "Very close" warning is used. |
| `capture` | `capture_ticks` | `28` | 8–120 | Ticks to follow an eye before fitting its bearing. |
| `capture` | `minimum_flight_points` | `2` | 2–12 | Minimum outbound flight samples needed to fit a bearing. |
| `capture` | `early_return_ticks` | `6` | 2–40 | Finish capturing early once the eye is returning and has been tracked this many ticks. |
| `capture` | `match_radius_blocks` | `6.0` | 1.0–16.0 | Maximum spawn distance from your throw for an eye entity to be matched to it. |
| `display` | `show_nether_coordinates` | `true` | boolean | Append clickable Nether portal X/Z to estimates. |
| `display` | `nether_coordinate_divisor` | `8.0` | 1.0–64.0 | Divisor from Overworld X/Z to Nether X/Z (vanilla ratio 8). |
| `display` | `coordinate_precision` | `0` | 0–2 | Decimal places for displayed and copied coordinates; 0 rounds to whole blocks. |
| `display` | `click_to_copy` | `true` | boolean | Make estimate coordinates clickable copies; if false they are plain text. |

## Translations

Chat, command help/status, clickable labels, the new Nether line, and all config labels/tooltips are localized in [the lang folder](src/main/resources/assets/eye2find/lang): English (`en_us`), Português (Brasil, `pt_br`), 简体中文 (`zh_cn`), Español (`es_es`), Русский (`ru_ru`), and 日本語 (`ja_jp`). Pick the language in Minecraft's menu; missing keys fall back to English. The README is English-only. A test compares every locale's keys and `%s` placeholders against English.

## Commands

Client-side commands (alias `/e2f`):

| Command | What it does |
|---|---|
| `/eye2find` or `/eye2find help` | Show usage, including the current refinement threshold. |
| `/eye2find status` | Show counted eyes, angles, the current estimate with Nether coordinates, and any eyes in flight or awaiting confirmation. |
| `/eye2find reset` | Clear the current search and start over. |
| `/eye2find confirm <token>` | Internal handler for the clickable `[Count it]` link; you do not need to type it. |

On 1.16.5 these use Fabric's client command API v1. On 1.16.1 Fabric API 0.18 predates client commands, so a small `LocalPlayer.chat` mixin intercepts `/eye2find ...` and `/e2f ...` before they reach the server; the same commands and `[Count it]` buttons work. On all other versions the standard Fabric client-command API is used. Commands never require a server-side mod.

The search resets automatically on a dimension/world change (when `reset_on_dimension_change = true`), after the idle period, and when the configured completion condition is reached. A two-eye estimate does not reset by itself while third-eye refinement is enabled.

## How it works

Eye2Find uses only client-visible information from Fabric API events:

1. **Catch the local use** with `UseItemCallback`, recording the launch position.
2. **Match the eye entity** via `ClientEntityEvents.ENTITY_LOAD` (or the 1.16 event equivalent), within `match_radius_blocks` of your throw.
3. **Fit the bearing** from outbound X/Z samples, weighted by distance squared, stopping at the eye's turn-around. The horizontal path points at the stronghold's locate position; Y is ignored.
4. **Check separation and accept or ask.** Too-close throws offer `[Count it]` with a one-use token (or are ignored if `confirm_close_throws = false`).
5. **Intersect the rays:** every usable pair, plus a weighted least-squares fit of all rays when enabled and enough eyes exist. Inconsistent rays are rejected from the joint fit.
6. **Estimate the error** with `sqrt(2 * trace(covariance))`; all candidates are compared and the lowest margin wins.
7. **Drive the session.** The best estimate is announced, with Nether X/Z (`Overworld / divisor`) appended by default; completion follows `enable_third_eye`, `refinement_error_threshold_blocks`, and `max_eyes_per_search`.

Source: [`geometry/`](src/main/java/dev/eye2find/geometry) (plain Java), [`config/Eye2FindConfig.java`](src/main/java/dev/eye2find/config/Eye2FindConfig.java), [`client/`](src/client/java/dev/eye2find/client). The Configured provider exists only on the 1.21.x branches.

## Build from source

All targets build with **Gradle 9.9.4 via the wrapper** and Fabric Loom 1.20.2; Loom requires **JDK 25** to run Gradle even when the mod targets Java 8, 17, or 21. The 26.4.1 branch uses the unobfuscated `net.fabricmc.fabric-loom` setup; the other branches use `fabric-loom-remap` with Mojang mappings.

Supported branches/targets:

| Branch | Minecraft | Mod version |
|---|---|---|
| `main` | 26.4.1 | `2.0.0+26.4.1` |
| `mc/1.21.11` | 1.21.11 | `2.0.0+1.21.11` |
| `mc/1.21.1` | 1.21.1 | `2.0.0+1.21.1` |
| `mc/1.20.1` | 1.20.1 | `2.0.0+1.20.1` |
| `mc/1.16.5` | 1.16.5 | `2.0.0+1.16.5` |
| `mc/1.16.1` | 1.16.1 | `2.0.0+1.16.1` |

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25.0.1.8-hotspot"  # any JDK 25
.\gradlew.bat build
```

The jar is written to `build/libs/eye2find-2.0.0+<mc>.jar` and copied to `dist/` by `distJar`. Run the tests with `.\gradlew.bat test` (60 tests per branch): pair geometry, multi-ray fit/outlier checks, trajectory fitting and simulated flight, clickable chat components (including Nether copy payloads and precision formatting), the TOML store (20 settings, ranges, invalid-value correction, round-trip, raw-edit reload), and locale key/placeholder integrity.

Dev-client starts were checked for **26.4.1** (53 mods loaded, `Eye2Find ready`), **1.20.1** (60 mods loaded, `Eye2Find ready`), and **1.16.1** (44 mods loaded, a test world entered, and `/eye2find` answered client-side through the mixin — confirming its refmap and Fabric API `fabric` mod id on 0.18). **1.16.5**, **1.21.1**, and **1.21.11** are compile/test verified; earlier 1.21.11 runs verified third-eye refinement, `[Count it]`, Configured editing, and multi-language chat. Live in-game verification for 1.16.5/1.21.1 is still useful.

## Releases and versioning

- **[GitHub Releases](https://github.com/Lui-CEXcup/eye2find/releases)** is the download page. **v2.0.0** is a single release with all six versioned jars (plus notes and SHA-256 hashes); v1.1.2, v1.1.1, v1.1.0, and v1.0.0 remain available.
- **Tags:** `v2.0.0` marks the newest source (`main`); `v2.0.0-mc1.21.11`, `v2.0.0-mc1.21.1`, `v2.0.0-mc1.20.1`, `v2.0.0-mc1.16.5`, and `v2.0.0-mc1.16.1` mark each version branch. `git checkout v2.0.0-mc1.16.1` (or the branch) gives that port's exact source.
- **`main`** is the newest 26.4.1 line. Long-lived `mc/<version>` branches hold the other ports; old v1.x code stays behind its `v1.x` tags.
- **[CHANGELOG.md](CHANGELOG.md)** lists user-visible changes by version.

## Project layout

```text
src/main/java/dev/eye2find/geometry/   Pure geometry: trajectory fitting, pair + multi-ray solvers
src/main/java/dev/eye2find/config/     Self-contained TOML config store (20 settings)
src/main/java/dev/eye2find/chat/       Localized clickable chat components and coordinate formatting
src/client/java/dev/eye2find/client/   Fabric client hooks, search state machine, legacy 1.16.1 command hook
src/client/java/dev/eye2find/integration/configured/   Optional Configured provider (1.21.x branches)
src/main/resources/                    fabric.mod.json, icon, lang files, 1.16.1 mixin config
src/test/java/                         JUnit 5 tests (60)
config/eye2find-client.toml            Default config reference
curseforge/                            Listing copy, changelog, and upload checklist for CurseForge
tools/generate_icon.py                 Reproducible pixel-icon generator
tools/icon_assets/ender_eye.png        Vanilla Eye of Ender texture used by the icon generator
dist/                                  Built 2.0.0 jars for this branch
CHANGELOG.md                           Version history
```

## Limitations

- Only the nearest stronghold in the current dimension is targeted. Eye2Find does not locate a specific stronghold or the End portal room, and eyes' Y coordinate is not recoverable.
- Nether coordinates are Overworld X/Z divided by the configured divisor (8 by default) for portal placement; they are a convenience and are rounded to the display precision.
- A confirmed close throw bypasses only the minimum separation; pairs still need a usable crossing angle.
- More throws do not guarantee a smaller margin, and a `max_eyes_per_search` cap can end a search without reaching the threshold.
- Configured's in-game editor is wired only for 1.21.11 and 1.21.1 in 2.0.0; the TOML file is the editor on the other versions. Framework is not required.
- On 1.16.1 the `/eye2find` commands are handled by a client `LocalPlayer.chat` mixin rather than Fabric's client command API; commands are not sent to servers, and tab-completion is not provided there.
- If a client is heavily lagging or an eye unloads before enough flight is observed, Eye2Find asks you to throw another eye.
- Eye2Find is a client-side convenience mod. It does not alter Eyes of Ender or bypass server rules.

## Icon credit

The mod icon is original pixel-badge artwork built around Minecraft's Eye of Ender item texture (`assets/minecraft/textures/item/ender_eye.png`, Minecraft Java 1.21.11), scaled 3× and included at [`tools/icon_assets/ender_eye.png`](tools/icon_assets/ender_eye.png). Minecraft assets are © Mojang Studios / Microsoft and are not covered by Eye2Find's MIT license. The badge layout, bearings, throw-point gems, border, and outline are original artwork from [`tools/generate_icon.py`](tools/generate_icon.py).

## License

[MIT](LICENSE)
