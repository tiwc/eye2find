package dev.eye2find.client;

import dev.eye2find.chat.ChatComponents;
import dev.eye2find.config.Eye2FindConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Eye2Find client entrypoint for Minecraft 1.16.1.
 *
 * <p>Fabric API 0.18 for 1.16.1 does not ship the client-command API that 1.16.5+ has. A
 * tiny LocalPlayer mixin intercepts {@code /eye2find ...} and {@code /e2f ...} before they
 * are sent to the server, so commands and the clickable {@code [Count it]} prompt still
 * work entirely client-side. The item-use observer, eye tracker and ticker are the same
 * Fabric events as the other versions.
 */
public final class Eye2FindClient implements ClientModInitializer {
	public static final String MOD_ID = "eye2find";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static Eye2FindClient active;
	private final StrongholdSession session = new StrongholdSession();

	@Override
	public void onInitializeClient() {
		active = this;

		// Runs on the client before the use packet is sent. PASS lets vanilla throw the eye.
		UseItemCallback.EVENT.register((player, world, hand) -> {
			if (player instanceof LocalPlayer && world instanceof ClientLevel) {
				LocalPlayer localPlayer = (LocalPlayer) player;
				ClientLevel clientLevel = (ClientLevel) world;
				this.session.onUseItem(localPlayer, clientLevel,
						player.getItemInHand(hand).getItem() == Items.ENDER_EYE);
			}
			return InteractionResultHolder.pass(player.getItemInHand(hand));
		});

		// Fabric fires this after a newly tracked entity has been added to the client level.
		ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof EyeOfEnder) {
				this.session.onEyeLoaded((EyeOfEnder) entity, world);
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(this.session::onClientTick);

		// Create/load config/eye2find-client.toml at client startup.
		Eye2FindConfig.get();
		LOGGER.info("Eye2Find ready: throw two Eyes of Ender from different spots to triangulate a stronghold.");
	}

	/**
	 * Called from the LocalPlayer chat mixin before a chat line or command is sent. Returns
	 * true when the line was an Eye2Find command and should not reach the server.
	 */
	public static boolean handleLegacyCommand(String message) {
		if (message == null || active == null) {
			return false;
		}
		String trimmed = message.trim();
		boolean matched = trimmed.equals("/eye2find") || trimmed.startsWith("/eye2find ")
				|| trimmed.equals("/e2f") || trimmed.startsWith("/e2f ");
		if (!matched) {
			return false;
		}

		CommandFeedback feedback = new CommandFeedback() {
			@Override
			public void send(Component component) {
				LocalPlayer player = Minecraft.getInstance().player;
				if (player != null) {
					player.displayClientMessage(component, false);
				}
			}
		};

		String[] parts = trimmed.substring(1).split("\\s+");
		String subcommand = parts.length >= 2 ? parts[1] : "help";
		if ("status".equals(subcommand)) {
			active.session.sendStatus(feedback);
		} else if ("reset".equals(subcommand)) {
			active.session.resetByCommand(feedback);
		} else if ("undo".equals(subcommand)) {
			active.session.undoByCommand(feedback);
		} else if ("waypoint".equals(subcommand)) {
			active.session.waypointByCommand(feedback);
		} else if ("config".equals(subcommand)) {
			String action = parts.length >= 3 ? parts[2] : "list";
			if ("list".equals(action)) {
				active.session.sendConfig(feedback);
			} else if ("get".equals(action) && parts.length >= 4) {
				active.session.configGet(parts[3], feedback);
			} else if ("set".equals(action) && parts.length >= 5) {
				active.session.configSet(parts[3], parts[4], feedback);
			} else if ("reset".equals(action)) {
				active.session.configReset(feedback);
			} else {
				active.session.sendHelp(feedback);
			}
		} else if ("confirm".equals(subcommand) && parts.length >= 3) {
			try {
				active.session.confirmByCommand(Integer.parseInt(parts[2]), feedback);
			} catch (NumberFormatException exception) {
				feedback.send(ChatComponents.line(ChatFormatting.YELLOW,
						"eye2find.chat.confirm.expired"));
			}
		} else {
			active.session.sendHelp(feedback);
		}
		return true;
	}
}
