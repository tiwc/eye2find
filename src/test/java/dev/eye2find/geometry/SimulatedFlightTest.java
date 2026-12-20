package dev.eye2find.geometry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.eye2find.geometry.MultiRaySolver.Result;
import dev.eye2find.geometry.StrongholdSolver.Ray;
import dev.eye2find.geometry.StrongholdSolver.SolveResult;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * End-to-end checks using the horizontal part of Minecraft 1.21.11's EyeOfEnder.tick()
 * steering. Positions are rounded the same way the 1/4096 block movement packets are.
 *
 * <p>This is a pure simulation; the game itself is not started by the test.
 */
class SimulatedFlightTest {
	private static final int FINALIZE_AGE = 28;

	/** A recorded ray and the true point it was launched toward. */
	private record ScenarioResult(SolveResult solve, double actualErrorBlocks) {
	}

	@Test
	void triangulatesAFarStrongholdFromAComfortableBaseline() {
		ScenarioResult result = triangulate(
				1000.0, -500.0,
				-120.0, 80.0,
				60.0, 110.0);
		assertUsable(result, 1.0);
	}

	@Test
	void triangulatesAFarStrongholdFromTheMinimumBaseline() {
		// 25 blocks apart, slightly oblique to the direction of the target.
		ScenarioResult result = triangulate(
				1600.0, 1200.0,
				-300.0, -100.0,
				-280.0, -115.0);
		assertUsable(result, 4.0);
	}

	@Test
	void triangulatesAStrongholdThatIsAlmostUnderfoot() {
		// The eye reaches the real target quickly, turns around, and the tracker must
		// keep using the outbound points rather than the return flight.
		ScenarioResult result = triangulate(
				500.0, 500.0,
				480.0, 490.0,
				500.0, 520.0);
		assertUsable(result, 1.0);
	}

	@Test
	void triangulatesAStrongholdInsideTheTwelveBlockInterimTargetRange() {
		// Target is just under 12 blocks from the first throw, so the eye aims at the
		// actual stronghold target rather than the 12-block interim point.
		ScenarioResult result = triangulate(
				100.0, 100.0,
				89.0, 100.0,
				100.0, 116.0);
		assertUsable(result, 2.0);
	}

	@Test
	void triangulatesFromOppositeSidesOfTheStronghold() {
		ScenarioResult result = triangulate(
				0.0, 1000.0,
				-30.0, 800.0,
				30.0, 1100.0);
		// Both rays point inward, so the line angle is the smaller of the two possible
		// acute angles. The target is still recovered accurately.
		assertUsable(result, 2.0);
	}

	@Test
	void estimatedErrorIsConservativeForTheSimulatedNoise() {
		ScenarioResult result = triangulate(
				1600.0, 1200.0,
				-300.0, -100.0,
				-280.0, -115.0);
		assertTrue(result.solve().ok());
		assertTrue(result.actualErrorBlocks() <= result.solve().estimate().estimatedErrorBlocks() + 0.25,
				"actual=" + result.actualErrorBlocks() + ", estimated="
						+ result.solve().estimate().estimatedErrorBlocks());
	}

	@Test
	void aThirdSimulatedEyeNarrowsTheMargin() {
		double targetX = 1000.0;
		double targetZ = -500.0;
		List<Ray> rays = List.of(
				flyAndFit(-120.0, 80.0, targetX, targetZ),
				flyAndFit(60.0, 110.0, targetX, targetZ),
				flyAndFit(-20.0, -80.0, targetX, targetZ));

		double bestPairError = Double.POSITIVE_INFINITY;
		for (int i = 0; i < rays.size(); i++) {
			for (int j = i + 1; j < rays.size(); j++) {
				SolveResult pair = StrongholdSolver.solve(rays.get(i), rays.get(j));
				assertTrue(pair.ok());
				bestPairError = Math.min(bestPairError, pair.estimate().estimatedErrorBlocks());
			}
		}

		Result three = MultiRaySolver.solve(rays);
		assertTrue(three.ok(), "status=" + three.status());
		double actualError = Math.hypot(three.estimate().x() - targetX, three.estimate().z() - targetZ);
		assertTrue(actualError < 2.0, "actual error was " + actualError + " blocks");
		assertTrue(three.estimate().estimatedErrorBlocks() <= bestPairError + 1.0e-6,
				"three-eye margin " + three.estimate().estimatedErrorBlocks()
						+ " should not exceed the best pair " + bestPairError);
		assertTrue(three.estimate().estimatedErrorBlocks() >= actualError,
				"estimated=" + three.estimate().estimatedErrorBlocks() + ", actual=" + actualError);
	}

	private static void assertUsable(ScenarioResult result, double maxActualError) {
		assertNotNull(result.solve().estimate());
		assertEquals(StrongholdSolver.Status.OK, result.solve().status(),
				"simulation should produce a usable intersection");
		assertTrue(result.actualErrorBlocks() <= maxActualError,
				"actual error was " + result.actualErrorBlocks() + " blocks");
		// The reported range must at least cover the observed error.
		assertTrue(result.solve().estimate().estimatedErrorBlocks() >= result.actualErrorBlocks(),
				"estimated=" + result.solve().estimate().estimatedErrorBlocks() + ", actual=" + result.actualErrorBlocks());
	}

	private static ScenarioResult triangulate(double targetX, double targetZ,
			double ax, double az, double bx, double bz) {
		Ray first = flyAndFit(ax, az, targetX, targetZ);
		Ray second = flyAndFit(bx, bz, targetX, targetZ);
		SolveResult solve = StrongholdSolver.solve(first, second);
		if (solve.estimate() == null) {
			return new ScenarioResult(solve, Double.POSITIVE_INFINITY);
		}
		double error = Math.hypot(solve.estimate().x() - targetX, solve.estimate().z() - targetZ);
		return new ScenarioResult(solve, error);
	}

	private static Ray flyAndFit(double originX, double originZ, double targetX, double targetZ) {
		List<double[]> flight = simulateHorizontalFlight(originX, originZ, targetX, targetZ);
		TrajectoryTracker tracker = new TrajectoryTracker(originX, originZ);
		for (int tick = 0; tick < Math.min(FINALIZE_AGE, flight.size()); tick++) {
			tracker.addPoint(flight.get(tick)[0], flight.get(tick)[1]);
			if (tracker.isReturning()) {
				break;
			}
		}
		TrajectoryTracker.Fit fit = tracker.fit();
		assertNotNull(fit);
		return new Ray(originX, originZ, fit.dirX(), fit.dirZ(), fit.angularSigmaRadians());
	}

	/**
	 * Horizontal portion of EyeOfEnder.tick() from 1.21.11. The eye aims at a point
	 * 12 blocks toward the target (8 blocks up, irrelevant in X/Z) when the target is
	 * farther than 12 blocks; otherwise it aims at the target itself.
	 */
	private static List<double[]> simulateHorizontalFlight(double originX, double originZ,
			double targetX, double targetZ) {
		double targetDistance = Math.hypot(targetX - originX, targetZ - originZ);
		double aimX;
		double aimZ;
		if (targetDistance > 12.0) {
			aimX = originX + (targetX - originX) / targetDistance * 12.0;
			aimZ = originZ + (targetZ - originZ) / targetDistance * 12.0;
		} else {
			aimX = targetX;
			aimZ = targetZ;
		}

		double posX = originX;
		double posZ = originZ;
		double velX = 0.0;
		double velZ = 0.0;
		List<double[]> positions = new ArrayList<>();

		// 80 ticks is the eye's lifetime; more than enough for the 28-tick capture window.
		for (int tick = 0; tick < 80; tick++) {
			double nextX = posX + velX;
			double nextZ = posZ + velZ;
			double toAimX = aimX - nextX;
			double toAimZ = aimZ - nextZ;
			double remaining = Math.hypot(toAimX, toAimZ);
			double oldSpeed = Math.hypot(velX, velZ);
			double newSpeed = oldSpeed + 0.0025 * (remaining - oldSpeed);
			if (remaining < 1.0) {
				newSpeed *= 0.8;
			}
			if (remaining > 1.0e-12) {
				velX = toAimX / remaining * newSpeed;
				velZ = toAimZ / remaining * newSpeed;
			} else {
				velX = 0.0;
				velZ = 0.0;
			}
			posX = nextX;
			posZ = nextZ;
			// ClientboundMoveEntityPacket carries X/Z in 1/4096 block steps.
			positions.add(new double[] {Math.round(posX * 4096.0) / 4096.0, Math.round(posZ * 4096.0) / 4096.0});
		}
		return positions;
	}
}
