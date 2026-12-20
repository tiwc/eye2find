package dev.eye2find.client;

import net.minecraft.network.chat.Component;

/**
 * Minimal feedback sink for client commands. Fabric's command source adapts to this, and
 * the 1.16.1 branch uses a local chat-message implementation.
 */
@FunctionalInterface
public interface CommandFeedback {
	void send(Component message);
}
