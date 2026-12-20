package dev.eye2find.chat;

import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/**
 * Builds the clickable and localized chat components used by Eye2Find.
 *
 * <p>Kept separate from the client event code so the chat text, click actions, clipboard
 * payloads and plural selection can be unit-tested without starting Minecraft.
 */
public final class ChatComponents {
	public static final String PREFIX = "[Eye2Find] ";

	private ChatComponents() {
	}

	/** Aqua {@code [Eye2Find] } prefix followed by a literal body in the requested colour. */
	public static MutableComponent prefix(String body, ChatFormatting color) {
		return prefix(Component.literal(body), color);
	}

	/** Aqua {@code [Eye2Find] } prefix followed by a translated/component body. */
	public static MutableComponent prefix(Component body, ChatFormatting color) {
		return Component.literal(PREFIX).withStyle(ChatFormatting.AQUA)
				.append(body.copy().withStyle(color));
	}

	/** A prefixed, translated chat line. */
	public static MutableComponent line(ChatFormatting color, String translationKey, Object... args) {
		return prefix(Component.translatable(translationKey, args), color);
	}

	/** The per-eye registration line shown after an eye has been accepted. */
	public static MutableComponent registered(int number, long x, long z, String angle) {
		return line(ChatFormatting.AQUA, "eye2find.chat.registered", number, x, z, angle);
	}

	/**
	 * The estimate line. The coordinate pair is underlined, shows a copy hint on hover,
	 * and copies {@code "<x> <z>"} when clicked. The margin is rounded up to a whole block.
	 */
	public static MutableComponent estimate(long x, long z, double errorBlocks, String languageCode) {
		String copyText = x + " " + z;
		MutableComponent coordinates = Component.translatable("eye2find.chat.coords", x, z).withStyle(style -> style
				.withColor(ChatFormatting.GOLD)
				.withUnderlined(true)
				.withClickEvent(new ClickEvent.CopyToClipboard(copyText))
				.withHoverEvent(new HoverEvent.ShowText(
						Component.translatable("eye2find.chat.copy_hover", copyText))));
		MutableComponent margin = marginComponent(errorBlocks, languageCode);
		return prefix(Component.translatable("eye2find.chat.estimate", coordinates, margin), ChatFormatting.GOLD);
	}

	/**
	 * The {@code ±N block(s)} text with locale-appropriate plural forms. The chosen key is
	 * one of {@code eye2find.chat.margin.one|few|many|other}; every locale falls back to
	 * {@code en_us} for any category it does not define.
	 */
	public static MutableComponent marginComponent(double errorBlocks, String languageCode) {
		long margin = Math.max(1L, (long) Math.ceil(errorBlocks));
		String category = pluralCategory((int) margin, languageCode);
		return Component.translatable("eye2find.chat.margin." + category, margin);
	}

	/**
	 * The clickable {@code [Count it]} action for a too-close throw. Clicking runs
	 * {@code /eye2find confirm <token>}, which is handled by Fabric's client-command path.
	 */
	public static MutableComponent countAction(int token, int nextEyeNumber) {
		return Component.translatable("eye2find.chat.count_it").withStyle(style -> style
				.withColor(ChatFormatting.GREEN)
				.withUnderlined(true)
				.withClickEvent(new ClickEvent.RunCommand("/eye2find confirm " + token))
				.withHoverEvent(new HoverEvent.ShowText(
						Component.translatable("eye2find.chat.count_it.hover", nextEyeNumber))));
	}

	/**
	 * Picks a CLDR-style plural category for the locales Eye2Find ships. Chinese and
	 * Japanese use {@code other}; Russian uses one/few/many; the rest use one/other.
	 */
	static String pluralCategory(int count, String languageCode) {
		String language = languageCode == null ? "en_us" : languageCode.toLowerCase(Locale.ROOT);
		if (language.startsWith("ru")) {
			int mod10 = count % 10;
			int mod100 = count % 100;
			if (mod10 == 1 && mod100 != 11) {
				return "one";
			}
			if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) {
				return "few";
			}
			return "many";
		}
		if (language.startsWith("ja") || language.startsWith("zh")) {
			return "other";
		}
		return count == 1 ? "one" : "other";
	}
}
