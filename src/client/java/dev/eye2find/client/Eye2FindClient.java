package dev.eye2find.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.eye2find.config.Eye2FindConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Eye2Find client entrypoint. Registers the item-use observer, eye tracker, ticker and
 * client-side commands. Everything is client-only; no server installation is needed.
 */
public final class Eye2FindClient implements ClientModInitializer {
	public static final String MOD_ID = "eye2find";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private final StrongholdSession session = new StrongholdSession();

	@Override
	public void onInitializeClient() {
		// Runs on the client before the use packet is sent. PASS lets vanilla throw the eye.
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (player instanceof LocalPlayer localPlayer && level instanceof ClientLevel clientLevel) {
				this.session.onUseItem(localPlayer, clientLevel,
						player.getItemInHand(hand).is(Items.ENDER_EYE));
			}
			return InteractionResult.PASS;
		});

		// Fabric fires this after a newly tracked entity has been added to the client level.
		ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof EyeOfEnder eye) {
				this.session.onEyeLoaded(eye, world);
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(this.session::onClientTick);
		ClientCommandRegistrationCallback.EVENT.register(this::registerCommands);

		// Create/load config/eye2find-client.toml at client startup.
		Eye2FindConfig.get();
		LOGGER.info("Eye2Find ready: throw two Eyes of Ender from different spots to triangulate a stronghold.");
	}

	private void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher,
			CommandBuildContext registryAccess) {
		dispatcher.register(buildCommand("eye2find"));
		dispatcher.register(buildCommand("e2f"));
	}

	private LiteralArgumentBuilder<FabricClientCommandSource> buildCommand(String name) {
		return ClientCommands.literal(name)
				.executes(context -> {
					this.session.sendHelp(context.getSource()::sendFeedback);
					return 1;
				})
				.then(ClientCommands.literal("help").executes(context -> {
					this.session.sendHelp(context.getSource()::sendFeedback);
					return 1;
				}))
				.then(ClientCommands.literal("status").executes(context -> {
					this.session.sendStatus(context.getSource()::sendFeedback);
					return 1;
				}))
				.then(ClientCommands.literal("reset").executes(context -> {
					this.session.resetByCommand(context.getSource()::sendFeedback);
					return 1;
				}))
				.then(ClientCommands.literal("undo").executes(context -> {
					this.session.undoByCommand(context.getSource()::sendFeedback);
					return 1;
				}))
				.then(ClientCommands.literal("waypoint").executes(context -> {
					this.session.waypointByCommand(context.getSource()::sendFeedback);
					return 1;
				}))
				.then(ClientCommands.literal("confirm")
						.then(ClientCommands.argument("token", IntegerArgumentType.integer(1))
								.executes(context -> {
									this.session.confirmByCommand(
											IntegerArgumentType.getInteger(context, "token"), context.getSource()::sendFeedback);
									return 1;
								})));
	}
}
