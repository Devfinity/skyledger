package com.skyledger.core;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Client entry point: builds the app, registers the keybind and the {@code /skyledger} command,
 * and opens the dashboard.
 *
 * <p>The key and the command only set a flag. The dashboard is opened from the next client tick, so a
 * chat screen that is still closing cannot replace it. All fields are touched only on the
 * client thread.
 */
public final class SkyLedgerClient implements ClientModInitializer {

	public static final String MOD_ID = "skyledger";

	private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private SkyLedgerApp app;
	private KeyMapping openKey;
	private boolean openRequested;

	@Override
	public void onInitializeClient() {
		Path dataDirectory = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
		this.app = SkyLedgerApp.create(dataDirectory);

		registerKeybind();
		registerCommand();
		ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);

		LOGGER.info("SkyLedger initialised. Data directory: {}", dataDirectory);
	}

	private void registerKeybind() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		this.openKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.skyledger.open", InputConstants.Type.KEYSYM, InputConstants.KEY_K, category));
	}

	private void registerCommand() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
				dispatcher.register(ClientCommands.literal("skyledger").executes(context -> {
					this.openRequested = true;
					return 1;
				})));
	}

	private void onClientTick(Minecraft client) {
		while (openKey.consumeClick()) {
			openRequested = true;
		}

		if (openRequested) {
			openRequested = false;
			client.gui.setScreen(app.createDashboard(null));
		}
	}
}
