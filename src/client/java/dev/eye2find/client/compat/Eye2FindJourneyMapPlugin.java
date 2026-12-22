package dev.eye2find.client.compat;

import dev.eye2find.waypoint.WaypointRegistry;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.common.JourneyMapPlugin;

/**
 * Optional JourneyMap entrypoint. JourneyMap discovers this class through the
 * {@code journeymap} entrypoint in {@code fabric.mod.json} only when JourneyMap is
 * installed, so JourneyMap API types are never loaded otherwise.
 */
@JourneyMapPlugin(apiVersion = "2.0.0")
public final class Eye2FindJourneyMapPlugin implements IClientPlugin {
	@Override
	public String getModId() {
		return "eye2find";
	}

	@Override
	public void initialize(IClientAPI jmClientApi) {
		WaypointRegistry.register(new JourneyMapWaypointSink(jmClientApi));
	}
}
