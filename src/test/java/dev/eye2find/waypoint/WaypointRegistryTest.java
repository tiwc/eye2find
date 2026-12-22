package dev.eye2find.waypoint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WaypointRegistryTest {
	private static final WaypointTarget TARGET = new WaypointTarget(
			120, 64, -340, "minecraft:overworld", "Stronghold", "S");

	@BeforeEach
	@AfterEach
	void clearRegistry() {
		WaypointRegistry.clearForTesting();
	}

	private static WaypointSink sink(String id, String displayName, PublishAction action) {
		return new WaypointSink() {
			@Override
			public String id() {
				return id;
			}

			@Override
			public String displayName() {
				return displayName;
			}

			@Override
			public boolean publish(WaypointTarget target) {
				return action.publish(target);
			}
		};
	}

	@FunctionalInterface
	private interface PublishAction {
		boolean publish(WaypointTarget target);
	}

	@Test
	void publishesToEverySinkAndIsolatesFailures() {
		List<WaypointTarget> delivered = new ArrayList<>();
		WaypointRegistry.register(sink("ok", "OK Map", target -> {
			delivered.add(target);
			return true;
		}));
		WaypointRegistry.register(sink("declines", "Declining Map", target -> false));
		WaypointRegistry.register(sink("runtime", "Broken Runtime", target -> {
			throw new IllegalStateException("boom");
		}));
		WaypointRegistry.register(sink("linkage", "Broken Linkage", target -> {
			throw new NoClassDefFoundError("missing/MapApi");
		}));

		WaypointRegistry.PublishResult result = WaypointRegistry.publish(TARGET);

		assertTrue(result.anyUpdated());
		assertEquals(List.of("OK Map"), result.updatedNames());
		assertEquals(List.of("declines", "runtime", "linkage"), result.unavailableIds());
		assertEquals(1, delivered.size());
		assertSame(TARGET, delivered.get(0));
	}

	@Test
	void duplicateIdsReplaceEarlierSinksAndUnregisterRemovesThem() {
		WaypointRegistry.register(sink("map", "First Map", target -> true));
		assertEquals(List.of("First Map"), WaypointRegistry.publish(TARGET).updatedNames());

		WaypointRegistry.register(sink("map", "Second Map", target -> true));
		assertEquals(1, WaypointRegistry.sinks().size());
		assertEquals(List.of("Second Map"), WaypointRegistry.publish(TARGET).updatedNames());

		WaypointRegistry.unregister("map");
		WaypointRegistry.PublishResult result = WaypointRegistry.publish(TARGET);
		assertFalse(result.anyUpdated());
		assertTrue(result.updatedNames().isEmpty());
		assertTrue(result.unavailableIds().isEmpty());
	}

	@Test
	void nullTargetSkipsEverySinkAndNullSinkIsIgnored() {
		List<WaypointTarget> delivered = new ArrayList<>();
		WaypointRegistry.register(null);
		WaypointRegistry.register(sink("ok", "OK Map", target -> {
			delivered.add(target);
			return true;
		}));

		WaypointRegistry.PublishResult result = WaypointRegistry.publish(null);

		assertFalse(result.anyUpdated());
		assertTrue(result.updatedNames().isEmpty());
		assertTrue(result.unavailableIds().isEmpty());
		assertTrue(delivered.isEmpty());
	}
}
