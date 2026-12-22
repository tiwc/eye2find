package dev.eye2find.waypoint;

import java.util.Objects;

/**
 * Map-independent description of an Eye2Find stronghold waypoint. Client-side adapters
 * translate this into the native waypoint API of each supported map mod.
 */
public final class WaypointTarget {
	private final int x;
	private final int y;
	private final int z;
	private final String dimensionId;
	private final String name;
	private final String symbol;

	public WaypointTarget(int x, int y, int z, String dimensionId, String name, String symbol) {
		this.x = x;
		this.y = y;
		this.z = z;
		this.dimensionId = Objects.requireNonNull(dimensionId, "dimensionId");
		this.name = Objects.requireNonNull(name, "name");
		this.symbol = Objects.requireNonNull(symbol, "symbol");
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

	@Override
	public String toString() {
		return "WaypointTarget{x=" + this.x + ", y=" + this.y + ", z=" + this.z
				+ ", dimension=" + this.dimensionId + ", name=" + this.name + "}";
	}
}
