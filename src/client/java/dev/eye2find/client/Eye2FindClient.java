package dev.eye2find.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.eye2find.config.Eye2FindConfig;
import dev.eye2find.config.Eye2FindConfig.Setting;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.world.InteractionResultHolder;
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

	private static final SuggestionProvider<FabricClientCommandSource> SETTING_KEYS = (context, builder) -> {
		List<String> keys = new ArrayList<>();
		for (Setting<?> setting : Eye2FindConfig.get().settings()) {
			keys.add(setting.key());
		}
		return suggestMatching(keys, builder);
	};

	private static final SuggestionProvider<FabricClientCommandSource> SETTING_VALUES = (context, builder) -> {
		Setting<?> setting = Eye2FindConfig.get().findSetting(StringArgumentType.getString(context, "key"));
		if (setting != null && setting.defaultValue() instanceof Boolean) {
			return suggestMatching(Arrays.asList("true", "false"), builder);
		}
		return builder.buildFuture();
	};

	private static CompletableFuture<Suggestions> suggestMatching(List<String> options, SuggestionsBuilder builder) {
		String remaining = builder.getRemainingLowerCase();
		for (String option : options) {
			if (option.toLowerCase().startsWith(remaining)) {
				builder.suggest(option);
			}
		}
		return builder.buildFuture();
	}

	private final StrongholdSession session = new StrongholdSession();

	@Override
	public void onInitializeClient() {
		// Runs on the client before the use packet is sent. PASS lets vanilla throw the eye.
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (player instanceof LocalPlayer localPlayer && level instanceof ClientLevel clientLevel) {
				this.session.onUseItem(localPlayer, clientLevel,
						player.getItemInHand(hand).is(Items.ENDER_EYE));
			}
			return InteractionResultHolder.pass(player.getItemInHand(hand));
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
				.then(ClientCommandManager.literal("undo").executes(context -> {
					this.session.undoByCommand(context.getSource()::sendFeedback);
					return 1;
				}))
				.then(ClientCommandManager.literal("waypoint").executes(context -> {
					this.session.waypointByCommand(context.getSource()::sendFeedback);
					return 1;
				}))
				.then(ClientCommandManager.literal("config")
						.executes(context -> {
							this.session.sendConfig(context.getSource()::sendFeedback);
							return 1;
						})
						.then(ClientCommandManager.literal("list").executes(context -> {
							this.session.sendConfig(context.getSource()::sendFeedback);
							return 1;
						}))
						.then(ClientCommandManager.literal("get")
								.then(ClientCommandManager.argument("key", StringArgumentType.word())
										.suggests(SETTING_KEYS)
										.executes(context -> {
											this.session.configGet(StringArgumentType.getString(context, "key"),
													context.getSource()::sendFeedback);
											return 1;
										})))
						.then(ClientCommandManager.literal("set")
								.then(ClientCommandManager.argument("key", StringArgumentType.word())
										.suggests(SETTING_KEYS)
										.then(ClientCommandManager.argument("value", StringArgumentType.word())
												.suggests(SETTING_VALUES)
												.executes(context -> {
													this.session.configSet(
															StringArgumentType.getString(context, "key"),
															StringArgumentType.getString(context, "value"),
															context.getSource()::sendFeedback);
													return 1;
												}))))
						.then(ClientCommandManager.literal("reset").executes(context -> {
							this.session.configReset(context.getSource()::sendFeedback);
							return 1;
						})))
				.then(ClientCommandManager.literal("confirm")
						.then(ClientCommandManager.argument("token", IntegerArgumentType.integer(1))
								.executes(context -> {
									this.session.confirmByCommand(
											IntegerArgumentType.getInteger(context, "token"), context.getSource()::sendFeedback);
									return 1;
								})));
	}
}
