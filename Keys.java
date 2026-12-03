package com.paymentqueue;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/** Key bindings. Rebind them in Options > Controls > Key Binds under "Payment Queue". */
public final class Keys {
	private static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath(PaymentQueueMod.MOD_ID, "main"));

	public static final KeyMapping NEXT = register("next", GLFW.GLFW_KEY_RIGHT_BRACKET);
	public static final KeyMapping PREVIOUS = register("previous", GLFW.GLFW_KEY_LEFT_BRACKET);
	public static final KeyMapping SETTINGS = register("settings", GLFW.GLFW_KEY_BACKSLASH);
	public static final KeyMapping CLEAR = register("clear", GLFW.GLFW_KEY_UNKNOWN);
	public static final KeyMapping TOGGLE_QUEUE = register("toggle_queue", GLFW.GLFW_KEY_UNKNOWN);
	public static final KeyMapping RESET_SESSION = register("reset_session", GLFW.GLFW_KEY_UNKNOWN);

	private Keys() {
	}

	private static KeyMapping register(String name, int defaultKey) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key." + PaymentQueueMod.MOD_ID + "." + name,
				InputConstants.Type.KEYSYM,
				defaultKey,
				CATEGORY));
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Keys::tick);
	}

	private static void tick(Minecraft client) {
		while (NEXT.consumeClick()) {
			Tracker.next();
		}
		while (PREVIOUS.consumeClick()) {
			Tracker.previous();
		}
		while (CLEAR.consumeClick()) {
			Tracker.clearQueue();
		}
		while (RESET_SESSION.consumeClick()) {
			Tracker.resetSession();
		}
		while (TOGGLE_QUEUE.consumeClick()) {
			Config.get().queue.enabled = !Config.get().queue.enabled;
			Config.save();
		}
		while (SETTINGS.consumeClick()) {
			client.setScreen(new SettingsScreen(null));
		}
	}
}
