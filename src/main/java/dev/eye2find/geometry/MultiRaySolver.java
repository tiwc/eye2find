package dev.eye2find.geometry;

import dev.eye2find.geometry.StrongholdSolver.Ray;
import java.util.List;

/**
 * Folds three or more Eye of Ender bearings into one estimate.
 *
 * <p>Each bearing defines a line through its launch point. We solve a weighted least
 * squares system in X/Z, where the weight of a ray is the inverse variance of its
 * perpendicular offset at the target. Because a ray's angular error {@code sigma}
 * produces an offset of roughly {@code distance * sigma}, rays are reweighted using the
 * distance from their own launch point to the current estimate. A short Gauss-Newton
 * style iteration converges quickly.
 *
 * <p>Rays that disagree with the common estimate by more than measurement noise allows
 * are rejected, so one eye aimed at a different stronghold cannot drag the result away
 * from two consistent eyes. The reported margin is {@code sqrt(2 * trace(covariance))},
 * the same convention as {@link StrongholdSolver}'s two-ray estimate.
 */
public final class MultiRaySolver {
	private static final int MAX_ITERATIONS = 12;
	/** Minimum distance used to avoid infinite weights right at a launch point. */
	private static final double MIN_DISTANCE = 1.0;
	/** A bearing's uncertainty floor, matching the trajectory fit's floor. */
	private static final double MIN_ANGULAR_SIGMA_RADIANS = 5.0e-5;
	/** Allowance for path measurement noise when checking that all rays agree. */
	private static final double RESIDUAL_SLACK_BLOCKS = 0.75;
	private static final double RESIDUAL_SIGMAS = 6.0;
	/** Geometry with a larger predicted error than this is treated as unusable. */
	private static final double MAX_ERROR_BLOCKS = 500.0;
	/** Reject normal matrices whose condition is too poor for a meaningful solution. */
	private static final double MIN_DETERMINANT_RATIO = 1.0e-10;

	public enum Status {
		OK,
		TOO_FEW_RAYS,
		ILL_CONDITIONED,
		INTERSECTION_BEHIND,
		INCONSISTENT_RAYS
	}

	/**
	 * @param x                    estimated target X
	 * @param z                    estimated target Z
	 * @param estimatedErrorBlocks {@code sqrt(2 * trace(covariance))} in blocks
	 * @param rmsResidualBlocks    RMS perpendicular distance of the rays from the estimate
	 * @param rayCount             number of bearings folded into the estimate
	 */
	public static final class Estimate {
		private final double x;
		private final double z;
		private final double estimatedErrorBlocks;
		private final double rmsResidualBlocks;
		private final int rayCount;

		public Estimate(double x, double z, double estimatedErrorBlocks, double rmsResidualBlocks, int rayCount) {
			this.x = x;
			this.z = z;
			this.estimatedErrorBlocks = estimatedErrorBlocks;
			this.rmsResidualBlocks = rmsResidualBlocks;
			this.rayCount = rayCount;
		}

		public double x() {
			return this.x;
		}

		public double z() {
			return this.z;
		}

		public double estimatedErrorBlocks() {
			return this.estimatedErrorBlocks;
		}

		public double rmsResidualBlocks() {
			return this.rmsResidualBlocks;
		}

		public int rayCount() {
			return this.rayCount;
		}
	}

	public static final class Result {
		private final Status status;
		private final Estimate estimate;

		public Result(Status status, Estimate estimate) {
			this.status = status;
			this.estimate = estimate;
		}

		public Status status() {
			return this.status;
		}

		public Estimate estimate() {
			return this.estimate;
		}

		public boolean ok() {
			return this.status == Status.OK && this.estimate != null;
		}
	}

	private MultiRaySolver() {
	}

	/**
	 * Fits all supplied rays. Three or more are required; use
	 * {@link StrongholdSolver#solve(Ray, Ray)} for a pair.
	 */
	public static Result solve(List<Ray> rays) {
		if (rays == null || rays.size() < 3) {
			return new Result(Status.TOO_FEW_RAYS, null);
		}

		int count = rays.size();
		double[] normalX = new double[count];
		double[] normalZ = new double[count];
		double[] lineOffset = new double[count];
		double[] sigma = new double[count];
		for (int i = 0; i < count; i++) {
			Ray ray = rays.get(i);
			normalX[i] = -ray.dirZ();
			normalZ[i] = ray.dirX();
			lineOffset[i] = normalX[i] * ray.originX() + normalZ[i] * ray.originZ();
			sigma[i] = Math.max(ray.angleSigmaRadians(), MIN_ANGULAR_SIGMA_RADIANS);
		}

		// Initial solution: unweighted orthogonal least squares.
		double[] estimate = solveNormalEquations(rays, normalX, normalZ, lineOffset, sigma, null);
		if (estimate == null) {
			return new Result(Status.ILL_CONDITIONED, null);
		}

		// Re-weight by 1 / (distance * sigma)^2 until the estimate settles.
		for (int iteration = 0; iteration < MAX_ITERATIONS; iteration++) {
			double[] next = solveNormalEquations(rays, normalX, normalZ, lineOffset, sigma, estimate);
			if (next == null) {
				return new Result(Status.ILL_CONDITIONED, null);
			}
			double step = Math.hypot(next[0] - estimate[0], next[1] - estimate[1]);
			estimate = next;
			if (step <= 1.0e-10 * Math.max(1.0, Math.hypot(estimate[0], estimate[1]))) {
				break;
			}
		}

		// Rebuild the final weighted normal matrix for the covariance.
		double[][] normal = buildNormalMatrix(rays, normalX, normalZ, lineOffset, sigma, estimate);
		if (normal == null) {
			return new Result(Status.ILL_CONDITIONED, null);
		}
		double a11 = normal[0][0];
		double a12 = normal[0][1];
		double a22 = normal[1][1];
		double det = a11 * a22 - a12 * a12;
		double trace = a11 + a22;
		if (!(det > 0.0) || !Double.isFinite(det) || trace <= 0.0
				|| det < MIN_DETERMINANT_RATIO * trace * trace) {
			return new Result(Status.ILL_CONDITIONED, null);
		}

		double error = Math.sqrt(2.0 * trace / det);
		if (!Double.isFinite(error) || error > MAX_ERROR_BLOCKS) {
			return new Result(Status.ILL_CONDITIONED, null);
		}

		double x = estimate[0];
		double z = estimate[1];
		double sumResidualSquared = 0.0;
		for (int i = 0; i < count; i++) {
			double dx = x - rays.get(i).originX();
			double dz = z - rays.get(i).originZ();
			double forward = dx * rays.get(i).dirX() + dz * rays.get(i).dirZ();
			if (!(forward > 0.0)) {
				return new Result(Status.INTERSECTION_BEHIND, null);
			}

			double residual = Math.abs(normalX[i] * dx + normalZ[i] * dz);
			sumResidualSquared += residual * residual;
			double distance = Math.max(Math.hypot(dx, dz), MIN_DISTANCE);
			double allowed = RESIDUAL_SLACK_BLOCKS + RESIDUAL_SIGMAS * distance * sigma[i];
			if (residual > allowed) {
				return new Result(Status.INCONSISTENT_RAYS, null);
			}
		}

		double rmsResidual = Math.sqrt(sumResidualSquared / count);
		return new Result(Status.OK, new Estimate(x, z, error, rmsResidual, count));
	}

	/**
	 * Builds and solves the normal equations. When {@code around} is null, all rays get
	 * unit weight (the initial guess). Returns null if the system is singular.
	 */
	private static double[] solveNormalEquations(List<Ray> rays, double[] normalX, double[] normalZ,
			double[] lineOffset, double[] sigma, double[] around) {
		double[][] matrix = buildNormalMatrix(rays, normalX, normalZ, lineOffset, sigma, around);
		if (matrix == null) {
			return null;
		}
		double a11 = matrix[0][0];
		double a12 = matrix[0][1];
		double a22 = matrix[1][1];
		double b1 = matrix[2][0];
		double b2 = matrix[2][1];
		double det = a11 * a22 - a12 * a12;
		double trace = a11 + a22;
		if (!(det > 0.0) || !Double.isFinite(det) || trace <= 0.0
				|| det < MIN_DETERMINANT_RATIO * trace * trace) {
			return null;
		}
		return new double[] {(b1 * a22 - b2 * a12) / det, (a11 * b2 - a12 * b1) / det};
	}

	/**
	 * Returns [[A11, A12], [A12, A22], [b1, b2]] from the weighted normal equations
	 * {@code A p = b}, or null for non-finite weights.
	 */
	private static double[][] buildNormalMatrix(List<Ray> rays, double[] normalX, double[] normalZ,
			double[] lineOffset, double[] sigma, double[] around) {
		double a11 = 0.0;
		double a12 = 0.0;
		double a22 = 0.0;
		double b1 = 0.0;
		double b2 = 0.0;

		for (int i = 0; i < rays.size(); i++) {
			double weight = 1.0;
			if (around != null) {
				double distance = Math.hypot(around[0] - rays.get(i).originX(), around[1] - rays.get(i).originZ());
				distance = Math.max(distance, MIN_DISTANCE);
				double variance = distance * distance * sigma[i] * sigma[i];
				weight = 1.0 / variance;
			}
			if (!Double.isFinite(weight) || weight <= 0.0) {
				return null;
			}

			double nx = normalX[i];
			double nz = normalZ[i];
			double c = lineOffset[i];
			a11 += weight * nx * nx;
			a12 += weight * nx * nz;
			a22 += weight * nz * nz;
			b1 += weight * nx * c;
			b2 += weight * nz * c;
		}

		if (!Double.isFinite(a11) || !Double.isFinite(a12) || !Double.isFinite(a22)
				|| !Double.isFinite(b1) || !Double.isFinite(b2)) {
			return null;
		}
		return new double[][] {{a11, a12}, {a12, a22}, {b1, b2}};
	}
}
