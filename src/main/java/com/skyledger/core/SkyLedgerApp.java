package com.skyledger.core;

import com.skyledger.storage.JsonFileStore;
import com.skyledger.ui.MainMenuScreen;
import com.skyledger.ui.MenuEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Wires SkyLedger together. This is the only place where services are constructed; each one
 * receives its dependencies through its constructor (there is no global registry).
 *
 * <p>Phase 1 only has configuration and the main menu. Later phases add services here, in
 * dependency order, and add entries to {@link #buildMenu()}.
 */
public final class SkyLedgerApp {

	private static final Logger LOGGER = LoggerFactory.getLogger("skyledger/app");

	private final SkyLedgerConfig config;
	private final List<MenuEntry> menuEntries;

	private SkyLedgerApp(SkyLedgerConfig config, List<MenuEntry> menuEntries) {
		this.config = config;
		this.menuEntries = menuEntries;
	}

	/**
	 * Builds the application. Reads one small config file from disk, which is acceptable at startup;
	 * later phases must do their file and network work on a background thread.
	 *
	 * @param dataDirectory directory for all SkyLedger files, created if missing
	 */
	public static SkyLedgerApp create(Path dataDirectory) {
		Path configFile = dataDirectory.resolve("config.json");
		JsonFileStore<SkyLedgerConfig> configStore =
				new JsonFileStore<>(configFile, SkyLedgerConfig.class, SkyLedgerConfig::new);

		boolean firstRun = !Files.exists(configFile);
		SkyLedgerConfig config = configStore.load();

		if (config.getSchemaVersion() > SkyLedgerConfig.CURRENT_SCHEMA_VERSION) {
			LOGGER.warn("config.json has schema version {} but this build only understands up to {}; it will not be modified",
					config.getSchemaVersion(), SkyLedgerConfig.CURRENT_SCHEMA_VERSION);
		} else if (firstRun) {
			try {
				configStore.save(config);
			} catch (IOException e) {
				LOGGER.error("Could not write the default config to {}", configFile, e);
			}
		}

		if (config.isDebugLogging()) {
			LOGGER.info("Debug logging is enabled in config.json");
		}

		return new SkyLedgerApp(config, buildMenu());
	}

	public SkyLedgerConfig config() {
		return config;
	}

	/** Creates the main menu. Pass {@code null} as parent to close back to the game. */
	public Screen createMainMenu(Screen parent) {
		return new MainMenuScreen(parent, menuEntries);
	}

	private static List<MenuEntry> buildMenu() {
		return List.of(
				MenuEntry.planned(Component.translatable("skyledger.menu.lists")),
				MenuEntry.planned(Component.translatable("skyledger.menu.sidequests")),
				MenuEntry.planned(Component.translatable("skyledger.menu.recipes")),
				MenuEntry.planned(Component.translatable("skyledger.menu.history")),
				MenuEntry.planned(Component.translatable("skyledger.menu.dashboard"))
		);
	}
}
