## Eye2Find 2.1.2 - Xaero's Minimap dimension fix

### Fixed

- **Xaero's Minimap / World Map waypoints now publish reliably in production Fabric
  instances.** Eye2Find 2.1.1 found Minecraft's identifier type from Xaero's API, but when
  checking the displayed dimension it used only the first identifier returned by the
  dimension key. A `ResourceKey` exposes both its registry (`minecraft:dimension`) and its
  location (`minecraft:overworld`), and reflection order is not fixed, so the dimension
  check could reject waypoint updates silently. Eye2Find now compares the target dimension
  against every identifier exposed by the key.

Verified in a live 1.21.11 Fabric instance with Xaero's Minimap 26.6.2 and World Map
1.47.2: automatic estimates and `/eye2find waypoint` both create the per-stronghold
waypoint under the `eye2find:stronghold` origin.

All other 2.1.1 features are unchanged. Replace your 2.1.1 jar with the 2.1.2 jar for your
Minecraft version (26.4.1, 1.21.11, 1.21.1, 1.20.1, 1.16.5, or 1.16.1).
