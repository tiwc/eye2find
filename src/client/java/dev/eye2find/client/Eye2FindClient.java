package dev.eye2find.client;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.eye2find.config.Eye2FindConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v1.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v1.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Eye2Find client entrypoint for Minecraft 1.16.x.
 *
 * <p>Registers the item-use observer, eye tracker, ticker and client-side commands. This
 * branch uses Fabric API's client command v1 dispatcher and targets Java 8.
 */
public final class Eye2FindClient implements ClientModInitializer {
	public static final String MOD_ID = "eye2find";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private final StrongholdSession session = new StrongholdSession();

	@Override
	public void onInitializeClient() {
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

		// Fabric API 1.16 exposes client commands through a static v1 dispatcher.
		ClientCommandManager.DISPATCHER.register(buildCommand("eye2find"));
		ClientCommandManager.DISPATCHER.register(buildCommand("e2f"));

		// Create/load config/eye2find-client.toml at client startup.
		Eye2FindConfig.get();
		LOGGER.info("Eye2Find ready: throw two Eyes of Ender from different spots to triangulate a stronghold.");
	}

	private LiteralArgumentBuilder<FabricClientCommandSource> buildCommand(String name) {
		return ClientCommandManager.literal(name)
				.executes(context -> {
					this.session.sendHelp(context.getSource()::sendFeedback);
					return 1;
				})
				.then(ClientCommandManager.literal("help").executes(context -> {
					this.session.sendHelp(context.getSource()::sendFeedback);
					return 1;
				}))
				.then(ClientCommandManager.literal("status").executes(context -> {
					this.session.sendStatus(context.getSource()::sendFeedback);
					return 1;
				}))
				.then(ClientCommandManager.literal("reset").executes(context -> {
					this.session.resetByCommand(context.getSource()::sendFeedback);
					return 1;
				}))
				.then(ClientCommandManager.literal("confirm")
						.then(ClientCommandManager.argument("token", IntegerArgumentType.integer(1))
								.executes(context -> {
									this.session.confirmByCommand(
											IntegerArgumentType.getInteger(context, "token"), context.getSource()::sendFeedback);
									return 1;
								})));
	}
}
