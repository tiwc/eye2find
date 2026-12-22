package dev.eye2find.waypoint;

/**
 * Shared matching rules used by map-mod backends to decide whether an existing Eye2Find
 * waypoint belongs to the same stronghold as a new target. Only Eye2Find-owned waypoints
 * are ever passed to this helper.
 */
public final class WaypointMatcher {
	private WaypointMatcher() {
	}

	/**
	 * A waypoint matches when it carries the same stable Eye2Find id, or when it is in the
	 * same dimension and within the target's merge radius. The proximity fallback lets a
	 * refined estimate update a waypoint created by an older session or an older Eye2Find
	 * version that did not store ids yet.
	 */
	public static boolean matches(String existingId, String existingDimensionId, double existingX, double existingZ,
			WaypointTarget target) {
		if (target == null) {
			return false;
		}
		if (existingId != null && !existingId.trim().isEmpty() && existingId.equals(target.id())) {
			return true;
		}
		if (existingDimensionId != null && !existingDimensionId.equals(target.dimensionId())) {
			return false;
		}
		double dx = existingX - target.x();
		double dz = existingZ - target.z();
		double radius = target.mergeRadiusBlocks();
		return dx * dx + dz * dz <= radius * radius;
	}
}
