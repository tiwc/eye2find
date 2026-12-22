package dev.eye2find.geometry;

import dev.eye2find.geometry.StrongholdSolver.Ray;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
 * <p>To stay robust when one eye points at a different stronghold (or its bearing is
 * otherwise wrong), pair intersections seed a consensus search. Every ray that agrees
 * with a seed within its measurement noise joins that seed's inlier set. Each distinct
 * inlier set is refit by weighted least squares and checked again; inconsistent rays are
 * dropped until at least three agreeing rays remain. The best supported fit wins. Thus a
 * single bad bearing among four or more eyes is ignored instead of dragging the estimate
 * away from the agreeing majority, while three or fewer rays need all of them to agree.
 *
 * <p>The reported margin is {@code sqrt(2 * trace(covariance))}, the same convention as
 * {@link StrongholdSolver}'s two-ray estimate, computed from the agreeing rays alone.
 */
public final class MultiRaySolver {
	private static final int MAX_ITERATIONS = 12;
	/** Minimum distance used to avoid infinite weights right at a launch point. */
	private static final double MIN_DISTANCE = 1.0;
	/** A bearing's uncertainty floor, matching the trajectory fit's floor. */
	private static final double MIN_ANGULAR_SIGMA_RADIANS = 5.0e-5;
	/** Allowance for path measurement noise when checking that rays agree. */
	private static final double RESIDUAL_SLACK_BLOCKS = 0.75;
	private static final double RESIDUAL_SIGMAS = 6.0;
	/** Geometry with a larger predicted error than this is treated as unusable. */
	private static final double MAX_ERROR_BLOCKS = 500.0;
	/** Reject normal matrices whose condition is too poor for a meaningful solution. */
	private static final double MIN_DETERMINANT_RATIO = 1.0e-10;
	/** Direction determinant below which a seed pair is treated as parallel. */
	private static final double MIN_SEED_DETERMINANT = 1.0e-12;
	/** Minimum agreeing bearings needed for an estimate. */
	private static final int MIN_RAYS = 3;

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
	 * @param rmsResidualBlocks    RMS perpendicular distance of the agreeing rays from the estimate
	 * @param rayCount             number of agreeing bearings folded into the estimate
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
	 * Fits the largest geometrically consistent subset of the supplied rays. Three or
	 * more rays are required; use {@link StrongholdSolver#solve(Ray, Ray)} for a pair.
	 */
	public static Result solve(List<Ray> rays) {
		if (rays == null || rays.size() < MIN_RAYS) {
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

		boolean anyPairSeed = false;
		boolean anyPairBehind = false;
		boolean anyInlierSetTried = false;
		boolean anyIllConditioned = false;
		Set<BitSet> triedInlierSets = new HashSet<>();
		FitCandidate best = null;

		for (int firstIndex = 0; firstIndex < count; firstIndex++) {
			Ray first = rays.get(firstIndex);
			for (int secondIndex = firstIndex + 1; secondIndex < count; secondIndex++) {
				Ray second = rays.get(secondIndex);
				double determinant = first.dirX() * second.dirZ() - first.dirZ() * second.dirX();
				if (!(Math.abs(determinant) > MIN_SEED_DETERMINANT)) {
					continue;
				}

				double deltaX = second.originX() - first.originX();
				double deltaZ = second.originZ() - first.originZ();
				double t = (deltaX * second.dirZ() - deltaZ * second.dirX()) / determinant;
				double s = (deltaX * first.dirZ() - deltaZ * first.dirX()) / determinant;
				if (!(t > 0.0) || !(s > 0.0) || !Double.isFinite(t) || !Double.isFinite(s)) {
					anyPairBehind = true;
					continue;
				}

				double seedX = first.originX() + t * first.dirX();
				double seedZ = first.originZ() + t * first.dirZ();
				if (!Double.isFinite(seedX) || !Double.isFinite(seedZ)) {
					anyPairBehind = true;
					continue;
				}
				anyPairSeed = true;

				BitSet seedInliers = classifyRays(rays, normalX, normalZ, sigma, seedX, seedZ);
				if (seedInliers.cardinality() < MIN_RAYS || !triedInlierSets.add(seedInliers)) {
					continue;
				}
				anyInlierSetTried = true;

				// Refit the inlier set. If one included ray still fails the consistency
				// check after refitting, remove the worst offender and try again while at
				// least three rays remain.
				BitSet current = (BitSet) seedInliers.clone();
				Set<BitSet> triedForSeed = new HashSet<>();
				while (current.cardinality() >= MIN_RAYS && triedForSeed.add((BitSet) current.clone())) {
					SubsetFit fit = fitSubset(rays, normalX, normalZ, lineOffset, sigma, current);
					if (fit == null) {
						anyIllConditioned = true;
						break;
					}

					int worst = worstViolation(rays, normalX, normalZ, sigma, current, fit.x, fit.z);
					if (worst >= 0) {
						if (current.cardinality() <= MIN_RAYS) {
							break;
						}
						current.clear(worst);
						continue;
					}

					// Rays that were outside this set may agree with the refitted point.
					// Fold them in once when possible so the final fit uses every inlier.
					BitSet expanded = classifyRays(rays, normalX, normalZ, sigma, fit.x, fit.z);
					if (expanded.cardinality() > current.cardinality()) {
						SubsetFit expandedFit = fitSubset(rays, normalX, normalZ, lineOffset, sigma, expanded);
						if (expandedFit != null
								&& worstViolation(rays, normalX, normalZ, sigma, expanded, expandedFit.x,
										expandedFit.z) < 0) {
							current = expanded;
							fit = expandedFit;
						}
					}

					FitCandidate candidate = new FitCandidate(fit, current.cardinality());
					if (best == null || candidate.betterThan(best)) {
						best = candidate;
					}
					break;
				}
			}
		}

		if (best != null) {
			SubsetFit fit = best.fit;
			return new Result(Status.OK,
					new Estimate(fit.x, fit.z, fit.error, fit.rmsResidual, best.rayCount));
		}

		if (anyInlierSetTried && anyIllConditioned) {
			return new Result(Status.ILL_CONDITIONED, null);
		}
		if (anyPairSeed) {
			return new Result(Status.INCONSISTENT_RAYS, null);
		}
		if (anyPairBehind) {
			return new Result(Status.INTERSECTION_BEHIND, null);
		}
		return new Result(Status.ILL_CONDITIONED, null);
	}

	/**
	 * Solves the weighted normal equations for one subset of rays. Returns null when the
	 * subset is ill-conditioned or its covariance error is not usable.
	 */
	private static SubsetFit fitSubset(List<Ray> rays, double[] normalX, double[] normalZ,
			double[] lineOffset, double[] sigma, BitSet mask) {
		double[] estimate = solveNormalEquations(rays, normalX, normalZ, lineOffset, sigma, null, mask);
		if (estimate == null) {
			return null;
		}

		// Re-weight by 1 / (distance * sigma)^2 until the estimate settles.
		for (int iteration = 0; iteration < MAX_ITERATIONS; iteration++) {
			double[] next = solveNormalEquations(rays, normalX, normalZ, lineOffset, sigma, estimate, mask);
			if (next == null) {
				return null;
			}
			double step = Math.hypot(next[0] - estimate[0], next[1] - estimate[1]);
			estimate = next;
			if (step <= 1.0e-10 * Math.max(1.0, Math.hypot(estimate[0], estimate[1]))) {
				break;
			}
		}

		// Rebuild the final weighted normal matrix for the covariance.
		double[][] normal = buildNormalMatrix(rays, normalX, normalZ, lineOffset, sigma, estimate, mask);
		if (normal == null) {
			return null;
		}
		double a11 = normal[0][0];
		double a12 = normal[0][1];
		double a22 = normal[1][1];
		double det = a11 * a22 - a12 * a12;
		double trace = a11 + a22;
		if (!(det > 0.0) || !Double.isFinite(det) || trace <= 0.0
				|| det < MIN_DETERMINANT_RATIO * trace * trace) {
			return null;
		}

		double error = Math.sqrt(2.0 * trace / det);
		if (!Double.isFinite(error) || error > MAX_ERROR_BLOCKS) {
			return null;
		}

		double x = estimate[0];
		double z = estimate[1];
		if (!Double.isFinite(x) || !Double.isFinite(z)) {
			return null;
		}
		double sumResidualSquared = 0.0;
		int selected = 0;
		for (int i = mask.nextSetBit(0); i >= 0; i = mask.nextSetBit(i + 1)) {
			double dx = x - rays.get(i).originX();
			double dz = z - rays.get(i).originZ();
			double residual = Math.abs(normalX[i] * dx + normalZ[i] * dz);
			sumResidualSquared += residual * residual;
			selected++;
		}
		if (selected == 0) {
			return null;
		}
		double rmsResidual = Math.sqrt(sumResidualSquared / selected);
		return new SubsetFit(x, z, error, rmsResidual);
	}

	private static BitSet classifyRays(List<Ray> rays, double[] normalX, double[] normalZ,
			double[] sigma, double x, double z) {
		BitSet inliers = new BitSet(rays.size());
		for (int i = 0; i < rays.size(); i++) {
			if (isConsistent(rays.get(i), normalX[i], normalZ[i], sigma[i], x, z)) {
				inliers.set(i);
			}
		}
		return inliers;
	}

	private static boolean isConsistent(Ray ray, double normalX, double normalZ, double sigma,
			double x, double z) {
		double dx = x - ray.originX();
		double dz = z - ray.originZ();
		double forward = dx * ray.dirX() + dz * ray.dirZ();
		if (!(forward > 0.0)) {
			return false;
		}
		double residual = Math.abs(normalX * dx + normalZ * dz);
		double distance = Math.max(Math.hypot(dx, dz), MIN_DISTANCE);
		double allowed = RESIDUAL_SLACK_BLOCKS + RESIDUAL_SIGMAS * distance * sigma;
		return residual <= allowed;
	}

	/**
	 * Returns the index of the worst included ray that fails the forward/consistency
	 * checks at the fitted point, or -1 when every included ray agrees.
	 */
	private static int worstViolation(List<Ray> rays, double[] normalX, double[] normalZ,
			double[] sigma, BitSet mask, double x, double z) {
		int worst = -1;
		double worstScore = 1.0;
		for (int i = mask.nextSetBit(0); i >= 0; i = mask.nextSetBit(i + 1)) {
			Ray ray = rays.get(i);
			double dx = x - ray.originX();
			double dz = z - ray.originZ();
			double score;
			if (!(dx * ray.dirX() + dz * ray.dirZ() > 0.0)) {
				score = Double.POSITIVE_INFINITY;
			} else {
				double residual = Math.abs(normalX[i] * dx + normalZ[i] * dz);
				double distance = Math.max(Math.hypot(dx, dz), MIN_DISTANCE);
				double allowed = RESIDUAL_SLACK_BLOCKS + RESIDUAL_SIGMAS * distance * sigma[i];
				score = residual / allowed;
			}
			if (score > worstScore) {
				worstScore = score;
				worst = i;
			}
		}
		return worst;
	}

	/**
	 * Builds and solves the normal equations. When {@code around} is null, selected rays
	 * get unit weight (the initial guess). Returns null if the system is singular.
	 */
	private static double[] solveNormalEquations(List<Ray> rays, double[] normalX, double[] normalZ,
			double[] lineOffset, double[] sigma, double[] around, BitSet mask) {
		double[][] matrix = buildNormalMatrix(rays, normalX, normalZ, lineOffset, sigma, around, mask);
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
	 * {@code A p = b}, or null for non-finite weights. Rays outside {@code mask} are
	 * ignored.
	 */
	private static double[][] buildNormalMatrix(List<Ray> rays, double[] normalX, double[] normalZ,
			double[] lineOffset, double[] sigma, double[] around, BitSet mask) {
		double a11 = 0.0;
		double a12 = 0.0;
		double a22 = 0.0;
		double b1 = 0.0;
		double b2 = 0.0;

		for (int i = mask.nextSetBit(0); i >= 0; i = mask.nextSetBit(i + 1)) {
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

	private static final class SubsetFit {
		private final double x;
		private final double z;
		private final double error;
		private final double rmsResidual;

		private SubsetFit(double x, double z, double error, double rmsResidual) {
			this.x = x;
			this.z = z;
			this.error = error;
			this.rmsResidual = rmsResidual;
		}
	}

	private static final class FitCandidate {
		private final SubsetFit fit;
		private final int rayCount;

		private FitCandidate(SubsetFit fit, int rayCount) {
			this.fit = fit;
			this.rayCount = rayCount;
		}

		private boolean betterThan(FitCandidate other) {
			if (this.rayCount != other.rayCount) {
				return this.rayCount > other.rayCount;
			}
			if (this.fit.error != other.fit.error) {
				return this.fit.error < other.fit.error;
			}
			return this.fit.rmsResidual < other.fit.rmsResidual;
		}
	}
}
