package dev.eye2find.waypoint;

/**
 * One optional map-mod waypoint backend. Implementations must only create, update, or
 * remove waypoints owned by Eye2Find (mod id {@code eye2find}) and must never touch
 * player-created or other mods' waypoints.
 */
public interface WaypointSink {
	String id();

	String displayName();

	/**
	 * Creates or updates Eye2Find's own waypoint for the supplied target.
	 *
	 * @return true when the backend handled the update, false when its mod/API is absent or
	 *         the target cannot be placed in the current map context
	 */
	boolean publish(WaypointTarget target);
}
