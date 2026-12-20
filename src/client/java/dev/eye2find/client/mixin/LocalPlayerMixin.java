package dev.eye2find.client.mixin;

import dev.eye2find.client.Eye2FindClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts client commands for the 1.16.1 build. Fabric API 0.18 predates the client
 * command API; both typed commands and RUN_COMMAND click events end up in LocalPlayer.chat.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
	@Inject(method = "chat", at = @At("HEAD"), cancellable = true)
	private void eye2find$interceptCommand(String message, CallbackInfo callback) {
		if (Eye2FindClient.handleLegacyCommand(message)) {
			callback.cancel();
		}
	}
}
