package dev.eye2find.waypoint;

import java.util.Objects;

/**
 * Map-independent description of one Eye2Find stronghold waypoint. Client-side adapters
 * translate this into the native waypoint API of each supported map mod.
 */
public final class WaypointTarget {
	public static final double DEFAULT_MERGE_RADIUS_BLOCKS = 64.0;

	private final String id;
	private final int x;
	private final int y;
	private final int z;
	private final String dimensionId;
	private final String name;
	private final String symbol;
	private final double mergeRadiusBlocks;

	/** Convenience constructor used by tests and simple callers. */
	public WaypointTarget(int x, int y, int z, String dimensionId, String name, String symbol) {
		this(StrongholdWaypointTracker.newId(dimensionId, x, z), x, y, z, dimensionId, name, symbol,
				DEFAULT_MERGE_RADIUS_BLOCKS);
	}

	public WaypointTarget(String id, int x, int y, int z, String dimensionId, String name, String symbol,
			double mergeRadiusBlocks) {
		this.id = Objects.requireNonNull(id, "id");
		if (this.id.trim().isEmpty()) {
			throw new IllegalArgumentException("id must not be blank");
		}
		if (!Double.isFinite(mergeRadiusBlocks) || mergeRadiusBlocks < 0.0) {
			throw new IllegalArgumentException("mergeRadiusBlocks must be finite and non-negative");
		}
		this.x = x;
		this.y = y;
		this.z = z;
		this.dimensionId = Objects.requireNonNull(dimensionId, "dimensionId");
		this.name = Objects.requireNonNull(name, "name");
		this.symbol = Objects.requireNonNull(symbol, "symbol");
		this.mergeRadiusBlocks = mergeRadiusBlocks;
	}

	/** Stable identifier assigned to this stronghold by Eye2Find. */
	public String id() {
		return this.id;
	}

	public int x() {
		return this.x;
	}

	public int y() {
		return this.y;
	}

	public int z() {
		return this.z;
	}

	public String dimensionId() {
		return this.dimensionId;
	}

	public String name() {
		return this.name;
	}

	public String symbol() {
		return this.symbol;
	}

	/** Distance within which another estimate counts as the same stronghold. */
	public double mergeRadiusBlocks() {
		return this.mergeRadiusBlocks;
	}

	@Override
	public String toString() {
		return "WaypointTarget{id=" + this.id + ", x=" + this.x + ", y=" + this.y + ", z=" + this.z
				+ ", dimension=" + this.dimensionId + ", name=" + this.name + "}";
	}
}
