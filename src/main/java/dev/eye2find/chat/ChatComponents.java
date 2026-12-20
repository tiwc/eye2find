package dev.eye2find.chat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/**
 * Builds the clickable chat components used by Eye2Find.
 *
 * <p>Kept separate from the client event code so the exact chat text, click actions and
 * clipboard payloads can be unit-tested without starting Minecraft.
 */
public final class ChatComponents {
	public static final String PREFIX = "[Eye2Find] ";

	private ChatComponents() {
	}

	/** Aqua {@code [Eye2Find] } prefix followed by a body in the requested colour. */
	public static MutableComponent prefix(String body, ChatFormatting color) {
		return Component.literal(PREFIX).withStyle(ChatFormatting.AQUA)
				.append(Component.literal(body).withStyle(color));
	}

	/**
	 * The estimate line. The coordinate pair is underlined, shows a copy hint on hover,
	 * and copies {@code "<x> <z>"} when clicked. The margin is rounded up to a whole block.
	 */
	public static MutableComponent estimate(long x, long z, double errorBlocks) {
		String copyText = x + " " + z;
		MutableComponent coordinates = Component.literal("X " + x + ", Z " + z).withStyle(style -> style
				.withColor(ChatFormatting.GOLD)
				.withUnderlined(true)
				.withClickEvent(new ClickEvent.CopyToClipboard(copyText))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to copy: " + copyText))));
		long margin = Math.max(1L, (long) Math.ceil(errorBlocks));
		return prefix("Stronghold estimate — ", ChatFormatting.GOLD)
				.append(coordinates)
				.append(Component.literal(" (±" + margin + (margin == 1L ? " block" : " blocks") + ").")
						.withStyle(ChatFormatting.GOLD));
	}

	/**
	 * The clickable {@code [Count it]} action for a too-close throw. Clicking runs
	 * {@code /eye2find confirm <token>}, which is handled by Fabric's client-command path.
	 */
	public static MutableComponent countAction(int token, int nextEyeNumber) {
		return Component.literal("[Count it]").withStyle(style -> style
				.withColor(ChatFormatting.GREEN)
				.withUnderlined(true)
				.withClickEvent(new ClickEvent.RunCommand("/eye2find confirm " + token))
				.withHoverEvent(new HoverEvent.ShowText(
						Component.literal("Count this throw as Eye " + nextEyeNumber))));
	}
}
