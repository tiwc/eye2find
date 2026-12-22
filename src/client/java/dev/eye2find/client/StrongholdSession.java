package dev.eye2find.client;

import dev.eye2find.chat.ChatComponents;
import dev.eye2find.client.compat.XaeroWaypointSink;
import dev.eye2find.config.Eye2FindConfig;
import dev.eye2find.session.StrongholdCore;
import dev.eye2find.session.StrongholdCore.Estimate;
import dev.eye2find.session.StrongholdCore.EyeSnapshot;
import dev.eye2find.waypoint.StrongholdWaypointTracker;
import dev.eye2find.waypoint.WaypointRegistry;
import dev.eye2find.waypoint.WaypointTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.EyeOfEnder;

/**
 * Client adapter for Eye2Find.
 *
 * <p>Minecraft-facing events are translated into plain observations for
 * {@link StrongholdCore}, and estimate updates are forwarded to optional map-mod
 * waypoint backends. All search state lives in the core so it can be tested without
 * starting the game.
 */
public final class StrongholdSession {
	private final StrongholdCore core;
	private final StrongholdWaypointTracker waypointTracker = new StrongholdWaypointTracker();
	/** Dimension of the most recently shown estimate, so manual updates target the right world. */
	private String lastEstimateDimensionId;

	public StrongholdSession() {
		Eye2FindConfig config = Eye2FindConfig.get();
		WaypointRegistry.register(new XaeroWaypointSink());
		this.core = new StrongholdCore(config, this::sendChat, StrongholdSession::currentLanguage);
		this.core.setEstimateListener(estimate -> {
			this.lastEstimateDimensionId = currentDimensionId();
			if (Eye2FindConfig.get().createWaypoints()) {
				this.publishEstimate(estimate, this.lastEstimateDimensionId);
			}
		});
	}

	// ------------------------------------------------------------------
	// Event entry points
	// ------------------------------------------------------------------

	/**
	 * Called from Fabric's item-use callback, before the server receives the use packet.
	 * Only the local player's own Eye of Ender use is recorded.
	 */
	public void onUseItem(LocalPlayer player, ClientLevel level, boolean holdingEnderEye) {
		if (!holdingEnderEye || player.isSpectator()) {
			return;
		}
		this.core.beginThrow(level, player.getX(), player.getZ());
		Eye2FindClient.LOGGER.debug("Observed local Eye of Ender use at ({}, {})", player.getX(), player.getZ());
	}

	/**
	 * Called from Fabric's client entity-load event. Only an eye whose launch position
	 * matches one of our recent local uses is followed; other players' eyes are ignored.
	 */
	public void onEyeLoaded(EyeOfEnder eye, ClientLevel level) {
		this.core.onEyeSpawned(level, eye.getId(), eye.getX(), eye.getZ());
	}

	/**
	 * Called at the end of every client tick.
	 */
	public void onClientTick(Minecraft client) {
		ClientLevel level = client.level;
		boolean playerPresent = level != null && client.player != null;
		this.core.tick(level, playerPresent, entityId -> {
			if (level == null) {
				return EyeSnapshot.gone();
			}
			Entity entity = level.getEntity(entityId);
			if (entity instanceof EyeOfEnder && !entity.isRemoved()) {
				return EyeSnapshot.present(entity.getX(), entity.getZ());
			}
			return EyeSnapshot.gone();
		});
	}

	// ------------------------------------------------------------------
	// Commands
	// ------------------------------------------------------------------

	public void resetByCommand(CommandFeedback source) {
		this.core.reset(source::send);
	}

	/**
	 * Executed by clicking {@code [Count it]} on a close-throw warning. The token makes sure
	 * a stale chat link cannot count a different throw or a throw from a finished search.
	 */
	public void confirmByCommand(int token, CommandFeedback source) {
		this.core.confirm(token, source::send);
	}

	public void undoByCommand(CommandFeedback source) {
		this.core.undo(source::send);
	}

	public void waypointByCommand(CommandFeedback source) {
		Eye2FindConfig config = Eye2FindConfig.get();
		config.reloadIfChanged();
		if (!config.createWaypoints()) {
			source.send(ChatComponents.line(ChatFormatting.YELLOW, "eye2find.chat.waypoint.disabled"));
			return;
		}
		Estimate estimate = this.core.lastEstimate();
		String dimensionId = this.lastEstimateDimensionId;
		if (estimate == null || dimensionId == null || !dimensionId.equals(currentDimensionId())) {
			source.send(ChatComponents.line(ChatFormatting.YELLOW, "eye2find.chat.waypoint.no_estimate"));
			return;
		}
		WaypointRegistry.PublishResult result = this.publishEstimate(estimate, dimensionId);
		if (result.anyUpdated()) {
			source.send(ChatComponents.line(ChatFormatting.GREEN, "eye2find.chat.waypoint.created",
					String.join(", ", result.updatedNames())));
		} else {
			source.send(ChatComponents.line(ChatFormatting.YELLOW, "eye2find.chat.waypoint.unavailable"));
		}
	}

	public void sendHelp(CommandFeedback source) {
		this.core.sendHelp(source::send);
	}

	public void sendStatus(CommandFeedback source) {
		this.core.sendStatus(source::send);
	}

	public void sendConfig(CommandFeedback source) {
		this.core.sendConfig(source::send);
	}

	public void configGet(String key, CommandFeedback source) {
		this.core.sendConfigValue(key, source::send);
	}

	public void configSet(String key, String value, CommandFeedback source) {
		this.core.setConfigValue(key, value, source::send);
	}

	public void configReset(CommandFeedback source) {
		this.core.resetConfig(source::send);
	}

	// ------------------------------------------------------------------
	// Waypoints and chat plumbing
	// ------------------------------------------------------------------

	private WaypointRegistry.PublishResult publishEstimate(Estimate estimate, String dimensionId) {
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.player == null || dimensionId == null) {
			return WaypointRegistry.publish(null);
		}
		int y = (int) Math.floor(client.player.getY());
		int x = (int) Math.round(estimate.x());
		int z = (int) Math.round(estimate.z());
		double mergeRadius = Eye2FindConfig.get().waypointMergeRadiusBlocks();
		String id = this.waypointTracker.identify(dimensionId, x, z, mergeRadius);
		String name = ChatComponents.translate("eye2find.waypoint.name").getString();
		if (name == null || name.trim().isEmpty() || name.startsWith("eye2find.")) {
			name = "Stronghold";
		}
		WaypointTarget target = new WaypointTarget(id, x, y, z, dimensionId, name, "S", mergeRadius);
		return WaypointRegistry.publish(target);
	}

	private static String currentDimensionId() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || minecraft.level == null) {
			return null;
		}
		return minecraft.level.dimension().identifier().toString();
	}

	private void sendChat(Component component) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft == null ? null : minecraft.player;
		if (player != null) {
			player.displayClientMessage(component, false);
		}
	}

	private static String currentLanguage() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft != null && minecraft.options != null && minecraft.options.languageCode != null) {
			return minecraft.options.languageCode;
		}
		return "en_us";
	}
}
