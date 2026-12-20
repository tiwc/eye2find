# Eye2Find

**Find a stronghold with two Eyes of Ender.** Eye2Find is a client-side Fabric mod for
Minecraft Java **1.21.11**. It records the launch point and horizontal angle of each eye you
throw, intersects the bearings, and tells you in chat where to dig. An optional third eye —
and further throws while the margin is still wide — tightens the estimate.

Repository: [Lui-CEXcup/eye2find](https://github.com/Lui-CEXcup/eye2find)

![Eye2Find icon](src/main/resources/assets/eye2find/icon.png)

## Download

**Latest release: Eye2Find 1.1.2** — **[Download eye2find-1.1.2.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v1.1.2/eye2find-1.1.2.jar)**

[All releases](https://github.com/Lui-CEXcup/eye2find/releases) ·
[Changelog](CHANGELOG.md) ·
[Install instructions](#install)

| Version | Jar | Notes |
|---|---|---|
| **1.1.2** (latest) | [eye2find-1.1.2.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v1.1.2/eye2find-1.1.2.jar) | Current release. Pixel-art icon using the vanilla Eye of Ender texture; no Framework needed; six languages. |
| 1.1.1 | [eye2find-1.1.1.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v1.1.1/eye2find-1.1.1.jar) | Flat-colour icon refresh; no Framework needed; six languages. |
| 1.1.0 | [eye2find-1.1.0.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v1.1.0/eye2find-1.1.0.jar) | First Framework-free release; six languages. |
| 1.0.0 | [eye2find-1.0.0.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v1.0.0/eye2find-1.0.0.jar) | Original release. **Requires Framework 0.13.6+** for its config system. |

Every version has a GitHub Release and a matching Git tag (`v1.1.2`, `v1.1.1`, `v1.1.0`, `v1.0.0`), so older
jars and source code stay accessible. If you are not sure which file to download, choose
the top row or the **Latest** release on the Releases page.

## What it does

- Automatically records every accepted Eye of Ender **you** throw: X/Z, angle, and whether
  it was forced in with a click-to-confirm.
- Keeps chat short: one line per counted eye, then the estimated X/Z with a `±` margin.
- Makes the estimated coordinates **click to copy** as `X Z` (space-separated).
- Stops any throw that is too close to a registered eye from counting automatically and
  offers a clickable **`[Count it]`** chat action instead.
- After two counted eyes, gives an estimate. If third-eye refinement is on, you can throw a
  third eye to narrow it. If the margin is still above ±3 blocks once three eyes are
  counted, keep throwing — all counted eyes remain in the fit until the margin reaches ±3.
- Ignores other players' eyes, needs no server install, and uses no custom rendering or
  client mixins.
- Has a real TOML config at `config/eye2find-client.toml`, editable in-game by
  **MrCrayfish's Configured** through Eye2Find's custom Configured provider. No Framework
  dependency is needed.
- Localized in-game chat and config labels for English, Brazilian Portuguese, Simplified
  Chinese, Spanish, Russian, and Japanese.

## Requirements

| Component | Version | Notes |
|---|---|---|
| Minecraft: Java Edition | 1.21.11 | |
| Fabric Loader | 0.20.1 or newer | |
| Fabric API | 0.141.7+1.21.11 | |
| [Configured](https://www.curseforge.com/minecraft/mc-mods/configured) | 2.7.4 or newer | **Optional** — only adds the in-game config editor; the mod and TOML file work without it |
| [Mod Menu](https://modrinth.com/mod/modmenu) (or [Catalogue](https://www.curseforge.com/minecraft/mc-mods/catalogue)) | 17.x for 1.21.11 (or latest Catalogue) | **Optional** — only to open Configured's config list; not needed to run Eye2Find |
| Java | 21 or newer | |

**Required:** Minecraft 1.21.11, Fabric Loader, Fabric API, and Java 21+. Everything else in
the table is optional. Catalogue/Mod Menu are not requirements for the mod; they are only
one way to reach Configured's config screen. Configured itself is optional: without it,
edit `config/eye2find-client.toml` by hand.

Configured here means **MrCrayfish's Configured** (the configuration-screen mod). The
unrelated Modrinth project also called "Configured" is a different server-rules mod and is
not used by Eye2Find.

The mod is client-only (`"environment": "client"`). The server does not need Eye2Find or
Configured. Eye2Find manages its own config file and does not require Framework.

## Install

1. Install Fabric Loader for Minecraft 1.21.11.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for 1.21.11 in your `mods` folder.
3. Optional, only for editing settings in-game: put
   [Configured](https://www.curseforge.com/minecraft/mc-mods/configured) 2.7.4+ and
   [Mod Menu](https://modrinth.com/mod/modmenu) (or
   [Catalogue](https://www.curseforge.com/minecraft/mc-mods/catalogue)) in `mods`.
4. Download [eye2find-1.1.2.jar](https://github.com/Lui-CEXcup/eye2find/releases/download/v1.1.2/eye2find-1.1.2.jar)
   and put it in the same `mods` folder.
5. Start the game with the Fabric profile.

## Use

1. **Throw an Eye of Ender** like normal. Wait for the chat confirmation:
   `Eye 1 registered — X ..., Z ..., angle ...°.`
2. **Move at least 16 blocks away from the first throw**, mostly *sideways*. Moving 30–60
   blocks sideways gives a much tighter estimate; walking straight toward the stronghold
   adds little useful geometry.
3. **Throw a second Eye of Ender.** Once it is counted, chat shows the estimate:
   `Stronghold estimate — X ..., Z ... (±N blocks).`
4. **Optional: throw more eyes to tighten it.** See [More throws](#more-throws-and-the-3-block-margin)
   below.
5. **Click the estimated coordinates** in chat to copy them as `X Z`. Hovering shows exactly
   what will be copied, for example `Click to copy: 1584 -112`.

### Example chat

This is from a real 1.21.11 run:

```text
[Eye2Find] Eye 1 registered — X 9, Z 5, angle 86°.
[Eye2Find] Very close to eye #1 (0.0 blocks; minimum 16). [Count it]
[Eye2Find] Eye 2 registered — X 26, Z 28, angle 85°.
[Eye2Find] Stronghold estimate — X 1583, Z -112 (±11 blocks).
[Eye2Find] Eye 3 registered — X 1579, Z -106, angle 37°.
[Eye2Find] Stronghold estimate — X 1584, Z -112 (±1 block).
```

The close throw at the same spot as eye 1 was **not** counted automatically. The player
ignored that offer, threw eye 2 elsewhere, and then threw eye 3 after teleporting near the
estimate. Clicking the old `[Count it]` later produced
`That throw confirmation has expired.` — which is intended: a new throw replaces the
previous offer.

### Too-close throws and `[Count it]`

A throw is **too close** when its launch point is less than
`minimum_throw_separation` blocks (default 16) from **any** already registered eye in the
search.

- A too-close throw is **not counted automatically** and does not get an eye number.
- Chat instead offers a clickable **`[Count it]`** action. Clicking it counts the throw as
  the next eye and allows pairs involving that throw to be closer than the normal minimum
  separation. The usual minimum ray-angle rule still applies.
- Throws at **10 blocks or less** from the nearest eye use the stronger wording
  `Very close to eye #N (...)`; throws between 10 blocks and the minimum use
  `Too close to eye #N (...)`. **Both are clickable.**
- Starting a new throw replaces the previous offer; clicking an older offer says
  `That throw confirmation has expired.`
- A throw that is far enough from every registered eye counts immediately — no confirmation
  is needed.
- This applies to every throw, including third and later refinement throws.

### More throws and the 3-block margin

With third-eye refinement enabled (`enable_third_eye = true`, the default):

- Two counted eyes produce an estimate and the session stays open for an optional third eye.
- A third (and any later) counted eye is added to the same search. **All counted eyes are
  kept**; no old eye is dropped.
- Once **at least three counted eyes** give an error margin of **3 blocks or less**, the
  estimate is shown and the search completes. The next eye you throw starts a new search.
- If the margin is still **above 3 blocks** once three eyes are counted, the search stays
  open. Throw another eye (from a useful spot) to refine it; each further counted eye is
  added and the estimate is recomputed. This continues until the margin reaches 3 blocks or
  less, or you run `/eye2find reset`.
- The chat value is the error margin rounded up to a whole block. A displayed
  `±3 blocks` means the session completes; `±4 blocks` or higher means more throws are
  allowed.
- If no third eye is ever thrown after a two-eye estimate, the session remains open until
  the idle reset (5 minutes by default) or `/eye2find reset`.

With `enable_third_eye = false`:

- Only two accepted eyes are used. After the second accepted eye is processed — whether it
  produced an estimate or a short error message — the search clears and the next throw
  starts fresh. Close-throw confirmation still works for the second eye.

### Where to dig

- **X/Z** is the point the eyes aim at: Minecraft's stronghold *locate position* for the
  stronghold's chunk, which is the anchor of the stronghold complex. It is normally close
  to the middle of the complex, but it is **not guaranteed to be the portal room**. Dig
  down near that X/Z, then explore the stone-brick corridors; the portal room can be some
  distance away inside the complex.
- **Y is not revealed by Eyes of Ender.** Their vertical motion is deliberately misleading
  in vanilla, so Eye2Find ignores it. Strongholds generate underground with their upper
  parts below sea level; mine down near the reported X/Z and search for stone bricks.
- **Accuracy** is an estimate of the triangulation uncertainty, not a guarantee that the
  portal room is exactly at the rounded X/Z. It accounts for the measured scatter in each
  flight, the throw positions, and the crossing geometry. Wider separation (30+ blocks,
  mostly sideways) and another useful angle give a tighter result. Because the estimate is
  rounded to whole blocks, mine a small area around it rather than one exact column.
- All counted throws must be aimed at the **same** stronghold. That is almost always true
  for nearby throws; if one throw is on the boundary between two strongholds, the eyes can
  disagree and the estimate will be wrong. If the estimate looks implausible, run
  `/eye2find reset` and throw fresh eyes from a different spot.

### Tips

- Angles are compass bearings: **0° = north, 90° = east, 180° = south, 270° = west**.
- Wait for the `Eye N registered` message (or the `[Count it]` warning) before moving far.
  Eye2Find follows each eye for `capture_ticks` ticks (28 = about 1.4 seconds by default)
  before fitting its bearing.
- Throwing the next eye before the previous one has finished is fine; each is tracked
  independently.
- The minimum separation is horizontal. Moving only vertically does not help.
- A throw closer than the minimum can be forced with `[Count it]`, but a very close pair
  usually has a wide margin. The session will keep allowing more throws if the margin is
  above 3.
- If the chat says the bearings are too close to parallel, move sideways (perpendicular to
  the direction the eyes are flying), not toward or away from the stronghold.
- Eye2Find only tracks the local player's own throws. Eyes thrown by other players are
  ignored.

## Configuration

Eye2Find owns and manages its client config directly — no Framework or other config
library is required. It creates and reads:

```text
<game directory>/config/eye2find-client.toml
```

On a standard Fabric client that is `.minecraft/config/eye2find-client.toml`. The file is
created automatically on first launch; the repository copy at
[`config/eye2find-client.toml`](config/eye2find-client.toml) is the default reference.

With **Configured 2.7.4+** plus **Mod Menu** or **Catalogue** installed, Eye2Find appears
in Configured's mod list. Eye2Find registers its own `IModConfigProvider` in
`fabric.mod.json` (`custom.configured.providers`), so Configured reads these settings
directly from Eye2Find's TOML config without needing Framework. Neither Configured nor
Mod Menu/Catalogue is required to run Eye2Find.

Its sections and settings are labelled with the translations in
[`en_us.json`](src/main/resources/assets/eye2find/lang/en_us.json), and the raw TOML comments
explain each option and its valid range. Configured's Save writes the TOML file and updates
the running session immediately. Raw file edits are picked up on the next throw, so no
restart is needed either way.

| Section | Key | Default | Valid range | What it does |
|---|---|---:|---|---|
| `general` | `enable_third_eye` | `true` | boolean | Allow an optional third eye and further throws while the margin is above 3 blocks. If false, the search completes after two accepted eyes. |
| `general` | `idle_reset_seconds` | `300` | 0–3600 | Start a new search after this many seconds without a throw. `0` disables the idle reset. |
| `solver` | `minimum_throw_separation` | `16` | 4–64 | Minimum horizontal distance in blocks between a new throw and every registered eye. Closer throws need the clickable `[Count it]` confirmation. |
| `solver` | `minimum_ray_angle_degrees` | `0.35` | 0.05–10.0 | Minimum acute angle between two bearings for a two-eye estimate. |
| `capture` | `capture_ticks` | `28` | 12–60 | Ticks to follow an eye before fitting its bearing. Higher is more precise but delays chat. |

Two policy constants are intentionally fixed rather than configurable:

- **10 blocks** — at or below this distance, a too-close warning uses the stronger
  "Very close" wording. Every too-close throw remains clickable regardless.
- **3 blocks** — once three or more accepted eyes give an error margin at or below this
  value, the search completes.

## Translations

Chat messages, command help/status, and Configured labels/tooltips are localized. The
language files live in
[`src/main/resources/assets/eye2find/lang`](src/main/resources/assets/eye2find/lang):

| Language | Locale file |
|---|---|
| English (base) | `en_us.json` |
| Português (Brasil) | `pt_br.json` |
| 简体中文 (Simplified Chinese) | `zh_cn.json` |
| Español (España) | `es_es.json` |
| Русский | `ru_ru.json` |
| 日本語 | `ja_jp.json` |

Select the language in Minecraft's language menu. Missing strings fall back to English.
The README itself is English-only. A JUnit test compares every locale's key set and
placeholders against `en_us.json`, so a dropped or mistyped placeholder fails the build.

## Commands

Client-side commands (alias `/e2f`):

| Command | What it does |
|---|---|
| `/eye2find` or `/eye2find help` | Show the usage summary. |
| `/eye2find status` | Show counted eyes, angles, the current estimate (click-to-copy), and any eyes in flight or awaiting confirmation. |
| `/eye2find reset` | Clear the current search and start over with the next throw. |
| `/eye2find confirm <token>` | Internal handler for the clickable `[Count it]` link; you do not need to type it. |

The search resets automatically on a dimension change or world leave, after the configured
idle period, and when a third-or-later estimate reaches a margin of ±3 or less. A two-eye
estimate does not reset by itself while third-eye refinement is enabled; use
`/eye2find reset` if you want to start a new search before throwing again.

## How it works

Eye2Find uses only client-visible information from Fabric API events:

1. **Catch the local use.** Fabric's `UseItemCallback` tells us when *you* use an Eye of
   Ender. We save the launch position as a pending throw. The callback returns `PASS`, so
   vanilla behaviour is unchanged.
2. **Match the eye entity.** When the corresponding `EyeOfEnder` appears in the client
   level (`ClientEntityEvents.ENTITY_LOAD`), it is matched to the nearest pending local
   throw within 6 blocks. Other players' eyes never have a pending local throw, so they are
   ignored.
3. **Measure the bearing from the flight path.** In 1.21.11, `EyeOfEnder.signalTo` aims at
   the stronghold — or, if it is farther than 12 blocks away, at an interim point exactly
   12 blocks along the same X/Z line and 8 blocks higher. Its horizontal path is therefore
   a straight ray from the launch point to the stronghold's locate position. Eye2Find
   samples the eye's X/Z position each tick for `capture_ticks` ticks, keeps only points
   that set a new maximum distance along the outbound leg, and fits a bearing to them with
   distance-squared weighting. Farther points dominate because their angle is less affected
   by packet rounding. Points after the eye turns back near its hover point are discarded.
4. **Check separation and accept or ask.** If the new launch point is below the configured
   minimum separation from any registered eye, the throw is not counted; a clickable
   `[Count it]` action is stored with a one-use token. Otherwise the throw is accepted.
   Clicking a valid token accepts the stored ray with the minimum separation bypassed for
   pairs containing it; the click command runs through Fabric's client-command path and
   stale tokens are rejected by generation.
5. **Intersect the rays.** Every pair is solved in the X/Z plane. A pair needs enough
   separation (or a confirmed throw), a usable crossing angle, and an intersection ahead of
   both throws. With three or more accepted eyes, an additional weighted least-squares fit
   uses all of them: each bearing is weighted by the inverse variance of its perpendicular
   offset at the target (roughly `distance * angular_sigma`), with Gauss-Newton style
   reweighting by each launch point's distance. Rays that miss the common point by more than
   measurement noise allows are treated as inconsistent and the joint fit is skipped.
6. **Estimate the error.** For a pair, the crossing geometry propagates each flight's
   angular uncertainty; for three or more rays, the solver inverts the weighted normal
   matrix. Both use `sqrt(2 * trace(covariance))`, so their margins are directly comparable.
   Every usable candidate (each pair and the joint fit) is evaluated and the smallest margin
   wins. The chat value is rounded up to a whole block.
7. **Drive the session.** Accepted eyes are kept. Once three or more are counted and the
   winning margin is at or below 3 blocks, the estimate is announced and the search clears.
   Above 3 blocks, the next accepted eye is added to the same search and the estimate is
   recomputed.

The geometry is in plain Java under
[`src/main/java/dev/eye2find/geometry`](src/main/java/dev/eye2find/geometry); the client
event/state code is under
[`src/client/java/dev/eye2find/client`](src/client/java/dev/eye2find/client). The
self-contained TOML config is at
[`src/main/java/dev/eye2find/config/Eye2FindConfig.java`](src/main/java/dev/eye2find/config/Eye2FindConfig.java),
and the optional Configured provider is at
[`src/client/java/dev/eye2find/integration/configured/Eye2FindConfiguredProvider.java`](src/client/java/dev/eye2find/integration/configured/Eye2FindConfiguredProvider.java).

### Tuning

The pair solver's default thresholds live in
[`StrongholdSolver.java`](src/main/java/dev/eye2find/geometry/StrongholdSolver.java):

- `MIN_SEPARATION_BLOCKS = 16.0` (the config can override this per call)
- `MIN_RAY_ANGLE_DEGREES = 0.35` (the config can override this per call)

The multi-ray fit and its consistency checks live in
[`MultiRaySolver.java`](src/main/java/dev/eye2find/geometry/MultiRaySolver.java).
The capture window, confirmation wording threshold, and 3-block completion threshold are
at the top of
[`StrongholdSession.java`](src/client/java/dev/eye2find/client/StrongholdSession.java).

## Build from source

The project targets Java 21 bytecode and Minecraft 1.21.11 with Fabric Loom 1.20.2.
Loom 1.20.2 itself needs **JDK 25** to run Gradle; the built mod runs on Java 21+.

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25.0.1.8-hotspot"  # any JDK 25
.\gradlew.bat build
```

The first build downloads Configured 2.7.4 (compile-only plus dev runtime) from CurseMaven.
It is optional for players and is not declared as a required dependency. Framework is not
used.

The remapped mod jar is written to `build/libs/eye2find-1.1.2.jar` and copied to
`dist/eye2find-1.1.2.jar` by the `distJar` task. Run the pure-Java test suite with:

```powershell
.\gradlew.bat test
```

The 56 tests cover pair geometry and custom thresholds, the three-eye weighted fit and its
outlier checks, weighted trajectory fitting (including the eye's turn-around), an
end-to-end simulation of 1.21.11's horizontal eye steering and position quantization, the
clickable chat components (copy payload/format, hover text, and tokenized command), the
TOML config store (defaults, ranges, invalid-value correction, round-trip save, and raw
edit reload), and translation completeness/plurals across all six shipped languages.

In-game checks completed in 1.21.11 dev clients: automatic config generation, Configured
discovering the config screen (the Framework-based build) and loading Eye2Find's custom
provider (the Framework-free build), the tokenized confirmation/expiry path, third-eye
refinement, and the completion path at a ±1 block third-eye estimate. Earlier live runs
also verified a Configured edit being saved and reloaded.

### Manual checks still worth doing after the custom-provider change

1. **Standalone:** launch with only Fabric API + Eye2Find. The game should start and
   `config/eye2find-client.toml` should appear; no Framework/Configured is needed.
2. **Optional editor:** add Configured + Mod Menu or Catalogue (still no Framework), open
   Configured's list, then Eye2Find. Check the three sections, their labels/tooltips, edit
   a value, Save, and confirm the TOML file changes and no exception is logged.
3. **Localization:** switch Minecraft's language to each of `pt_br`, `zh_cn`, `es_es`,
   `ru_ru`, and `ja_jp`; check the Configured screen labels and `/eye2find help`/`status`
   in chat.

## Releases and versioning

- **[GitHub Releases](https://github.com/Lui-CEXcup/eye2find/releases)** is the download
  page. Each release has a versioned jar attached and a short note explaining requirements
  and changes.
- **Git tags** (`v1.1.2`, `v1.1.1`, `v1.1.0`, `v1.0.0`) mark the exact released source. Select a tag on GitHub
  (or run `git checkout v1.0.0`) to see the old version; old jars stay attached to their
  releases even when the file is removed from `main`.
- **`main`** is the current development line. The [dist](dist) folder in the repository
  mirrors the newest jar; older jars live on their release pages.
- **[CHANGELOG.md](CHANGELOG.md)** lists user-visible changes by version. Release notes are
  written from the same entries.

No long-lived release branches are needed: tags are immutable pointers to released commits,
and release assets are independent of `main`.

## Project layout

```text
src/main/java/dev/eye2find/geometry/   Pure geometry: trajectory fitting, pair + multi-ray solvers
src/main/java/dev/eye2find/config/     Self-contained TOML config store
src/client/java/dev/eye2find/client/   Fabric client hooks and search state machine
src/client/java/dev/eye2find/integration/configured/   Optional Configured provider
src/main/resources/                    fabric.mod.json, icon, lang labels
src/test/java/                         JUnit 5 tests
config/eye2find-client.toml            Default config reference
tools/generate_icon.py                 Reproducible icon generator
tools/icon_assets/ender_eye.png        Vanilla Eye of Ender texture used by the icon generator
dist/eye2find-1.1.2.jar                Ready-to-install mod
CHANGELOG.md                           Version history shown on release pages
```

## Limitations

- Only the nearest stronghold in the current dimension is targeted (that is what Eyes of
  Ender aim at). Eye2Find does not search for a specific stronghold or the End portal room.
- The eyes' Y coordinate is not recoverable, so no dig depth is reported.
- A confirmed close throw bypasses only the minimum separation. Its pairs still need a
  usable crossing angle; if the bearings are nearly parallel, no estimate is produced until
  another eye adds a different angle.
- More throws do not guarantee a smaller margin. They are kept until the search completes
  or is reset; `/eye2find reset` starts over.
- Configured is optional and only adds the in-game editor; the TOML file and the mod work
  without it. Framework is not required.
- If the client is heavily lagging or the eye unloads before enough flight is observed, the
  mod asks you to throw another eye.
- Eye2Find is a client-side convenience mod. It does not alter how Eyes of Ender work or
  bypass server rules.

## Icon credit

The mod icon is original pixel-badge artwork built around Minecraft's Eye of Ender
item texture (`assets/minecraft/textures/item/ender_eye.png`, Minecraft Java 1.21.11),
scaled 3x and included beside the generator at
[`tools/icon_assets/ender_eye.png`](tools/icon_assets/ender_eye.png). Minecraft assets
are © Mojang Studios / Microsoft and are not covered by Eye2Find's MIT license. The rest
of the badge (layout, bearings, throw-point gems, border, and outline) is original artwork
authored in [`tools/generate_icon.py`](tools/generate_icon.py).

## License

[MIT](LICENSE)
