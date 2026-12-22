package dev.eye2find.client.compat;

import dev.eye2find.waypoint.WaypointSink;
import dev.eye2find.waypoint.WaypointTarget;
import java.util.List;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * JourneyMap backend using only the official v2 API. All waypoints carry Eye2Find's mod
 * id, and only previously created Eye2Find waypoints are replaced; player waypoints are
 * never listed for removal or modified.
 */
final class JourneyMapWaypointSink implements WaypointSink {
	static final String MOD_ID = "eye2find";
	private static final Logger LOGGER = LoggerFactory.getLogger("eye2find/journeymap");
	private static final int WAYPOINT_COLOR = 0xFFAA00;

	private final IClientAPI api;
	private boolean failureLogged;

	JourneyMapWaypointSink(IClientAPI api) {
		if (api == null) {
			throw new IllegalArgumentException("JourneyMap client API must not be null");
		}
		this.api = api;
	}

	@Override
	public String id() {
		return "journeymap";
	}

	@Override
	public String displayName() {
		return "JourneyMap";
	}

	@Override
	public boolean publish(WaypointTarget target) {
		try {
			List<? extends Waypoint> previous = this.api.getWaypoints(MOD_ID);
			for (Waypoint waypoint : previous) {
				this.api.removeWaypoint(MOD_ID, waypoint);
			}

			Identifier dimensionId = Identifier.parse(target.dimensionId());
			ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, dimensionId);
			Waypoint waypoint = WaypointFactory.createWaypoint(MOD_ID,
					new BlockPos(target.x(), target.y(), target.z()), target.name(), dimension, true);
			waypoint.setColor(WAYPOINT_COLOR);
			waypoint.setEnabled(true);
			waypoint.setShowBeacon(true);
			waypoint.setShowOnMap(true);
			waypoint.setShowInWorld(true);
			this.api.addWaypoint(MOD_ID, waypoint);
			return true;
		} catch (RuntimeException exception) {
			if (!this.failureLogged) {
				this.failureLogged = true;
				LOGGER.warn("JourneyMap rejected an Eye2Find waypoint update", exception);
			} else {
				LOGGER.debug("JourneyMap rejected an Eye2Find waypoint update", exception);
			}
			return false;
		}
	}
}
