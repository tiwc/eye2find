package dev.eye2find.client.compat;

import dev.eye2find.waypoint.WaypointMatcher;
import dev.eye2find.waypoint.WaypointSink;
import dev.eye2find.waypoint.WaypointTarget;
import java.util.ArrayList;
import java.util.List;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * JourneyMap backend using only the official v2 API. All waypoints carry Eye2Find's mod
 * id and a stable stronghold id in custom data. Only the Eye2Find waypoint matching the
 * current stronghold is replaced; other Eye2Find strongholds and player waypoints are
 * never touched. A missing waypoint (for example one deleted by the player) is created
 * again on the next publish.
 */
final class JourneyMapWaypointSink implements WaypointSink {
	static final String MOD_ID = "eye2find";
	static final String ID_CUSTOM_DATA = "eye2find.stronghold_id";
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
			ResourceLocation dimensionId = ResourceLocation.parse(target.dimensionId());
			ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, dimensionId);

			List<? extends Waypoint> existing = this.api.getWaypoints(MOD_ID);
			List<Waypoint> sameStronghold = new ArrayList<>();
			for (Waypoint waypoint : existing) {
				String existingId = waypoint.getCustomData(ID_CUSTOM_DATA);
				if (WaypointMatcher.matches(existingId, waypoint.getPrimaryDimension(),
						waypoint.getX(), waypoint.getZ(), target)) {
					sameStronghold.add(waypoint);
				}
			}
			for (Waypoint waypoint : sameStronghold) {
				this.api.removeWaypoint(MOD_ID, waypoint);
			}

			Waypoint waypoint = WaypointFactory.createWaypoint(MOD_ID,
					new BlockPos(target.x(), target.y(), target.z()), target.name(), dimension, true);
			waypoint.setColor(WAYPOINT_COLOR);
			waypoint.setCustomData(ID_CUSTOM_DATA, target.id());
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
