package com.paymentqueue;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

import java.nio.file.Path;

/** Client-side only. Reads chat, tracks /pay payments and draws the session bar and the payment queue. */
public final class PaymentQueueMod implements ClientModInitializer {
	public static final String MOD_ID = "paymentqueue";

	@Override
	public void onInitializeClient() {
		Path configDir = FabricLoader.getInstance().getConfigDir();
		Config.load(configDir);
		Tracker.init(configDir);
		Keys.init();

		// Server messages (like "Steve paid you $5") arrive as game messages. Action-bar text is ignored.
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) {
				Tracker.onMessage(message.getString());
			}
		});

		// Player chat is only used for the Debug tab (see Tracker.onPlayerChatLine), never for counting payments.
		ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) ->
				Tracker.onPlayerChatLine(message.getString()));

		HudElementRegistry.attachElementBefore(
				VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath(MOD_ID, "overlay"),
				(graphics, deltaTracker) -> Hud.render(graphics));
	}
}
