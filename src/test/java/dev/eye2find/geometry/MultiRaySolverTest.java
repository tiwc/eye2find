package dev.eye2find.geometry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.eye2find.geometry.MultiRaySolver.Result;
import dev.eye2find.geometry.MultiRaySolver.Status;
import dev.eye2find.geometry.StrongholdSolver.Ray;
import dev.eye2find.geometry.StrongholdSolver.SolveResult;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MultiRaySolverTest {
	private static final double TARGET_X = 1000.0;
	private static final double TARGET_Z = 500.0;

	private static Ray rayTo(double originX, double originZ, double targetX, double targetZ, double sigma) {
		return new Ray(originX, originZ, targetX - originX, targetZ - originZ, sigma);
	}

	private static Ray rayToTarget(double originX, double originZ, double sigma) {
		return rayTo(originX, originZ, TARGET_X, TARGET_Z, sigma);
	}

	private static double bestPairError(List<Ray> rays) {
		double best = Double.POSITIVE_INFINITY;
		for (int i = 0; i < rays.size(); i++) {
			for (int j = i + 1; j < rays.size(); j++) {
				SolveResult result = StrongholdSolver.solve(rays.get(i), rays.get(j));
				if (result.ok()) {
					best = Math.min(best, result.estimate().estimatedErrorBlocks());
				}
			}
		}
		return best;
	}

	@Test
	void threeConsistentBearingsImproveOnTheBestPair() {
		double sigma = 5.0e-5;
		List<Ray> rays = List.of(
				rayToTarget(0.0, 0.0, sigma),
				rayToTarget(80.0, 30.0, sigma),
				rayToTarget(10.0, 100.0, sigma));

		Result result = MultiRaySolver.solve(rays);
		assertTrue(result.ok(), "status=" + result.status());
		assertNotNull(result.estimate());
		assertEquals(TARGET_X, result.estimate().x(), 1.0e-7);
		assertEquals(TARGET_Z, result.estimate().z(), 1.0e-7);
		assertEquals(3, result.estimate().rayCount());
		assertEquals(0.0, result.estimate().rmsResidualBlocks(), 1.0e-9);

		double pairError = bestPairError(rays);
		assertTrue(result.estimate().estimatedErrorBlocks() < pairError,
				"three-ray margin " + result.estimate().estimatedErrorBlocks()
						+ " should be below best pair " + pairError);
		// Even when the first two already make a good pair, the third bearing trims a
		// little more off the margin.
		assertTrue(result.estimate().estimatedErrorBlocks() < pairError * 0.95,
				"three-ray margin " + result.estimate().estimatedErrorBlocks()
						+ " vs best pair " + pairError);
	}

	@Test
	void anotherGoodThirdThrowNarrowsTheEstimateFurther() {
		double sigma = 5.0e-5;
		List<Ray> firstTwo = List.of(
				rayToTarget(0.0, 0.0, sigma),
				rayToTarget(65.0, 10.0, sigma));
		Ray third = rayToTarget(20.0, 90.0, sigma);

		SolveResult pair = StrongholdSolver.solve(firstTwo.get(0), firstTwo.get(1));
		Result three = MultiRaySolver.solve(List.of(firstTwo.get(0), firstTwo.get(1), third));

		assertTrue(pair.ok());
		assertTrue(three.ok());
		assertTrue(three.estimate().estimatedErrorBlocks() < pair.estimate().estimatedErrorBlocks());
	}

	@Test
	void noisierThirdBearingIsDownWeighted() {
		double sigma = 5.0e-5;
		Ray first = rayToTarget(0.0, 0.0, sigma);
		Ray second = rayToTarget(80.0, 30.0, sigma);
		Ray accurateThird = rayToTarget(10.0, 100.0, sigma);
		Ray noisyThird = rayToTarget(10.0, 100.0, sigma * 20.0);

		Result accurate = MultiRaySolver.solve(List.of(first, second, accurateThird));
		Result noisy = MultiRaySolver.solve(List.of(first, second, noisyThird));

		assertTrue(accurate.ok());
		assertTrue(noisy.ok());
		assertTrue(noisy.estimate().estimatedErrorBlocks() > accurate.estimate().estimatedErrorBlocks(),
				"a noisier third bearing must not be treated as equally precise");
		assertTrue(noisy.estimate().estimatedErrorBlocks() < bestPairError(List.of(first, second, noisyThird)),
				"even a noisy consistent third bearing can still add some information");
	}

	@Test
	void aSlightlyOffThirdBearingIsStillAcceptedWithinNoise() {
		double sigma = 5.0e-5;
		Ray first = rayToTarget(0.0, 0.0, sigma);
		Ray second = rayToTarget(80.0, 30.0, sigma);
		// The third flight is noisier (about 0.11 degrees), so being roughly 1.5 blocks
		// off at 900 blocks is plausible measurement error rather than an outlier.
		Ray third = rayTo(10.0, 100.0, TARGET_X + 1.0, TARGET_Z + 1.2, 2.0e-3);

		Result result = MultiRaySolver.solve(List.of(first, second, third));
		assertTrue(result.ok(), "status=" + result.status());
		assertTrue(result.estimate().rmsResidualBlocks() > 0.0);
		assertTrue(Math.hypot(result.estimate().x() - TARGET_X, result.estimate().z() - TARGET_Z) < 2.5);
	}

	@Test
	void rejectsAnEyeAimedAtADifferentStronghold() {
		double sigma = 5.0e-5;
		Ray first = rayToTarget(0.0, 0.0, sigma);
		Ray second = rayToTarget(80.0, 30.0, sigma);
		// A clearly different target, as if the third eye picked another stronghold.
		Ray outlier = rayTo(10.0, 100.0, 1000.0, 900.0, sigma);

		Result result = MultiRaySolver.solve(List.of(first, second, outlier));
		assertTrue(result.status() == Status.INCONSISTENT_RAYS || result.status() == Status.INTERSECTION_BEHIND,
				"unexpected status " + result.status());
		assertFalse(result.ok());
		assertNull(result.estimate());
	}

	@Test
	void rejectsTooFewRays() {
		Result one = MultiRaySolver.solve(List.of(rayToTarget(0.0, 0.0, 5.0e-5)));
		Result two = MultiRaySolver.solve(List.of(
				rayToTarget(0.0, 0.0, 5.0e-5),
				rayToTarget(80.0, 30.0, 5.0e-5)));
		Result none = MultiRaySolver.solve(List.of());

		assertEquals(Status.TOO_FEW_RAYS, one.status());
		assertEquals(Status.TOO_FEW_RAYS, two.status());
		assertEquals(Status.TOO_FEW_RAYS, none.status());
		assertNull(two.estimate());
	}

	@Test
	void rejectsRaysThatAreAllNearlyParallel() {
		List<Ray> rays = new ArrayList<>();
		rays.add(rayTo(0.0, 0.0, 0.0, 1000.0, 5.0e-5));
		rays.add(rayTo(0.0, 30.0, 0.0, 1000.0, 5.0e-5));
		rays.add(rayTo(0.0, 60.0, 0.0, 1000.0, 5.0e-5));

		Result result = MultiRaySolver.solve(rays);
		assertEquals(Status.ILL_CONDITIONED, result.status());
		assertNull(result.estimate());
	}

	@Test
	void rejectsRaysWhoseCommonPointIsBehindThem() {
		// Two rays go east/west along the x-axis-side lines; a third points south from
		// high up. The least-squares crossing lies to its north, behind the third ray.
		List<Ray> rays = List.of(
				new Ray(0.0, 0.0, 1.0, 0.0, 5.0e-5),
				new Ray(100.0, 100.0, -1.0, 0.0, 5.0e-5),
				new Ray(50.0, 200.0, 0.0, 1.0, 5.0e-5));

		Result result = MultiRaySolver.solve(rays);
		assertTrue(result.status() == Status.INTERSECTION_BEHIND || result.status() == Status.INCONSISTENT_RAYS,
				"unexpected status " + result.status());
		assertFalse(result.ok());
		assertNull(result.estimate());
	}

	@Test
	void ignoresOneOutlierAmongFourRays() {
		double sigma = 5.0e-5;
		Ray first = rayToTarget(0.0, 0.0, sigma);
		Ray outlier = rayTo(50.0, 60.0, TARGET_X, TARGET_Z + 800.0, sigma);
		Ray second = rayToTarget(80.0, 30.0, sigma);
		Ray third = rayToTarget(10.0, 100.0, sigma);

		Result result = MultiRaySolver.solve(List.of(first, outlier, second, third));

		assertTrue(result.ok(), "status=" + result.status());
		assertNotNull(result.estimate());
		assertEquals(3, result.estimate().rayCount(), "the outlier must be dropped");
		assertEquals(TARGET_X, result.estimate().x(), 1.0e-6);
		assertEquals(TARGET_Z, result.estimate().z(), 1.0e-6);
		assertTrue(result.estimate().estimatedErrorBlocks() > 0.0);
	}

	@Test
	void allConsistentRaysJoinTheFinalFit() {
		double sigma = 5.0e-5;
		List<Ray> rays = List.of(
				rayToTarget(0.0, 0.0, sigma),
				rayToTarget(80.0, 30.0, sigma),
				rayToTarget(10.0, 100.0, sigma),
				rayToTarget(30.0, -70.0, sigma));

		Result all = MultiRaySolver.solve(rays);
		Result firstThree = MultiRaySolver.solve(rays.subList(0, 3));

		assertTrue(all.ok(), "status=" + all.status());
		assertTrue(firstThree.ok(), "status=" + firstThree.status());
		assertEquals(4, all.estimate().rayCount());
		assertEquals(TARGET_X, all.estimate().x(), 1.0e-7);
		assertEquals(TARGET_Z, all.estimate().z(), 1.0e-7);
		assertTrue(all.estimate().estimatedErrorBlocks() < firstThree.estimate().estimatedErrorBlocks());
	}

	@Test
	void rejectsDisagreeingRaysWithoutAThreeRayConsensus() {
		double sigma = 5.0e-5;
		List<Ray> rays = List.of(
				rayToTarget(0.0, 0.0, sigma),
				rayToTarget(80.0, 30.0, sigma),
				rayTo(10.0, 100.0, 1000.0, 1500.0, sigma),
				rayTo(30.0, -70.0, 1000.0, 1500.0, sigma));

		Result result = MultiRaySolver.solve(rays);

		assertFalse(result.ok(), "status=" + result.status());
		assertEquals(Status.INCONSISTENT_RAYS, result.status());
		assertNull(result.estimate());
	}

	@Test
	void threeThrowsAtMinimumUsableSeparationStillHelp() {
		double sigma = 5.0e-5;
		List<Ray> pair = List.of(
				rayToTarget(0.0, 0.0, sigma),
				rayToTarget(0.0, 18.0, sigma));
		List<Ray> withThird = new ArrayList<>(pair);
		withThird.add(rayToTarget(22.0, 0.0, sigma));

		SolveResult pairResult = StrongholdSolver.solve(pair.get(0), pair.get(1));
		Result result = MultiRaySolver.solve(withThird);

		assertTrue(pairResult.ok());
		assertTrue(result.ok(), "status=" + result.status());
		assertEquals(TARGET_X, result.estimate().x(), 1.0e-6);
		assertEquals(TARGET_Z, result.estimate().z(), 1.0e-6);
		assertTrue(result.estimate().estimatedErrorBlocks() < pairResult.estimate().estimatedErrorBlocks());
	}
}
