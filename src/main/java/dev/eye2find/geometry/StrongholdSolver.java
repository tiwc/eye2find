package dev.eye2find.geometry;

/**
 * Intersects two measured Eye of Ender bearings in the horizontal (X/Z) plane.
 *
 * <p>The eye's Y motion is intentionally misleading (it aims 8 blocks above its
 * launch point when the stronghold is more than 12 blocks away), so only X/Z is used.
 */
public final class StrongholdSolver {
	/** Throws must be at least this far apart horizontally to give a usable baseline. */
	public static final double MIN_SEPARATION_BLOCKS = 16.0;

	/**
	 * Reject rays that are almost parallel (or almost anti-parallel). Their intersection
	 * is controlled entirely by measurement noise and can be thousands of blocks away.
	 */
	public static final double MIN_RAY_ANGLE_DEGREES = 0.35;

	public enum Status {
		/** The rays meet ahead of both throws and the geometry is usable. */
		OK,
		/** Launch points are less than {@link #MIN_SEPARATION_BLOCKS} apart. */
		TOO_CLOSE,
		/** The acute angle between the two lines is below {@link #MIN_RAY_ANGLE_DEGREES}. */
		NEARLY_PARALLEL,
		/** The lines meet only behind one or both throws, so the eyes do not agree. */
		INTERSECTION_BEHIND
	}

	/**
	 * One horizontal bearing. The direction is normalized by the constructor.
	 *
	 * @param angleSigmaRadians estimated one-sigma bearing error in radians
	 */
	public record Ray(double originX, double originZ, double dirX, double dirZ, double angleSigmaRadians) {
		public Ray {
			double length = Math.hypot(dirX, dirZ);
			if (!(length > 1.0e-9) || !Double.isFinite(length)) {
				throw new IllegalArgumentException("Ray direction must be a finite, non-zero vector");
			}
			if (!Double.isFinite(originX) || !Double.isFinite(originZ)) {
				throw new IllegalArgumentException("Ray origin must be finite");
			}
			if (!Double.isFinite(angleSigmaRadians) || angleSigmaRadians < 0.0) {
				throw new IllegalArgumentException("Angular uncertainty must be finite and non-negative");
			}
			dirX /= length;
			dirZ /= length;
		}

		public Ray(double originX, double originZ, double dirX, double dirZ) {
			this(originX, originZ, dirX, dirZ, 0.0);
		}
	}

	/**
	 * A successful intersection.
	 *
	 * @param x                    estimated X of the target point
	 * @param z                    estimated Z of the target point
	 * @param distanceFromFirst    distance from the first launch point along its ray
	 * @param distanceFromSecond   distance from the second launch point along its ray
	 * @param separation           horizontal distance between the two launch points
	 * @param rayAngleDegrees      acute angle between the two infinite lines
	 * @param estimatedErrorBlocks estimated radius of the target point's uncertainty
	 */
	public record Estimate(double x, double z, double distanceFromFirst, double distanceFromSecond,
			double separation, double rayAngleDegrees, double estimatedErrorBlocks) {
	}

	/**
	 * @param status          outcome of the geometric checks
	 * @param estimate        non-null only when {@code status == Status.OK}
	 * @param separation      horizontal distance between launch points (always available)
	 * @param rayAngleDegrees acute angle between the two lines (always available)
	 */
	public record SolveResult(Status status, Estimate estimate, double separation, double rayAngleDegrees) {
		public boolean ok() {
			return this.status == Status.OK;
		}
	}

	private StrongholdSolver() {
	}

	/**
	 * Solves {@code first.origin + t * first.dir = second.origin + s * second.dir} in X/Z.
	 * Both {@code t} and {@code s} must be positive for the intersection to be ahead of
	 * both throws.
	 */
	public static SolveResult solve(Ray first, Ray second) {
		return solve(first, second, MIN_SEPARATION_BLOCKS, MIN_RAY_ANGLE_DEGREES);
	}

	/**
	 * Same as {@link #solve(Ray, Ray)}, with caller-supplied thresholds. Eye2Find passes
	 * the user's configured separation and angle here; a throw explicitly confirmed in
	 * chat is solved with a separation threshold of zero while keeping the angle rule.
	 */
	public static SolveResult solve(Ray first, Ray second, double minSeparationBlocks, double minRayAngleDegrees) {
		if (!(minSeparationBlocks >= 0.0) || !Double.isFinite(minSeparationBlocks)) {
			throw new IllegalArgumentException("Minimum separation must be finite and non-negative");
		}
		if (!(minRayAngleDegrees >= 0.0) || !Double.isFinite(minRayAngleDegrees)) {
			throw new IllegalArgumentException("Minimum ray angle must be finite and non-negative");
		}

		double deltaX = second.originX - first.originX;
		double deltaZ = second.originZ - first.originZ;
		double separation = Math.hypot(deltaX, deltaZ);

		// 2D cross product gives the sine of the angle between the two directions;
		// the dot product gives the cosine. atan2(|cross|, |dot|) yields the acute
		// angle between the two infinite lines, in [0, 90 degrees].
		double determinant = first.dirX * second.dirZ - first.dirZ * second.dirX;
		double dot = first.dirX * second.dirX + first.dirZ * second.dirZ;
		double rayAngleDegrees = Math.toDegrees(Math.atan2(Math.abs(determinant), Math.abs(dot)));

		if (separation < minSeparationBlocks) {
			return new SolveResult(Status.TOO_CLOSE, null, separation, rayAngleDegrees);
		}

		if (Math.abs(determinant) < Math.sin(Math.toRadians(minRayAngleDegrees))) {
			return new SolveResult(Status.NEARLY_PARALLEL, null, separation, rayAngleDegrees);
		}

		// Cramer's rule for: t*u1 - s*u2 = B - A.
		double t = (deltaX * second.dirZ - deltaZ * second.dirX) / determinant;
		double s = (deltaX * first.dirZ - deltaZ * first.dirX) / determinant;

		if (!(t > 0.0) || !(s > 0.0) || !Double.isFinite(t) || !Double.isFinite(s)) {
			return new SolveResult(Status.INTERSECTION_BEHIND, null, separation, rayAngleDegrees);
		}

		double x = first.originX + t * first.dirX;
		double z = first.originZ + t * first.dirZ;
		if (!Double.isFinite(x) || !Double.isFinite(z)) {
			return new SolveResult(Status.INTERSECTION_BEHIND, null, separation, rayAngleDegrees);
		}

		// The intersection covariance from the two angular errors has trace
		// (t^2 * sigma1^2 + s^2 * sigma2^2) / sin(angle)^2. Reporting
		// sqrt(2 * trace) is the same conservative margin used when a third or later
		// bearing is folded in by MultiRaySolver, so pair and ensemble estimates can be
		// compared directly.
		double error = Math.sqrt(2.0 * (t * t * first.angleSigmaRadians * first.angleSigmaRadians
				+ s * s * second.angleSigmaRadians * second.angleSigmaRadians)) / Math.abs(determinant);
		Estimate estimate = new Estimate(x, z, t, s, separation, rayAngleDegrees, error);
		return new SolveResult(Status.OK, estimate, separation, rayAngleDegrees);
	}
}
