package dev.eye2find.geometry;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects the horizontal flight path of one thrown Eye of Ender and turns it into a
 * bearing from the point where the eye spawned.
 *
 * <p>In 1.21.11 an eye's horizontal movement is collinear with its launch point and the
 * stronghold it is aiming at. The eye reaches a point roughly 12 blocks out, then turns
 * around and hovers near that point. Points seen while it is flying outward are therefore
 * samples of one ray. We fit that ray with distance-squared weighting (farther points give
 * a much more precise angle) and stop accepting points once the eye clearly turns back.
 */
public final class TrajectoryTracker {
	/** How far the eye must fall short of its furthest point before we call it returning. */
	private static final double RETURN_HYSTERESIS = 0.35;
	/** Do not treat tiny jitter near the launch point as a return. */
	private static final double MIN_RETURN_DISTANCE = 2.0;
	/** Number of consecutive falling samples needed to confirm a return. */
	private static final int RETURN_CONFIRM_TICKS = 2;
	/** Positions closer than this to the launch point carry too little angular information. */
	private static final double MIN_SAMPLE_DISTANCE = 0.05;

	/**
	 * Lower bound for the per-ray angular uncertainty, in radians (about 0.003 degrees).
	 * It covers packet rounding and the one-tick client-side movement prediction.
	 */
	private static final double MIN_ANGULAR_SIGMA_RADIANS = 5.0e-5;

	private final double originX;
	private final double originZ;
	private final List<Double> offsetX = new ArrayList<>();
	private final List<Double> offsetZ = new ArrayList<>();
	private final List<Double> distanceSquared = new ArrayList<>();

	private double weightedDirX;
	private double weightedDirZ;
	private double weightSum;
	private double maxDistance;
	private int belowMaxTicks;
	private boolean returning;

	public TrajectoryTracker(double originX, double originZ) {
		if (!Double.isFinite(originX) || !Double.isFinite(originZ)) {
			throw new IllegalArgumentException("Origin must be finite");
		}
		this.originX = originX;
		this.originZ = originZ;
	}

	public double originX() {
		return this.originX;
	}

	public double originZ() {
		return this.originZ;
	}

	public double maxDistance() {
		return this.maxDistance;
	}

	public int pointCount() {
		return this.offsetX.size();
	}

	/**
	 * True once the eye has measurably flown back toward its launch point after reaching
	 * its furthest observed point. Further points are ignored.
	 */
	public boolean isReturning() {
		return this.returning;
	}

	/**
	 * Feeds one observed horizontal eye position. Call once per client tick.
	 */
	public void addPoint(double x, double z) {
		if (this.returning || !Double.isFinite(x) || !Double.isFinite(z)) {
			return;
		}

		double dx = x - this.originX;
		double dz = z - this.originZ;
		double distance = Math.hypot(dx, dz);

		boolean newMaximum = distance > this.maxDistance + 1.0e-7;
		if (newMaximum) {
			this.maxDistance = distance;
			this.belowMaxTicks = 0;
		} else if (this.maxDistance >= MIN_RETURN_DISTANCE && distance < this.maxDistance - RETURN_HYSTERESIS) {
			this.belowMaxTicks++;
			if (this.belowMaxTicks >= RETURN_CONFIRM_TICKS) {
				this.returning = true;
				return;
			}
		} else {
			this.belowMaxTicks = 0;
		}

		// Only points that set a new furthest distance are guaranteed to be on the
		// outbound leg. Once the eye starts turning near its hover point, its path can
		// bend; excluding those points keeps the fitted bearing unbiased.
		if (!newMaximum || distance < MIN_SAMPLE_DISTANCE) {
			return;
		}

		double weight = distance * distance;
		this.weightedDirX += (dx / distance) * weight;
		this.weightedDirZ += (dz / distance) * weight;
		this.weightSum += weight;
		this.offsetX.add(dx);
		this.offsetZ.add(dz);
		this.distanceSquared.add(weight);
	}

	/**
	 * Returns the fitted horizontal ray and its measured angular scatter, or {@code null}
	 * when no usable flight has been observed yet.
	 */
	public Fit fit() {
		if (this.weightSum <= 0.0 || this.offsetX.isEmpty()) {
			return null;
		}

		double norm = Math.hypot(this.weightedDirX, this.weightedDirZ);
		if (!(norm > 0.0) || !Double.isFinite(norm)) {
			return null;
		}

		double dirX = this.weightedDirX / norm;
		double dirZ = this.weightedDirZ / norm;

		// Weighted RMS angle between each observed bearing and the fitted bearing.
		double sumSquaredAngle = 0.0;
		for (int i = 0; i < this.offsetX.size(); i++) {
			double dx = this.offsetX.get(i);
			double dz = this.offsetZ.get(i);
			double distance = Math.sqrt(this.distanceSquared.get(i));
			double dot = (dx * dirX + dz * dirZ) / distance;
			double angle = Math.acos(Math.max(-1.0, Math.min(1.0, dot)));
			sumSquaredAngle += this.distanceSquared.get(i) * angle * angle;
		}

		double scatter = Math.sqrt(sumSquaredAngle / this.weightSum);
		double sigma = Math.max(scatter, MIN_ANGULAR_SIGMA_RADIANS);
		return new Fit(dirX, dirZ, sigma, this.maxDistance, this.offsetX.size(), Math.toDegrees(scatter));
	}

	/**
	 * Fitted ray information. {@code angularSigmaRadians} is a lower-bounded estimate of
	 * the bearing's one-sigma error, used to turn geometry into an error estimate.
	 */
	public static final class Fit {
		private final double dirX;
		private final double dirZ;
		private final double angularSigmaRadians;
		private final double maxDistance;
		private final int points;
		private final double angularScatterDegrees;

		public Fit(double dirX, double dirZ, double angularSigmaRadians, double maxDistance, int points,
				double angularScatterDegrees) {
			this.dirX = dirX;
			this.dirZ = dirZ;
			this.angularSigmaRadians = angularSigmaRadians;
			this.maxDistance = maxDistance;
			this.points = points;
			this.angularScatterDegrees = angularScatterDegrees;
		}

		public double dirX() {
			return this.dirX;
		}

		public double dirZ() {
			return this.dirZ;
		}

		public double angularSigmaRadians() {
			return this.angularSigmaRadians;
		}

		public double maxDistance() {
			return this.maxDistance;
		}

		public int points() {
			return this.points;
		}

		public double angularScatterDegrees() {
			return this.angularScatterDegrees;
		}

		public double bearingDegrees() {
			return TrajectoryTracker.bearingDegrees(this.dirX, this.dirZ);
		}
	}

	/**
	 * Compass bearing in degrees: 0 = north (-Z), 90 = east (+X), 180 = south (+Z),
	 * 270 = west (-X). This is the direction the eye is flying toward.
	 */
	public static double bearingDegrees(double dirX, double dirZ) {
		return (Math.toDegrees(Math.atan2(dirX, -dirZ)) + 360.0) % 360.0;
	}

	public static String compassPoint(double bearingDegrees) {
		String[] points = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
		int index = (int) Math.floor(((bearingDegrees % 360.0 + 360.0) % 360.0 + 22.5) / 45.0) % 8;
		return points[index];
	}
}
