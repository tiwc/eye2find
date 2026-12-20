package dev.eye2find.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import org.junit.jupiter.api.Test;

class ChatComponentsTest {
	@Test
	void estimateTextIsMinimalAndMarginIsRoundedUp() {
		assertEquals("[Eye2Find] Stronghold estimate — X 1584, Z -112 (±1 block).",
				ChatComponents.estimate(1584L, -112L, 0.2).getString());
		assertEquals("[Eye2Find] Stronghold estimate — X 1584, Z -112 (±1 block).",
				ChatComponents.estimate(1584L, -112L, 1.0).getString());
		assertEquals("[Eye2Find] Stronghold estimate — X 1584, Z -112 (±2 blocks).",
				ChatComponents.estimate(1584L, -112L, 1.01).getString());
		assertEquals("[Eye2Find] Stronghold estimate — X 1584, Z -112 (±11 blocks).",
				ChatComponents.estimate(1584L, -112L, 10.3).getString());
	}

	@Test
	void estimatedCoordinatesCopyAsSpaceSeparatedXAndZ() {
		MutableComponent estimate = ChatComponents.estimate(1584L, -112L, 0.6);
		Component coordinates = estimate.getSiblings().stream()
				.filter(child -> child.getString().startsWith("X "))
				.findFirst()
				.orElseThrow();

		assertEquals("X 1584, Z -112", coordinates.getString());
		assertTrue(coordinates.getStyle().isUnderlined());
		ClickEvent click = coordinates.getStyle().getClickEvent();
		ClickEvent.CopyToClipboard copy = assertInstanceOf(ClickEvent.CopyToClipboard.class, click);
		assertEquals("1584 -112", copy.value());

		HoverEvent hover = coordinates.getStyle().getHoverEvent();
		HoverEvent.ShowText showText = assertInstanceOf(HoverEvent.ShowText.class, hover);
		assertEquals("Click to copy: 1584 -112", showText.value().getString());
	}

	@Test
	void onlyTheCoordinatesAreClickableNotTheMargin() {
		MutableComponent estimate = ChatComponents.estimate(1584L, -112L, 0.6);
		Component margin = estimate.getSiblings().stream()
				.filter(child -> child.getString().contains("±"))
				.findFirst()
				.orElseThrow();

		assertEquals(" (±1 block).", margin.getString());
		assertTrue(margin.getStyle().getClickEvent() == null);
		assertTrue(margin.getStyle().getHoverEvent() == null);
	}

	@Test
	void countActionRunsTheTokenizedClientCommand() {
		MutableComponent action = ChatComponents.countAction(42, 3);

		assertEquals("[Count it]", action.getString());
		assertTrue(action.getStyle().isUnderlined());
		assertTrue(action.getStyle().getColor() != null);
		assertEquals(ChatFormatting.GREEN.getColor(), action.getStyle().getColor().getValue());

		ClickEvent click = action.getStyle().getClickEvent();
		ClickEvent.RunCommand run = assertInstanceOf(ClickEvent.RunCommand.class, click);
		assertEquals("/eye2find confirm 42", run.command());

		HoverEvent hover = action.getStyle().getHoverEvent();
		HoverEvent.ShowText showText = assertInstanceOf(HoverEvent.ShowText.class, hover);
		assertEquals("Count this throw as Eye 3", showText.value().getString());
	}

	@Test
	void prefixUsesAquaForTheTagAndTheRequestedBodyColour() {
		MutableComponent line = ChatComponents.prefix("hello", ChatFormatting.YELLOW);
		assertEquals("[Eye2Find] hello", line.getString());
		// The root literal is the "[Eye2Find] " tag; append() adds the body as its child.
		assertEquals(ChatFormatting.AQUA.getColor(), line.getStyle().getColor().getValue());
		Component body = line.getSiblings().stream().filter(c -> c.getString().equals("hello")).findFirst().orElseThrow();
		assertEquals(ChatFormatting.YELLOW.getColor(), body.getStyle().getColor().getValue());
	}
}
