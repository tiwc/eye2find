# Eye2Find 1.1.2 — CurseForge update checklist

Prepared from the v1.1.2 GitHub release. The Eye2Find project already exists on
CurseForge and file 1.1.1 was submitted for review; use the values below to update the
project logo and upload the 1.1.2 file. General, Description, and License fields stay the
same.

## General tab

| Field | Value |
|---|---|
| Project name | `Eye2Find` |
| Logo | `src/main/resources/assets/eye2find/icon.png` (128×128 pixel badge using the vanilla Eye of Ender texture — replace the project logo with this file) |
| Summary | `Find strongholds by triangulating Eye of Ender throws; click-to-copy coordinates in chat.` |
| Class | `Mods` |
| Main category | `Utility & QoL` (preferred); `Miscellaneous` is the safe fallback if it is unavailable |
| Additional categories | `Map and Information` |
| Allow Comments | Checked (recommended; can be changed later) |
| Unlisted project | Unchecked (we want it listed publicly) |
| Social Links | Optional: GitHub — `https://github.com/Lui-CEXcup/eye2find` |

`curseforge/summary.txt` has the exact summary line. `/eye2find` commands and paths
(`config/eye2find-client.toml`) are literal; keep them unchanged in any localized text.
The description must be in English (CurseForge rule), which is what `description.md` is.

## Description tab

Paste the contents of [`description.md`](description.md). It is written in Markdown; switch
the editor to source (`</>`) if pasting Markdown, then preview. The tab is not saved until
you press **Next**.

## License tab

- Choose **MIT License** if it appears in the standard license list.
- If only a custom license field is offered, use name `MIT` and point to
  `https://github.com/Lui-CEXcup/eye2find/blob/main/LICENSE`.
- The project's `LICENSE` file is already MIT.

## 1.1.2 file upload

Open the existing Eye2Find project, then **Files → Upload File**.

| File field | Value |
|---|---|
| File | `dist/eye2find-1.1.2.jar` (74,838 bytes) |
| Display name | `Eye2Find 1.1.2` |
| Release type | `Release` |
| Minecraft version | `1.21.11` (select only 1.21.11) |
| Mod loader | `Fabric` |
| Environment | `Client` only (Eye2Find is client-side; it is not needed on servers) |
| Changelog | `curseforge/changelog-1.1.2.md` |

SHA-256 of the jar:
`DFF1E630E2F806022B190E6484369BB6A52F14D33A6B9FF59A1E071066F4CBC5`

### Dependencies / relations

Add these under the file's relations after upload, or while uploading if asked:

- **Fabric API** — Required dependency (CurseForge slug: `fabric-api`)
- **Configured** — Optional dependency (slug: `configured`)
- **Mod Menu** or **Catalogue** — Optional dependency (only helpful for reaching Configured's config list)

Do **not** add Framework as a dependency for 1.1.x. It was only required by the original
1.0.0 build and is not part of the current release. If CurseForge offers "Embedded
Library" relations, Fabric API remains a separate dependency, not embedded.

### Project settings to verify after creation

- Mod loader: **Fabric**
- Game version: **1.21.11**
- Environment: **Client**
- License: **MIT**
- Categories: **Utility & QoL** (main), **Map and Information**
- Project summary matches the one above (English, one line)

## Optional gallery

The project can be published without gallery images. If adding screenshots later, use real
in-game chat showing a registration line, a stronghold estimate, and the clickable
`[Count it]` prompt; avoid debug overlays or third-party branding. A short gallery is nice
for players but is not needed for the file upload.

## After submission

- New projects/files, and logo changes, may be reviewed by CurseForge moderation before
  they appear publicly.
- Keep the GitHub Release for v1.1.2 as the changelog/source link.
- For later updates, upload a new file to the same CurseForge project; do not create a new
  project. GitHub keeps the complete version history and old jars.
