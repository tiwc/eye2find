package dev.eye2find.geometry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class TrajectoryTrackerTest {
	@Test
	void fitsAnIdealFlightLineExactly() {
		double originX = 100.0;
		double originZ = -20.0;
		double dirX = 100.0;
		double dirZ = 80.0;
		double length = Math.hypot(dirX, dirZ);
		dirX /= length;
		dirZ /= length;

		TrajectoryTracker tracker = new TrajectoryTracker(originX, originZ);
		for (double distance = 0.5; distance <= 10.0; distance += 0.5) {
			tracker.addPoint(originX + dirX * distance, originZ + dirZ * distance);
		}

		TrajectoryTracker.Fit fit = tracker.fit();
		assertNotNull(fit);
		assertEquals(20, fit.points());
		assertEquals(10.0, fit.maxDistance(), 1.0e-9);
		assertEquals(dirX, fit.dirX(), 1.0e-12);
		assertEquals(dirZ, fit.dirZ(), 1.0e-12);
		// The uncertainty floor is used even when the samples are perfectly collinear.
		assertEquals(5.0e-5, fit.angularSigmaRadians(), 1.0e-12);
		assertEquals(0.0, fit.angularScatterDegrees(), 1.0e-9);
	}

	@Test
	void bearingUsesCompassConvention() {
		assertEquals(0.0, TrajectoryTracker.bearingDegrees(0.0, -1.0), 1.0e-9);
		assertEquals(90.0, TrajectoryTracker.bearingDegrees(1.0, 0.0), 1.0e-9);
		assertEquals(180.0, TrajectoryTracker.bearingDegrees(0.0, 1.0), 1.0e-9);
		assertEquals(270.0, TrajectoryTracker.bearingDegrees(-1.0, 0.0), 1.0e-9);
		assertEquals(45.0, TrajectoryTracker.bearingDegrees(1.0, -1.0), 1.0e-9);
		assertEquals(315.0, TrajectoryTracker.bearingDegrees(-1.0, -1.0), 1.0e-9);
	}

	@Test
	void compassPointsAreEightWay() {
		assertEquals("N", TrajectoryTracker.compassPoint(0.0));
		assertEquals("N", TrajectoryTracker.compassPoint(359.9));
		assertEquals("NE", TrajectoryTracker.compassPoint(45.0));
		assertEquals("E", TrajectoryTracker.compassPoint(90.0));
		assertEquals("SE", TrajectoryTracker.compassPoint(135.0));
		assertEquals("S", TrajectoryTracker.compassPoint(180.0));
		assertEquals("SW", TrajectoryTracker.compassPoint(225.0));
		assertEquals("W", TrajectoryTracker.compassPoint(270.0));
		assertEquals("NW", TrajectoryTracker.compassPoint(315.0));
	}

	@Test
	void returnsNoFitBeforeTheEyeHasMoved() {
		TrajectoryTracker tracker = new TrajectoryTracker(5.0, 5.0);
		assertNull(tracker.fit());
		assertEquals(0, tracker.pointCount());

		tracker.addPoint(5.0, 5.0);
		tracker.addPoint(5.02, 5.0);
		assertNull(tracker.fit());
		assertEquals(0, tracker.pointCount());
	}

	@Test
	void stopsAcceptingPointsOnceTheEyeTurnsBack() {
		TrajectoryTracker tracker = new TrajectoryTracker(0.0, 0.0);
		for (double distance = 1.0; distance <= 12.0; distance += 1.0) {
			tracker.addPoint(distance, 0.0);
		}
		assertFalse(tracker.isReturning());
		assertEquals(12, tracker.pointCount());

		tracker.addPoint(11.4, 0.2); // 0.63 blocks short of the peak; first falling sample
		assertFalse(tracker.isReturning());
		tracker.addPoint(11.0, 0.3); // second consecutive falling sample confirms the return
		assertTrue(tracker.isReturning());

		int pointsAtReturn = tracker.pointCount();
		tracker.addPoint(30.0, 20.0); // must be ignored after the turn
		tracker.addPoint(9.0, 0.0);
		assertEquals(pointsAtReturn, tracker.pointCount());
		assertEquals(12.0, tracker.maxDistance(), 1.0e-9);

		TrajectoryTracker.Fit fit = tracker.fit();
		assertNotNull(fit);
		// Falling samples are ignored entirely, so the bearing stays exact.
		assertEquals(1.0, fit.dirX(), 1.0e-9);
		assertEquals(0.0, fit.dirZ(), 1.0e-9);
		assertEquals(12.0, fit.maxDistance(), 1.0e-9);
	}

	@Test
	void smallJitterDoesNotLookLikeAReturn() {
		TrajectoryTracker tracker = new TrajectoryTracker(0.0, 0.0);
		tracker.addPoint(5.0, 0.0);
		tracker.addPoint(4.9, 0.1);
		tracker.addPoint(5.05, 0.05);
		tracker.addPoint(4.95, 0.05);
		assertFalse(tracker.isReturning());
		assertEquals(2, tracker.pointCount());
	}

	@Test
	void closerPointsDoNotTriggerReturnClassification() {
		TrajectoryTracker tracker = new TrajectoryTracker(0.0, 0.0);
		tracker.addPoint(1.0, 0.0);
		tracker.addPoint(0.5, 0.0);
		tracker.addPoint(0.2, 0.0);
		assertFalse(tracker.isReturning());
	}

	@Test
	void noisyFlightProducesAnUncertaintyThatReflectsTheScatter() {
		double originX = 50.0;
		double originZ = -300.0;
		double dirX = 1.0;
		double dirZ = 0.25;
		double length = Math.hypot(dirX, dirZ);
		dirX /= length;
		dirZ /= length;
		Random random = new Random(42L);

		TrajectoryTracker tracker = new TrajectoryTracker(originX, originZ);
		for (int tick = 1; tick <= 24; tick++) {
			double distance = tick * 0.45;
			// Sub-block position rounding plus a little measurement noise.
			double noiseX = (random.nextDouble() - 0.5) * 0.004;
			double noiseZ = (random.nextDouble() - 0.5) * 0.004;
			tracker.addPoint(originX + dirX * distance + noiseX, originZ + dirZ * distance + noiseZ);
		}

		TrajectoryTracker.Fit fit = tracker.fit();
		assertNotNull(fit);
		assertEquals(dirX, fit.dirX(), 2.0e-4);
		assertEquals(dirZ, fit.dirZ(), 2.0e-4);
		assertTrue(fit.angularSigmaRadians() >= 5.0e-5);
		assertTrue(fit.angularSigmaRadians() < 3.0e-3);
		assertTrue(fit.angularScatterDegrees() > 0.0);
		assertTrue(fit.angularScatterDegrees() < 0.2);
	}

	@Test
	void fartherSamplesPullTheFittedBearingTowardTheTruth() {
		TrajectoryTracker tracker = new TrajectoryTracker(0.0, 0.0);
		// One badly off near-point, followed by many accurate points further out.
		tracker.addPoint(1.0, 0.5);
		for (int tick = 2; tick <= 20; tick++) {
			tracker.addPoint(tick * 0.5, 0.0);
		}

		TrajectoryTracker.Fit fit = tracker.fit();
		assertNotNull(fit);
		// The fit is dominated by the accurate distant samples.
		assertTrue(Math.abs(fit.dirZ()) < 0.01);
		assertTrue(fit.dirX() > 0.999);
	}

	@Test
	void rejectsNonFiniteObservations() {
		TrajectoryTracker tracker = new TrajectoryTracker(0.0, 0.0);
		tracker.addPoint(Double.NaN, 1.0);
		tracker.addPoint(1.0, Double.POSITIVE_INFINITY);
		assertNull(tracker.fit());
		assertEquals(0, tracker.pointCount());
	}
}
