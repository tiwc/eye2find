package dev.eye2find.geometry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.eye2find.geometry.StrongholdSolver.Ray;
import dev.eye2find.geometry.StrongholdSolver.SolveResult;
import dev.eye2find.geometry.StrongholdSolver.Status;
import org.junit.jupiter.api.Test;

class StrongholdSolverTest {
	private static Ray rayTo(double originX, double originZ, double targetX, double targetZ) {
		return rayTo(originX, originZ, targetX, targetZ, 0.0);
	}

	private static Ray rayTo(double originX, double originZ, double targetX, double targetZ, double sigma) {
		return new Ray(originX, originZ, targetX - originX, targetZ - originZ, sigma);
	}

	@Test
	void intersectsTwoBearingsAtTheirCommonPoint() {
		double targetX = 1000.0;
		double targetZ = -500.0;
		SolveResult result = StrongholdSolver.solve(
				rayTo(-120.0, 80.0, targetX, targetZ, 5.0e-5),
				rayTo(60.0, 110.0, targetX, targetZ, 5.0e-5));

		assertEquals(Status.OK, result.status());
		assertNotNull(result.estimate());
		assertEquals(targetX, result.estimate().x(), 1.0e-7);
		assertEquals(targetZ, result.estimate().z(), 1.0e-7);
		assertEquals(Math.hypot(1120.0, -580.0), result.estimate().distanceFromFirst(), 1.0e-6);
		assertEquals(Math.hypot(940.0, -610.0), result.estimate().distanceFromSecond(), 1.0e-6);
		assertEquals(Math.hypot(180.0, 30.0), result.estimate().separation(), 1.0e-9);
		assertTrue(result.estimate().distanceFromFirst() > 0.0);
		assertTrue(result.estimate().distanceFromSecond() > 0.0);
	}

	@Test
	void swapOrderGivesTheSameIntersectionAndError() {
		Ray first = rayTo(-120.0, 80.0, 1000.0, -500.0, 5.0e-5);
		Ray second = rayTo(60.0, 110.0, 1000.0, -500.0, 5.0e-5);

		SolveResult forward = StrongholdSolver.solve(first, second);
		SolveResult swapped = StrongholdSolver.solve(second, first);

		assertTrue(forward.ok());
		assertTrue(swapped.ok());
		assertEquals(forward.estimate().x(), swapped.estimate().x(), 1.0e-9);
		assertEquals(forward.estimate().z(), swapped.estimate().z(), 1.0e-9);
		assertEquals(forward.estimate().distanceFromFirst(), swapped.estimate().distanceFromSecond(), 1.0e-9);
		assertEquals(forward.estimate().distanceFromSecond(), swapped.estimate().distanceFromFirst(), 1.0e-9);
		assertEquals(forward.estimate().estimatedErrorBlocks(), swapped.estimate().estimatedErrorBlocks(), 1.0e-9);
	}

	@Test
	void rejectsThrowsThatAreTooCloseTogether() {
		SolveResult result = StrongholdSolver.solve(
				rayTo(0.0, 0.0, 1000.0, 500.0),
				rayTo(10.0, 3.0, 1000.0, 500.0));

		assertEquals(Status.TOO_CLOSE, result.status());
		assertFalse(result.ok());
		assertNull(result.estimate());
		assertEquals(Math.hypot(10.0, 3.0), result.separation(), 1.0e-12);
		assertTrue(result.rayAngleDegrees() >= 0.0);
	}

	@Test
	void acceptsExactlyTheMinimumSeparationWhenTheAngleIsUsable() {
		SolveResult result = StrongholdSolver.solve(
				rayTo(0.0, 0.0, 0.0, 500.0),
				rayTo(StrongholdSolver.MIN_SEPARATION_BLOCKS, 0.0, 0.0, 500.0));

		assertEquals(Status.OK, result.status());
		assertNotNull(result.estimate());
		assertEquals(0.0, result.estimate().x(), 1.0e-9);
		assertEquals(500.0, result.estimate().z(), 1.0e-9);
		assertEquals(StrongholdSolver.MIN_SEPARATION_BLOCKS, result.separation(), 1.0e-12);
	}

	@Test
	void rejectsRaysThatAreNearlyParallel() {
		// Throws are far apart, but both are directly on the same line toward the target.
		SolveResult result = StrongholdSolver.solve(
				rayTo(0.0, 0.0, 5000.0, 0.0),
				rayTo(40.0, 0.0, 5000.0, 0.0));

		assertEquals(Status.NEARLY_PARALLEL, result.status());
		assertNull(result.estimate());
		assertEquals(40.0, result.separation(), 1.0e-12);
		assertEquals(0.0, result.rayAngleDegrees(), 1.0e-12);
	}

	@Test
	void rejectsRaysThatAreNearlyAntiParallel() {
		// Directed east from the left and west from the right along the same line.
		SolveResult result = StrongholdSolver.solve(
				new Ray(0.0, 0.0, 1.0, 0.0),
				new Ray(30.0, 0.0, -1.0, 0.0));

		assertEquals(Status.NEARLY_PARALLEL, result.status());
		assertEquals(0.0, result.rayAngleDegrees(), 1.0e-12);
	}

	@Test
	void rejectsAnIntersectionThatIsBehindAThrow() {
		// Ray 1 goes east from (0,0); ray 2 goes north from (20,20). Their lines meet
		// at (20,0), which is behind ray 2.
		SolveResult result = StrongholdSolver.solve(
				new Ray(0.0, 0.0, 1.0, 0.0),
				new Ray(20.0, 20.0, 0.0, 1.0));

		assertEquals(Status.INTERSECTION_BEHIND, result.status());
		assertNull(result.estimate());
	}

	@Test
	void acceptsAUsableIntersectionBetweenTwoThrowsOnOppositeSides() {
		// The target lies between the two launch points, and the baseline has enough
		// component perpendicular to the rays to make the crossing well-conditioned.
		SolveResult result = StrongholdSolver.solve(
				rayTo(-30.0, 800.0, 0.0, 1000.0, 1.0e-4),
				rayTo(30.0, 1100.0, 0.0, 1000.0, 1.0e-4));

		assertEquals(Status.OK, result.status());
		assertNotNull(result.estimate());
		assertEquals(0.0, result.estimate().x(), 1.0e-9);
		assertEquals(1000.0, result.estimate().z(), 1.0e-9);
		assertTrue(result.estimate().distanceFromFirst() > 0.0);
		assertTrue(result.estimate().distanceFromSecond() > 0.0);
		assertTrue(result.rayAngleDegrees() > 8.0);
		assertTrue(result.rayAngleDegrees() < 8.3);
	}

	@Test
	void estimateErrorTracksUncertaintyAndGeometry() {
		double sigma = 1.0e-4;
		SolveResult result = StrongholdSolver.solve(
				rayTo(-16.0, 0.0, 0.0, 1000.0, sigma),
				rayTo(16.0, 0.0, 0.0, 1000.0, sigma));

		assertTrue(result.ok());
		assertEquals(32.0, result.estimate().separation(), 1.0e-12);
		assertTrue(result.rayAngleDegrees() > 1.82);
		assertTrue(result.rayAngleDegrees() < 1.84);
		// t and s are symmetric here. The intersection error is
		// (t + s) * sigma / sin(angle between the rays).
		double expected = (result.estimate().distanceFromFirst() + result.estimate().distanceFromSecond())
				* sigma / Math.sin(Math.toRadians(result.rayAngleDegrees()));
		assertEquals(expected, result.estimate().estimatedErrorBlocks(), 1.0e-9);
		assertTrue(result.estimate().estimatedErrorBlocks() > 6.2);
		assertTrue(result.estimate().estimatedErrorBlocks() < 6.3);
	}

	@Test
	void wideningTheBaselineReducesTheEstimatedError() {
		SolveResult narrow = StrongholdSolver.solve(
				rayTo(-8.0, 0.0, 0.0, 1000.0, 5.0e-5),
				rayTo(8.0, 0.0, 0.0, 1000.0, 5.0e-5));
		SolveResult wide = StrongholdSolver.solve(
				rayTo(-45.0, 0.0, 0.0, 1000.0, 5.0e-5),
				rayTo(45.0, 0.0, 0.0, 1000.0, 5.0e-5));

		assertTrue(narrow.ok());
		assertTrue(wide.ok());
		assertTrue(wide.estimate().estimatedErrorBlocks() < narrow.estimate().estimatedErrorBlocks());
		// A baseline of 16 blocks is still accepted at this distance; 90 blocks is much better.
		assertTrue(narrow.estimate().estimatedErrorBlocks() > 6.0);
		assertTrue(wide.estimate().estimatedErrorBlocks() < 2.0);
	}

	@Test
	void rejectsInvalidDirectionVectors() {
		assertThrows(IllegalArgumentException.class, () -> new Ray(0.0, 0.0, 0.0, 0.0));
		assertThrows(IllegalArgumentException.class, () -> new Ray(0.0, 0.0, Double.NaN, 1.0));
		assertThrows(IllegalArgumentException.class, () -> new Ray(0.0, 0.0, 1.0, 0.0, -1.0));
	}

	@Test
	void callerSuppliedThresholdsOverrideTheDefaults() {
		// At this range a 12-block baseline still has a usable crossing angle.
		Ray first = rayTo(0.0, 0.0, 100.0, 50.0);
		Ray second = rayTo(12.0, 0.0, 100.0, 50.0);

		assertEquals(Status.TOO_CLOSE, StrongholdSolver.solve(first, second).status());
		// A throw confirmed in chat is solved with a zero minimum separation.
		SolveResult confirmed = StrongholdSolver.solve(first, second, 0.0,
				StrongholdSolver.MIN_RAY_ANGLE_DEGREES);
		assertEquals(Status.OK, confirmed.status());
		assertEquals(100.0, confirmed.estimate().x(), 1.0e-7);
		assertEquals(50.0, confirmed.estimate().z(), 1.0e-7);

		// The same override path still enforces the configured minimum ray angle.
		Ray lowAngleFirst = rayTo(0.0, 0.0, 0.0, 1000.0);
		Ray lowAngleSecond = rayTo(40.0, 0.0, 0.0, 1000.0);
		assertEquals(Status.OK, StrongholdSolver.solve(lowAngleFirst, lowAngleSecond).status());
		assertEquals(Status.NEARLY_PARALLEL,
				StrongholdSolver.solve(lowAngleFirst, lowAngleSecond, 0.0, 5.0).status());
	}
}
