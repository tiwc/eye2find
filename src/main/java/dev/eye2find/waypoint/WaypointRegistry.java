package dev.eye2find.waypoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fan-out registry for optional map-mod waypoint backends.
 *
 * <p>Kept free of Minecraft and map-mod types so backends can be registered from optional
 * entrypoints (JourneyMap) or lazily reflected adapters (Xaero) without hard dependencies.
 */
public final class WaypointRegistry {
	private static final Logger LOGGER = LoggerFactory.getLogger("eye2find/waypoints");
	private static final Map<String, WaypointSink> SINKS = new LinkedHashMap<>();

	private WaypointRegistry() {
	}

	public static synchronized void register(WaypointSink sink) {
		if (sink == null) {
			return;
		}
		SINKS.put(sink.id(), sink);
	}

	public static synchronized void unregister(String id) {
		SINKS.remove(id);
	}

	public static synchronized List<WaypointSink> sinks() {
		return new ArrayList<>(SINKS.values());
	}

	/** Test hook: removes all registered backends. */
	static synchronized void clearForTesting() {
		SINKS.clear();
	}

	/**
	 * Publishes the target to every registered backend. One failing backend never blocks
	 * the others.
	 */
	public static PublishResult publish(WaypointTarget target) {
		if (target == null) {
			return new PublishResult(Collections.emptyList(), Collections.emptyList());
		}
		List<String> updated = new ArrayList<>();
		List<String> unavailable = new ArrayList<>();
		for (WaypointSink sink : sinks()) {
			try {
				if (sink.publish(target)) {
					updated.add(sink.displayName());
				} else {
					unavailable.add(sink.id());
				}
			} catch (RuntimeException | LinkageError error) {
				LOGGER.warn("Waypoint backend {} failed for {}", sink.id(), target, error);
				unavailable.add(sink.id());
			}
		}
		return new PublishResult(updated, unavailable);
	}

	/** Outcome names of the backends that handled an update. */
	public static final class PublishResult {
		private final List<String> updatedNames;
		private final List<String> unavailableIds;

		private PublishResult(List<String> updatedNames, List<String> unavailableIds) {
			this.updatedNames = Collections.unmodifiableList(new ArrayList<>(updatedNames));
			this.unavailableIds = Collections.unmodifiableList(new ArrayList<>(unavailableIds));
		}

		public boolean anyUpdated() {
			return !this.updatedNames.isEmpty();
		}

		public List<String> updatedNames() {
			return this.updatedNames;
		}

		public List<String> unavailableIds() {
			return this.unavailableIds;
		}
	}
}
