# Eye2Find

**Find a stronghold with two Eyes of Ender.** Eye2Find is a client-side Fabric mod for Minecraft Java **1.16.1, 1.16.5, 1.20.1, 1.21.1, 1.21.11, and 26.4.1**. Throw Eyes of Ender from different spots; Eye2Find measures the launch points and bearings, intersects them, and tells you where to dig in chat — with Nether portal coordinates included, optional native map waypoints, and outlier-tolerant multi-ray consensus.

## What it does

- Records the X/Z launch point and horizontal angle of every accepted Eye of Ender **you** throw.
- Keeps chat short: one line per counted eye, then a stronghold estimate with a ± error margin.
- Shows **Nether portal coordinates** alongside each estimate (Overworld X/Z ÷ 8 by default).
- Makes the Overworld and Nether coordinate pairs **click to copy separately** as `X Z`.
- Stops throws that are too close to a registered eye from counting automatically and offers a clickable **[Count it]** action in chat instead.
- After two counted eyes, shows an estimate. An optional third eye — and further eyes while the margin is still wide — tightens it. All counted eyes stay in the estimate until the margin reaches the configured threshold (default ±3 blocks).
- With three or more eyes, the **robust multi-ray solver** prefers the largest agreeing consensus, so one eye aimed at a different stronghold is ignored instead of pulling the estimate off. If no consensus exists, the lowest-margin pair is still used.
- `/eye2find undo` removes the most recently counted eye and can restore a search that just completed.
- **Optional native waypoints:** if JourneyMap or Xaero's Minimap is installed, Eye2Find publishes its own stronghold marker through that mod's own waypoint system. Player-created and other mods' waypoints are never touched. Automatic updates are controlled by `create_waypoints` (default `true`); `/eye2find waypoint` updates manually. Xaero's World Map displays the marker when Xaero's Minimap is also installed.
- **21 configurable options** in four sections: general behaviour, solver thresholds, flight capture, and display/waypoints.
- Ignores other players' eyes and needs no server installation. It uses no custom rendering or server-side code.

## How to use

1. Throw an Eye of Ender like normal and wait for `Eye 1 registered — X ..., Z ..., angle ...°.`
2. Move away — mostly sideways — and throw a second eye. Moving 30–60 blocks sideways gives a much tighter estimate. With the default settings the next throw must be at least **16 blocks** from every registered eye.
3. Once two eyes are counted, chat shows `Stronghold estimate — X ..., Z ... (±N blocks) · Nether X ..., Z ....` Click either coordinate pair to copy it as `X Z`.
4. Optional: throw a third eye to narrow the estimate. If the margin is still above the threshold (default ±3 blocks), keep throwing; counted eyes are kept. `/eye2find reset` starts a new search, `/eye2find undo` removes the last counted eye, and `/eye2find waypoint` updates Eye2Find's map marker.

Example:

```
[Eye2Find] Eye 1 registered — X 9, Z 5, angle 86°.
[Eye2Find] Eye 2 registered — X 26, Z 28, angle 85°.
[Eye2Find] Stronghold estimate — X 1583, Z -112 (±11 blocks) · Nether X 198, Z -14.
```

More throws can narrow that to ±1 block. A thrown eye that lands below the minimum separation is never counted silently: chat shows a clickable **[Count it]** button, and the beam still has to add a usable crossing angle. Clicking a stale confirmation safely reports that it expired.

## Commands

Client-side commands (alias `/e2f`):

| Command | What it does |
|---|---|
| `/eye2find` or `/eye2find help` | Show the usage summary. |
| `/eye2find status` | Show counted eyes, angles, the current estimate, and eyes in flight or awaiting confirmation. |
| `/eye2find reset` | Clear the current search and start over. |
| `/eye2find undo` | Remove the most recently counted eye; restores a just-completed search if needed. |
| `/eye2find waypoint` | Create or update Eye2Find's own stronghold marker in JourneyMap or Xaero's Minimap. |

## Requirements

**Required:** Fabric Loader **0.20.1**, the matching Fabric API build, and the Java version for your Minecraft version. Pick the **Files** entry that matches your game version.

| Minecraft | Fabric API | Java |
|---|---|---|
| 26.4.1 (newest) | `0.170.0+26.4.1` | 25+ |
| 1.21.11 | `0.141.7+1.21.11` | 21+ |
| 1.21.1 | `0.116.19+1.21.1` | 21+ |
| 1.20.1 | `0.92.13+1.20.1` | 17+ |
| 1.16.5 | `0.42.0+1.16` | 8+ |
| 1.16.1 | `0.18.0+build.387-1.16.1` | 8+ |

The two classic speedrunning versions (**1.16.1** and **1.16.5**) are included, along with the current **1.21.1** leaderboard version, **1.21.11**, **1.20.1**, and the newest **26.4.1**. The unreleased 26.4.1 changes on `main` (undo, robust multi-ray consensus, optional map waypoints, `create_waypoints`, and 21 settings) are not yet ported to the older-version branches; tagged 2.0.0 jars for other versions retain the 2.0.0 feature set.

**Optional map waypoints:** [JourneyMap](https://www.curseforge.com/minecraft/mc-mods/journeymap) (26.4.1 build) or [Xaero's Minimap](https://www.curseforge.com/minecraft/mc-mods/xaeros-minimap) enables Eye2Find's own waypoint marker. Both are soft optional dependencies; Eye2Find works without them. Xaero's World Map alone cannot hold third-party waypoints; it shows Eye2Find's marker when Xaero's Minimap is also installed.

**Optional config editor:** [Configured](https://www.curseforge.com/minecraft/mc-mods/configured) plus Mod Menu or Catalogue adds an in-game settings editor on **1.21.11** (Configured 2.7.4+) and **1.21.1** (Configured 2.6.3+). Configured is not required; on 26.4.1 and the other versions edit `config/eye2find-client.toml` directly. **Framework is not required** for any 2.0.0 build.

## Configuration

Eye2Find creates `config/eye2find-client.toml` on first launch. Edit it with any text editor, or use Configured on the supported 1.21.x builds. Values are read on the next throw; no game restart is needed. Existing configs are upgraded with new defaults automatically. Invalid, missing, or conflicting values are corrected on load (for example `minimum_flight_points` and `early_return_ticks` are clamped to `capture_ticks`, and `very_close_warning_blocks` is kept below `minimum_throw_separation`).

**21 options across four sections:**

- **`general`:** `enable_third_eye=true`, `idle_reset_seconds=300` (0–3600), `reset_on_dimension_change=true`, `confirm_close_throws=true`, `max_eyes_per_search=0` (0–32; 0 = unlimited).
- **`solver`:** `minimum_throw_separation=16` (4–64), `minimum_ray_angle_degrees=0.35` (0.05–10.0), `refinement_error_threshold_blocks=3.0` (0.5–32.0), `use_multi_ray_solver=true`, `multi_ray_min_eyes=3` (3–8), `minimum_usable_flight_blocks=0.5` (0.1–10.0), `very_close_warning_blocks=10.0` (0.0–64.0).
- **`capture`:** `capture_ticks=28` (8–80), `minimum_flight_points=2` (2–8), `early_return_ticks=6` (2–40), `match_radius_blocks=6.0` (1.0–16.0).
- **`display`:** `show_nether_coordinates=true`, `nether_coordinate_divisor=8.0` (1.0–64.0), `coordinate_precision=0` (0–2), `click_to_copy=true`, `create_waypoints=true`.

The generated TOML comments explain every option and its valid range.

## Languages

In-game chat, command help/status, `[Count it]` labels, and Configured labels/tooltips are localized for:

- English (`en_us`)
- Português (Brasil) (`pt_br`)
- 简体中文 (`zh_cn`)
- Español (`es_es`)
- Русский (`ru_ru`)
- 日本語 (`ja_jp`)

Pick your language in Minecraft's language menu; missing strings fall back to English.

## Notes and limitations

- Eye2Find uses only the observed launch points and bearings of your accepted throws. It does not assume vanilla stronghold placement or ring behaviour, so it still works when a server or another mod changes stronghold locations; it does not look up structures.
- The eyes' Y coordinate is not recoverable, so map waypoints use your current Y with the estimated X/Z in the throws' dimension. Eye2Find does not locate the End portal room.
- The robust multi-ray solver needs at least three agreeing bearings (and `multi_ray_min_eyes`, default 3). With only two or three throws and no consensus, the lowest-margin pair fallback can still be affected by one bad bearing.
- Nether coordinates are Overworld X/Z divided by the configured divisor (8 by default) for portal placement; they are a convenience and are rounded for display.
- A confirmed close throw bypasses only the minimum separation. Its pairs still need a usable crossing angle; nearly parallel bearings need another eye with a different angle.
- More throws do not guarantee a smaller margin. All accepted eyes are kept until the search completes, `max_eyes_per_search` is reached, or it is reset. A throw whose eye entity never appears times out after 60 ticks with a chat reminder.
- Waypoints are optional. Eye2Find only creates, updates, or removes its own entries; it never edits or deletes player-created or other-mod waypoints. Xaero's World Map shows Eye2Find's marker only when Xaero's Minimap is also installed.
- The in-game Configured editor is wired only on 1.21.11 and 1.21.1 in 2.0.0; on 26.4.1 and other versions edit the TOML config. On 1.16.1, client commands are handled by a small `LocalPlayer.chat` mixin because Fabric API 0.18 predates client commands.
- Eye2Find is a client-side convenience mod. It does not change how Eyes of Ender work or bypass server rules.

## Links

- [Source code and issue tracker on GitHub](https://github.com/tiwc/eye2find)
- [Release changelog](https://github.com/tiwc/eye2find/blob/main/CHANGELOG.md)
- License: [MIT](https://github.com/tiwc/eye2find/blob/main/LICENSE)

If Eye2Find helps you find a stronghold, a comment with your result is welcome!
