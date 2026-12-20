package dev.eye2find.chat;

import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;

/**
 * Builds the clickable and localized chat components used by Eye2Find.
 *
 * <p>Kept separate from the client event code so the chat text, click actions, clipboard
 * payloads, coordinate formatting and plural selection can be unit-tested without starting
 * Minecraft.
 */
public final class ChatComponents {
	public static final String PREFIX = "[Eye2Find] ";

	private ChatComponents() {
	}

	/** Version-neutral literal/translatable constructors (1.16 uses TextComponent/TranslatableComponent). */
	public static MutableComponent text(String value) {
		return new TextComponent(value);
	}

	public static MutableComponent translate(String key, Object... args) {
		return new TranslatableComponent(key, args);
	}

	/** Display options for coordinate-bearing messages. */
	public static final class Display {
		private final boolean showNether;
		private final double netherDivisor;
		private final int precision;
		private final boolean clickToCopy;

		public Display(boolean showNether, double netherDivisor, int precision, boolean clickToCopy) {
			this.showNether = showNether;
			this.netherDivisor = netherDivisor;
			this.precision = precision;
			this.clickToCopy = clickToCopy;
		}

		public boolean showNether() {
			return this.showNether;
		}

		public double netherDivisor() {
			return this.netherDivisor;
		}

		public int precision() {
			return this.precision;
		}

		public boolean clickToCopy() {
			return this.clickToCopy;
		}

		/** Old behaviour: rounded whole-block coordinates, no Nether line, clickable. */
		public static Display defaults() {
			return new Display(false, 8.0, 0, true);
		}
	}

	/** Aqua {@code [Eye2Find] } prefix followed by a literal body in the requested colour. */
	public static MutableComponent prefix(String body, ChatFormatting color) {
		return prefix(text(body), color);
	}

	/** Aqua {@code [Eye2Find] } prefix followed by a translated/component body. */
	public static MutableComponent prefix(Component body, ChatFormatting color) {
		return text(PREFIX).withStyle(ChatFormatting.AQUA)
				.append(body.copy().withStyle(color));
	}

	/** A prefixed, translated chat line. */
	public static MutableComponent line(ChatFormatting color, String translationKey, Object... args) {
		return prefix(translate(translationKey, args), color);
	}

	/** The per-eye registration line shown after an eye has been accepted. */
	public static MutableComponent registered(int number, long x, long z, String angle) {
		return line(ChatFormatting.AQUA, "eye2find.chat.registered", number, x, z, angle);
	}

	/** Registration line with already-formatted coordinate strings. */
	public static MutableComponent registered(int number, String x, String z, String angle) {
		return line(ChatFormatting.AQUA, "eye2find.chat.registered", number, x, z, angle);
	}

	/** Backwards-compatible estimate: defaults, no Nether line. */
	public static MutableComponent estimate(long x, long z, double errorBlocks, String languageCode) {
		return estimate((double) x, (double) z, errorBlocks, languageCode, Display.defaults());
	}

	/**
	 * The estimate line. Coordinate pairs are underlined and clickable unless the display
	 * options disable copying. With Nether display enabled, a clickable Nether pair is
	 * appended to the same message.
	 */
	public static MutableComponent estimate(double x, double z, double errorBlocks, String languageCode,
			Display display) {
		MutableComponent coordinates = coordinateComponent(x, z, display, languageCode);
		MutableComponent margin = marginComponent(errorBlocks, languageCode);
		if (display.showNether()) {
			double divisor = display.netherDivisor();
			MutableComponent nether = coordinateComponent(x / divisor, z / divisor, display, languageCode);
			return prefix(translate("eye2find.chat.estimate.with_nether",
					coordinates, margin, nether), ChatFormatting.GOLD);
		}
		return prefix(translate("eye2find.chat.estimate", coordinates, margin), ChatFormatting.GOLD);
	}

	private static MutableComponent coordinateComponent(double x, double z, Display display, String languageCode) {
		String xText = formatCoordinate(x, display.precision());
		String zText = formatCoordinate(z, display.precision());
		MutableComponent coordinates = translate("eye2find.chat.coords", xText, zText);
		if (!display.clickToCopy()) {
			return coordinates.withStyle(ChatFormatting.GOLD);
		}
		String copyText = xText + " " + zText;
		return coordinates.withStyle(style -> style
				.withColor(ChatFormatting.GOLD)
				.applyFormat(ChatFormatting.UNDERLINE)
				.withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, copyText))
				.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
						translate("eye2find.chat.copy_hover", copyText))));
	}

	/**
	 * Formats a coordinate using the configured number of decimal places (0-2). Rounds via
	 * {@link Math#round} so negative values behave symmetrically, and never displays
	 * {@code -0}.
	 */
	public static String formatCoordinate(double value, int precision) {
		int places = Math.max(0, Math.min(2, precision));
		if (places == 0) {
			return Long.toString(Math.round(value));
		}
		double factor = places == 1 ? 10.0 : 100.0;
		double rounded = Math.round(value * factor) / factor;
		if (rounded == 0.0) {
			rounded = 0.0;
		}
		return String.format(Locale.ROOT, places == 1 ? "%.1f" : "%.2f", rounded);
	}

	/**
	 * The {@code ±N block(s)} text with locale-appropriate plural forms. The chosen key is
	 * one of {@code eye2find.chat.margin.one|few|many|other}; every locale falls back to
	 * {@code en_us} for any category it does not define.
	 */
	public static MutableComponent marginComponent(double errorBlocks, String languageCode) {
		long margin = Math.max(1L, (long) Math.ceil(errorBlocks));
		String category = pluralCategory((int) margin, languageCode);
		return translate("eye2find.chat.margin." + category, margin);
	}

	/**
	 * The clickable {@code [Count it]} action for a too-close throw. Clicking runs
	 * {@code /eye2find confirm <token>}, which is handled by Fabric's client-command path.
	 */
	public static MutableComponent countAction(int token, int nextEyeNumber) {
		return translate("eye2find.chat.count_it").withStyle(style -> style
				.withColor(ChatFormatting.GREEN)
				.applyFormat(ChatFormatting.UNDERLINE)
				.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/eye2find confirm " + token))
				.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
						translate("eye2find.chat.count_it.hover", nextEyeNumber))));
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
