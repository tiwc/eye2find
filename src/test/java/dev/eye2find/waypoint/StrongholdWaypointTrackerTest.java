package dev.eye2find.waypoint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StrongholdWaypointTrackerTest {
	@Test
	void nearbyRefinementsReuseOneStableId() {
		StrongholdWaypointTracker tracker = new StrongholdWaypointTracker();
		String first = tracker.identify("minecraft:overworld", 100.0, -200.0, 64.0);
		String refined = tracker.identify("minecraft:overworld", 120.0, -180.0, 64.0);
		String boundary = tracker.identify("minecraft:overworld", 164.0, -200.0, 64.0);

		assertEquals(first, refined);
		assertEquals(first, boundary);
		assertEquals(1, tracker.size());
	}

	@Test
	void differentStrongholdsAndDimensionsGetDistinctIds() {
		StrongholdWaypointTracker tracker = new StrongholdWaypointTracker();
		String first = tracker.identify("minecraft:overworld", 100.0, -200.0, 64.0);
		String second = tracker.identify("minecraft:overworld", 400.0, -200.0, 64.0);
		String nether = tracker.identify("minecraft:the_nether", 100.0, -200.0, 64.0);
		String sameAgain = tracker.identify("minecraft:overworld", 410.0, -205.0, 64.0);

		assertNotEquals(first, second);
		assertNotEquals(first, nether);
		assertNotEquals(second, nether);
		assertEquals(second, sameAgain);
		assertEquals(3, tracker.size());
	}

	@Test
	void deterministicIdsAreSafeAndUniqueForNewLocations() {
		String id = StrongholdWaypointTracker.newId("minecraft:overworld", 12.4, -340.6);
		assertEquals("stronghold-minecraft_overworld-12--341", id);
		assertEquals(id, StrongholdWaypointTracker.newId("minecraft:overworld", 12.0, -341.0));
		assertEquals("stronghold", StrongholdWaypointTracker.entryId(""));
		assertTrue(StrongholdWaypointTracker.entryId(id).startsWith("stronghold-minecraft_overworld-"));
		assertFalse(StrongholdWaypointTracker.entryId(id).contains(":"));
	}

	@Test
	void matcherAcceptsSameIdOrNearbyPositionOnlyInSameDimension() {
		WaypointTarget target = new WaypointTarget("stronghold-a", 120, 64, -340,
				"minecraft:overworld", "Stronghold", "S", 64.0);

		assertTrue(WaypointMatcher.matches("stronghold-a", "minecraft:overworld", 900, 900, target));
		assertTrue(WaypointMatcher.matches("stronghold-old", "minecraft:overworld", 150, -300, target));
		assertFalse(WaypointMatcher.matches("stronghold-other", "minecraft:overworld", 500, 500, target));
		assertFalse(WaypointMatcher.matches("stronghold-old", "minecraft:the_nether", 120, -340, target));
		assertTrue(WaypointMatcher.matches("stronghold-old", null, 120, -340, target),
				"Xaero entries are already scoped to the current dimension");
		assertFalse(WaypointMatcher.matches(null, null, 500, 500, target));
	}
}
