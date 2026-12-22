package dev.eye2find.waypoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * In-memory identity table that keeps one stable waypoint id per distinct stronghold.
 *
 * <p>An estimate within the configured merge radius of a previously seen stronghold in the
 * same dimension reuses that stronghold's id. A farther estimate gets a new id, so finding
 * another stronghold creates another waypoint instead of moving the previous one. The id
 * is deterministic for a brand-new location, which keeps ids stable across restarts.
 */
public final class StrongholdWaypointTracker {
	private final List<Entry> entries = new ArrayList<>();

	private static final class Entry {
		private final String id;
		private final String dimensionId;
		private double x;
		private double z;

		private Entry(String id, String dimensionId, double x, double z) {
			this.id = id;
			this.dimensionId = dimensionId;
			this.x = x;
			this.z = z;
		}
	}

	/**
	 * Returns the id of the stronghold at this estimate, creating a new one when the
	 * estimate is not within {@code mergeRadius} blocks of a known stronghold in the same
	 * dimension.
	 */
	public synchronized String identify(String dimensionId, double x, double z, double mergeRadius) {
		if (dimensionId == null) {
			throw new IllegalArgumentException("dimensionId must not be null");
		}
		double radius = Math.max(0.0, mergeRadius);
		double radiusSquared = radius * radius;
		Entry nearest = null;
		double nearestDistance = Double.POSITIVE_INFINITY;
		for (Entry entry : this.entries) {
			if (!entry.dimensionId.equals(dimensionId)) {
				continue;
			}
			double dx = entry.x - x;
			double dz = entry.z - z;
			double distance = dx * dx + dz * dz;
			if (distance <= radiusSquared && distance < nearestDistance) {
				nearest = entry;
				nearestDistance = distance;
			}
		}
		if (nearest != null) {
			nearest.x = x;
			nearest.z = z;
			return nearest.id;
		}

		String base = newId(dimensionId, x, z);
		String candidate = base;
		int suffix = 2;
		while (this.containsId(candidate)) {
			candidate = base + "-" + suffix;
			suffix++;
		}
		this.entries.add(new Entry(candidate, dimensionId, x, z));
		return candidate;
	}

	/** Number of distinct strongholds known to this tracker. */
	public synchronized int size() {
		return this.entries.size();
	}

	/** Test hook: forgets every tracked stronghold. */
	synchronized void clearForTesting() {
		this.entries.clear();
	}

	private boolean containsId(String id) {
		for (Entry entry : this.entries) {
			if (entry.id.equals(id)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Deterministic id for a newly seen stronghold. The dimension and rounded coordinates
	 * make ids unambiguous between dimensions and across restarts.
	 */
	public static String newId(String dimensionId, double x, double z) {
		String safeDimension = dimensionId == null ? "unknown" : dimensionId.replaceAll("[^A-Za-z0-9_.-]", "_");
		return "stronghold-" + safeDimension + "-" + Math.round(x) + "-" + Math.round(z);
	}

	/** Builds the Xaero entry id from the same stable stronghold id. */
	public static String entryId(String strongholdId) {
		String result = strongholdId == null ? "" : strongholdId.toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9_.-]", "_");
		return result.isEmpty() ? "stronghold" : result;
	}
}
