package dev.eye2find.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ChatComponentsTest {
	@BeforeAll
	static void loadEnglishTranslations() throws IOException {
		Map<String, String> translations = new HashMap<>();
		try (InputStream stream = Files.newInputStream(
				Path.of("src/main/resources/assets/eye2find/lang/en_us.json"))) {
			Language.loadFromJson(stream, translations::put);
		}
		Language.inject(new Language() {
			@Override
			public String getOrDefault(String key, String fallback) {
				return translations.getOrDefault(key, fallback);
			}

			@Override
			public boolean has(String key) {
				return translations.containsKey(key);
			}

			@Override
			public boolean isDefaultRightToLeft() {
				return false;
			}

			@Override
			public FormattedCharSequence getVisualOrder(FormattedText text) {
				return FormattedCharSequence.forward(text.getString(), Style.EMPTY);
			}
		});
	}

	private static Component find(Component root, java.util.function.Predicate<Component> predicate) {
		if (predicate.test(root)) {
			return root;
		}
		if (root.getContents() instanceof TranslatableContents translatable) {
			for (Object argument : translatable.getArgs()) {
				if (argument instanceof Component child) {
					Component found = find(child, predicate);
					if (found != null) {
						return found;
					}
				}
			}
		}
		for (Component child : root.getSiblings()) {
			Component found = find(child, predicate);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	void estimateTextIsMinimalAndMarginIsRoundedUp() {
		assertEquals("[Eye2Find] Stronghold estimate — X 1584, Z -112 (±1 block).",
				ChatComponents.estimate(1584L, -112L, 0.2, "en_us").getString());
		assertEquals("[Eye2Find] Stronghold estimate — X 1584, Z -112 (±1 block).",
				ChatComponents.estimate(1584L, -112L, 1.0, "en_us").getString());
		assertEquals("[Eye2Find] Stronghold estimate — X 1584, Z -112 (±2 blocks).",
				ChatComponents.estimate(1584L, -112L, 1.01, "en_us").getString());
		assertEquals("[Eye2Find] Stronghold estimate — X 1584, Z -112 (±11 blocks).",
				ChatComponents.estimate(1584L, -112L, 10.3, "en_us").getString());
	}

	@Test
	void registeredLineIsTranslatedAndConcise() {
		assertEquals("[Eye2Find] Eye 2 registered — X 26, Z 28, angle 85°.",
				ChatComponents.registered(2, 26L, 28L, "85").getString());
		assertEquals("[Eye2Find] Eye 1 registered — X -2, Z 5, angle 126°.",
				ChatComponents.registered(1, -2L, 5L, "126").getString());
	}

	@Test
	void estimatedCoordinatesCopyAsSpaceSeparatedXAndZ() {
		MutableComponent estimate = ChatComponents.estimate(1584L, -112L, 0.6, "en_us");
		Component coordinates = find(estimate,
				child -> child.getStyle().getClickEvent() instanceof ClickEvent.CopyToClipboard);
		assertNotNull(coordinates);
		assertEquals("X 1584, Z -112", coordinates.getString());
		assertTrue(coordinates.getStyle().isUnderlined());
		ClickEvent.CopyToClipboard copy = assertInstanceOf(ClickEvent.CopyToClipboard.class,
				coordinates.getStyle().getClickEvent());
		assertEquals("1584 -112", copy.value());

		HoverEvent.ShowText showText = assertInstanceOf(HoverEvent.ShowText.class,
				coordinates.getStyle().getHoverEvent());
		assertEquals("Click to copy: 1584 -112", showText.value().getString());
	}

	@Test
	void onlyTheCoordinatesAreClickableNotTheMargin() {
		MutableComponent estimate = ChatComponents.estimate(1584L, -112L, 0.6, "en_us");
		Component margin = find(estimate, child -> child.getString().startsWith("±"));
		assertNotNull(margin);
		assertEquals("±1 block", margin.getString());
		assertNull(margin.getStyle().getClickEvent());
		assertNull(margin.getStyle().getHoverEvent());
	}

	@Test
	void countActionRunsTheTokenizedClientCommand() {
		MutableComponent action = ChatComponents.countAction(42, 3);

		assertEquals("[Count it]", action.getString());
		assertTrue(action.getStyle().isUnderlined());
		assertNotNull(action.getStyle().getColor());
		assertEquals(ChatFormatting.GREEN.getColor(), action.getStyle().getColor().getValue());

		ClickEvent.RunCommand run = assertInstanceOf(ClickEvent.RunCommand.class,
				action.getStyle().getClickEvent());
		assertEquals("/eye2find confirm 42", run.command());

		HoverEvent.ShowText showText = assertInstanceOf(HoverEvent.ShowText.class,
				action.getStyle().getHoverEvent());
		assertEquals("Count this throw as Eye 3", showText.value().getString());
	}

	@Test
	void prefixUsesAquaForTheTagAndTheRequestedBodyColour() {
		MutableComponent line = ChatComponents.prefix("hello", ChatFormatting.YELLOW);
		assertEquals("[Eye2Find] hello", line.getString());
		// The root literal is the "[Eye2Find] " tag; append() adds the body as its child.
		assertEquals(ChatFormatting.AQUA.getColor(), line.getStyle().getColor().getValue());
		Component body = line.getSiblings().stream()
				.filter(child -> child.getString().equals("hello")).findFirst().orElseThrow();
		assertEquals(ChatFormatting.YELLOW.getColor(), body.getStyle().getColor().getValue());
	}

	@Test
	void pluralCategoriesFollowEachLanguage() {
		assertEquals("one", ChatComponents.pluralCategory(1, "en_us"));
		assertEquals("other", ChatComponents.pluralCategory(0, "en_us"));
		assertEquals("other", ChatComponents.pluralCategory(2, "pt_br"));
		assertEquals("one", ChatComponents.pluralCategory(1, "es_es"));
		assertEquals("other", ChatComponents.pluralCategory(3, "zh_cn"));
		assertEquals("other", ChatComponents.pluralCategory(3, "ja_jp"));
		assertEquals("one", ChatComponents.pluralCategory(21, "ru_ru"));
		assertEquals("few", ChatComponents.pluralCategory(23, "ru_ru"));
		assertEquals("many", ChatComponents.pluralCategory(25, "ru_ru"));
		assertEquals("many", ChatComponents.pluralCategory(11, "ru_ru"));
		assertEquals("many", ChatComponents.pluralCategory(0, "ru_ru"));
	}

	@Test
	void englishMarginsUseSingularOnlyForOne() {
		assertEquals("±1 block", ChatComponents.marginComponent(0.1, "en_us").getString());
		assertEquals("±1 block", ChatComponents.marginComponent(1.0, "en_us").getString());
		assertEquals("±2 blocks", ChatComponents.marginComponent(1.1, "en_us").getString());
		assertEquals("±3 blocks", ChatComponents.marginComponent(3.0, "en_us").getString());
		assertEquals("±11 blocks", ChatComponents.marginComponent(10.2, "en_us").getString());
		assertFalse(ChatComponents.marginComponent(2.0, "en_us").getString().contains("block."));
	}
}
