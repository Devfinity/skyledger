package com.skyledger.core;

import com.skyledger.common.CoinFormat;
import com.skyledger.common.CompletionListener;
import com.skyledger.lists.ListService;
import com.skyledger.lists.ListsData;
import com.skyledger.pricing.PlaceholderPriceService;
import com.skyledger.pricing.PriceService;
import com.skyledger.storage.AsyncSaver;
import com.skyledger.storage.JsonFileStore;
import com.skyledger.ui.MainMenuScreen;
import com.skyledger.ui.MenuEntry;
import com.skyledger.ui.lists.ListsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

/**
 * Wires SkyLedger together. This is the only place where services are constructed; each one
 * receives its dependencies through its constructor (there is no global registry).
 *
 * <p>Phase 2 adds priority lists with placeholder prices. Later phases add services here, in
 * dependency order, and add entries to the menu.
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

		SkyLedgerConfig config = configStore.load();

		// Decided after loading: a corrupt config is moved aside by load(), so the file is missing
		// again here and gets rewritten with defaults. A config from a newer version is never touched.
		if (config.getSchemaVersion() > SkyLedgerConfig.CURRENT_SCHEMA_VERSION) {
			LOGGER.warn("config.json has schema version {} but this build only understands up to {}; it will not be modified",
					config.getSchemaVersion(), SkyLedgerConfig.CURRENT_SCHEMA_VERSION);
		} else if (!Files.exists(configFile)) {
			try {
				configStore.save(config);
			} catch (IOException e) {
				LOGGER.error("Could not write the default config to {}", configFile, e);
			}
		}

		if (config.isDebugLogging()) {
			LOGGER.info("Debug logging is enabled in config.json");
		}

		Clock clock = Clock.systemDefaultZone();
		PriceService prices = new PlaceholderPriceService(clock);

		JsonFileStore<ListsData> listsStore =
				new JsonFileStore<>(dataDirectory.resolve("lists.json"), ListsData.class, ListsData::new);
		AsyncSaver<ListsData> listsSaver = new AsyncSaver<>(listsStore, "skyledger-lists-saver");
		// Writes are queued on a background thread; this makes sure the last one finishes on exit.
		Runtime.getRuntime().addShutdownHook(new Thread(listsSaver::close, "skyledger-shutdown"));

		// Phase 6 replaces this with the goal history. Until then a completed goal is only logged.
		CompletionListener completionListener = snapshot -> LOGGER.info(
				"Goal completed: '{}' ({} days, {} coins, {} unpriced items)",
				snapshot.name(), snapshot.daysTaken(), CoinFormat.format(snapshot.totalCoins()), snapshot.unpricedItems());

		ListService lists = new ListService(listsStore.load(), listsSaver, prices, completionListener, clock);

		return new SkyLedgerApp(config, buildMenu(lists));
	}

	public SkyLedgerConfig config() {
		return config;
	}

	/** Creates the main menu. Pass {@code null} as parent to close back to the game. */
	public Screen createMainMenu(Screen parent) {
		return new MainMenuScreen(parent, menuEntries);
	}

	private static List<MenuEntry> buildMenu(ListService lists) {
		return List.of(
				MenuEntry.available(Component.translatable("skyledger.menu.lists"), parent -> new ListsScreen(parent, lists)),
				MenuEntry.planned(Component.translatable("skyledger.menu.sidequests")),
				MenuEntry.planned(Component.translatable("skyledger.menu.recipes")),
				MenuEntry.planned(Component.translatable("skyledger.menu.history")),
				MenuEntry.planned(Component.translatable("skyledger.menu.dashboard"))
		);
	}
}
