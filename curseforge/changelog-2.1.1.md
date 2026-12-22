## Eye2Find 2.1.1 - Xaero's Minimap waypoint fix

### Fixed

- **Xaero's Minimap / World Map waypoints now generate in production Fabric instances.**
  Eye2Find now discovers Minecraft's mapping-dependent resource identifier type from
  Xaero's own API signature and matches identifier accessors by return type. Previously the
  adapter looked up named Minecraft classes and methods that are remapped to intermediary
  names at runtime, so Xaero waypoints were silently skipped in 2.1.0.

All other 2.1.0 features are unchanged. Replace your 2.1.0 jar with the 2.1.1 jar for your
Minecraft version (26.4.1, 1.21.11, 1.21.1, 1.20.1, 1.16.5, or 1.16.1).
