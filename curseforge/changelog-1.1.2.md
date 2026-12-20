## Eye2Find 1.1.2 — pixel icon with vanilla Eye of Ender

A small visual release. No gameplay, config, or compatibility changes.

### Changed
- New pixel-art mod icon built around Minecraft's actual 16×16 Eye of Ender item texture, scaled 3× inside a hand-built flat 64px pixel badge. The badge adds amber/aqua triangulation bearings, throw-point gems, a 1px dark sprite outline, and a flat two-tone background — no gradients, glows, blurs, or sparkles.
- `tools/generate_icon.py` now reproducibly builds the icon from `tools/icon_assets/ender_eye.png`; README adds an icon credit note.

### Requirements
- **Required:** Minecraft 1.21.11, Fabric Loader 0.20.1+, Fabric API 0.141.7+1.21.11, Java 21+.
- **Optional:** Configured 2.7.4+ with Mod Menu or Catalogue for the in-game config editor. The mod and `config/eye2find-client.toml` work without them.
- Framework is **not** needed.

### Upgrade
Replace the old jar with `eye2find-1.1.2.jar`. Existing config files and translations work unchanged.

**SHA-256:** `DFF1E630E2F806022B190E6484369BB6A52F14D33A6B9FF59A1E071066F4CBC5`
**Changelog:** https://github.com/Lui-CEXcup/eye2find/blob/main/CHANGELOG.md
