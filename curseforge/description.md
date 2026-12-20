# Eye2Find

**Find a stronghold with two Eyes of Ender.** Eye2Find is a client-side Fabric mod for Minecraft Java **1.21.11**. Throw Eyes of Ender from different spots; Eye2Find measures the launch points and bearings, intersects them, and tells you where to dig in chat.

## What it does

- Records the X/Z launch point and horizontal angle of every accepted Eye of Ender **you** throw.
- Keeps chat short: one line per counted eye, then a stronghold estimate with a ± error margin.
- Makes the estimated coordinates **click to copy** as `X Z`.
- Stops throws that are too close to a registered eye from counting automatically and offers a clickable **[Count it]** action in chat instead.
- After two counted eyes, shows an estimate. An optional third eye — and further eyes while the margin is still wide — tightens it. All counted eyes stay in the estimate until the margin is ±3 blocks or less.
- Ignores other players' eyes and needs no server installation. It uses no custom rendering or client mixins.

## How to use

1. Throw an Eye of Ender like normal and wait for `Eye 1 registered — X ..., Z ..., angle ...°.`
2. Move away — mostly sideways — and throw a second eye. Moving 30–60 blocks sideways gives a much tighter estimate. With the default settings the next throw must be at least **16 blocks** from every registered eye.
3. Once two eyes are counted, chat shows `Stronghold estimate — X ..., Z ... (±N blocks).` Click the coordinates to copy them as `X Z`.
4. Optional: throw a third eye to narrow the estimate. If the margin is still above ±3 blocks, keep throwing; counted eyes are kept. `/eye2find reset` starts a new search.

Example:

```
[Eye2Find] Eye 1 registered — X 9, Z 5, angle 86°.
[Eye2Find] Eye 2 registered — X 26, Z 28, angle 85°.
[Eye2Find] Stronghold estimate — X 1583, Z -112 (±11 blocks).
```

More throws can narrow that to ±1 block. A thrown eye that lands below the minimum separation is never counted silently: chat shows a clickable **[Count it]** button, and the beam still has to add a usable crossing angle. Clicking a stale confirmation safely reports that it expired.

## Commands

Client-side commands (alias `/e2f`):

| Command | What it does |
|---|---|
| `/eye2find` or `/eye2find help` | Show the usage summary. |
| `/eye2find status` | Show counted eyes, angles, the current estimate, and eyes in flight or awaiting confirmation. |
| `/eye2find reset` | Clear the current search and start over. |

## Requirements

**Required**

- Minecraft: Java Edition **1.21.11**
- Fabric Loader **0.20.1+**
- Fabric API **0.141.7+1.21.11**
- Java **21+**

**Optional**

- [Configured](https://www.curseforge.com/minecraft/mc-mods/configured) 2.7.4+ — only adds an in-game settings editor. Eye2Find runs and saves its config without it.
- Mod Menu or Catalogue — only needed to open Configured's mod list.

**Framework is not required** in Eye2Find 1.1.x. (Version 1.1.0 and newer use Eye2Find's own TOML config and a Configured custom provider. The original 1.0.0 release on GitHub required Framework.)

## Configuration

Eye2Find creates `config/eye2find-client.toml` on first launch. Edit it with any text editor, or use Configured if installed. Values are read on the next throw; no game restart is needed.

| Section | Key | Default | Range | What it does |
|---|---|---|---|---|
| `general` | `enable_third_eye` | `true` | boolean | Allow an optional third eye and further throws while the margin is above 3 blocks. |
| `general` | `idle_reset_seconds` | `300` | 0–3600 | Start a new search after this many seconds without a throw; 0 disables it. |
| `solver` | `minimum_throw_separation` | `16` | 4–64 | Minimum horizontal distance in blocks between a new throw and every registered eye. |
| `solver` | `minimum_ray_angle_degrees` | `0.35` | 0.05–10.0 | Minimum acute angle between two bearings for a two-eye estimate. |
| `capture` | `capture_ticks` | `28` | 12–60 | Ticks to follow an eye before fitting its bearing. |

The TOML comments explain each option and its valid range; invalid or missing values are corrected on load.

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

- Only the nearest stronghold in the current dimension is targeted, which is what Eyes of Ender aim at. Eye2Find does not locate a specific stronghold or the End portal room, and the eyes' Y coordinate is not recoverable.
- A confirmed close throw bypasses only the minimum separation. Its pairs still need a usable crossing angle; nearly parallel bearings need another eye with a different angle.
- More throws do not guarantee a smaller margin. All accepted eyes are kept until the search completes or is reset.
- Eye2Find is a client-side convenience mod. It does not change how Eyes of Ender work or bypass server rules.

## Links

- [Source code and issue tracker on GitHub](https://github.com/Lui-CEXcup/eye2find)
- [Release changelog](https://github.com/Lui-CEXcup/eye2find/blob/main/CHANGELOG.md)
- License: [MIT](https://github.com/Lui-CEXcup/eye2find/blob/main/LICENSE)

If Eye2Find helps you find a stronghold, a comment with your result is welcome!
