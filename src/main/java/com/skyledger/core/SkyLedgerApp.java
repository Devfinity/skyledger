package com.skyledger.core;

import com.skyledger.api.HypixelApi;
import com.skyledger.api.JavaHttpSource;
import com.skyledger.catalog.CatalogData;
import com.skyledger.catalog.CatalogService;
import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.CoinFormat;
import com.skyledger.common.CompletionListener;
import com.skyledger.history.HistoryData;
import com.skyledger.history.HistoryService;
import com.skyledger.ui.history.HistoryScreen;
import com.skyledger.lists.ListService;
import com.skyledger.lists.ListsData;
import com.skyledger.pricing.BazaarModeSetting;
import com.skyledger.pricing.CachedPriceService;
import com.skyledger.pricing.PriceCacheData;
import com.skyledger.pricing.PriceService;
import com.skyledger.recipes.JavaArchiveFetcher;
import com.skyledger.recipes.NeuRecipeSource;
import com.skyledger.recipes.RecipeData;
import com.skyledger.recipes.RecipeService;
import com.skyledger.sidequests.SidequestService;
import com.skyledger.sidequests.SidequestsData;
import com.skyledger.storage.AsyncSaver;
import com.skyledger.storage.JsonFileStore;
import com.skyledger.ui.MainMenuScreen;
import com.skyledger.ui.MenuEntry;
import com.skyledger.ui.lists.ListsScreen;
import com.skyledger.ui.sidequests.SidequestsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Wires SkyLedger together. This is the only place where services are constructed; each one
 * receives its dependencies through its constructor (there is no global registry).
 *
 * <p>Phase 3 adds real prices (Bazaar and auction house) and the item catalog; Phase 4 adds sidequests; Phase 6 adds the goal history; Phase 5 adds recipes (reached from the crafting table button on list and sidequest items). Later phases add services here, in
 * dependency order, and add entries to the menu.
 */
public final class SkyLedgerApp {

	private static final Logger LOGGER = LoggerFactory.getLogger("skyledger/app");
	private static final String USER_AGENT = "SkyLedger-Fabric-Mod/0.1 (client-side)";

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

		// Writes are queued on background threads; the shutdown hook makes sure the last ones finish on exit.
		AsyncSaver<SkyLedgerConfig> configSaver = new AsyncSaver<>(configStore, "skyledger-config-saver");
		BazaarModeSetting bazaarMode = new BazaarModeSetting(config.getBazaarMode(), mode -> {
			config.setBazaarMode(mode);
			// A config written by a newer version is never overwritten.
			if (config.getSchemaVersion() <= SkyLedgerConfig.CURRENT_SCHEMA_VERSION) {
				configSaver.save(config);
			}
		});

		// All network work runs on these two daemon threads, never on the client thread.
		ExecutorService priceWorker = daemonExecutor("skyledger-prices");
		ExecutorService catalogWorker = daemonExecutor("skyledger-catalog");
		HypixelApi api = new HypixelApi(new JavaHttpSource(USER_AGENT));

		JsonFileStore<CatalogData> catalogStore =
				new JsonFileStore<>(dataDirectory.resolve("items.json"), CatalogData.class, CatalogData::new);
		AsyncSaver<CatalogData> catalogSaver = new AsyncSaver<>(catalogStore, "skyledger-items-saver");
		CatalogService catalog = new CatalogService(api, catalogStore.load(), catalogSaver, catalogWorker, clock);

		JsonFileStore<PriceCacheData> priceStore =
				new JsonFileStore<>(dataDirectory.resolve("prices.json"), PriceCacheData.class, PriceCacheData::new);
		AsyncSaver<PriceCacheData> priceSaver = new AsyncSaver<>(priceStore, "skyledger-prices-saver");
		PriceService prices = new CachedPriceService(api, priceStore.load(), priceSaver, bazaarMode,
				priceWorker, clock, CachedPriceService.Timings.defaults(), catalog::addDiscovered);

		// The catalog ranks unpriced items last; it learns what is priced from the price service.
		catalog.setPricedCheck(id -> prices.lookup(id).hasPrice());

		JsonFileStore<ListsData> listsStore =
				new JsonFileStore<>(dataDirectory.resolve("lists.json"), ListsData.class, ListsData::new);
		AsyncSaver<ListsData> listsSaver = new AsyncSaver<>(listsStore, "skyledger-lists-saver");

		JsonFileStore<SidequestsData> sidequestsStore =
				new JsonFileStore<>(dataDirectory.resolve("sidequests.json"), SidequestsData.class, SidequestsData::new);
		AsyncSaver<SidequestsData> sidequestsSaver = new AsyncSaver<>(sidequestsStore, "skyledger-sidequests-saver");

		ExecutorService recipeWorker = daemonExecutor("skyledger-recipes");
		JsonFileStore<RecipeData> recipeStore =
				new JsonFileStore<>(dataDirectory.resolve("recipes.json"), RecipeData.class, RecipeData::new);
		AsyncSaver<RecipeData> recipeSaver = new AsyncSaver<>(recipeStore, "skyledger-recipes-saver");

		JsonFileStore<HistoryData> historyStore =
				new JsonFileStore<>(dataDirectory.resolve("history.json"), HistoryData.class, HistoryData::new);
		AsyncSaver<HistoryData> historySaver = new AsyncSaver<>(historyStore, "skyledger-history-saver");

		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			priceWorker.shutdownNow();
			recipeWorker.shutdownNow();
			recipeSaver.close();
			catalogWorker.shutdownNow();
			listsSaver.close();
			sidequestsSaver.close();
			historySaver.close();
			priceSaver.close();
			catalogSaver.close();
			configSaver.close();
		}, "skyledger-shutdown"));

		// A completed goal goes into the history first. If that fails (for example a history file from a newer
		// version), the exception keeps the goal active. The log line is only written after a successful record.
		HistoryService history = new HistoryService(historyStore.load(), historySaver, clock);
		CompletionListener completionListener = snapshot -> {
			history.onGoalCompleted(snapshot);
			LOGGER.info("Goal completed: '{}' ({} days, {} coins, {} unpriced items)",
					snapshot.name(), snapshot.daysTaken(), CoinFormat.format(snapshot.totalCoins()), snapshot.unpricedItems());
		};

		ListService lists = new ListService(listsStore.load(), listsSaver, prices, completionListener, clock);

		SidequestService sidequests = new SidequestService(sidequestsStore.load(), sidequestsSaver, prices, lists,
				completionListener, clock);

		NeuRecipeSource recipeSource = new NeuRecipeSource(new JavaArchiveFetcher(USER_AGENT), NeuRecipeSource.ARCHIVE_URL,
				recipeStore.load(), recipeSaver, recipeWorker, clock);
		RecipeService recipes = new RecipeService(recipeSource, prices, catalog);

		return new SkyLedgerApp(config, buildMenu(lists, sidequests, recipes, history, catalog));
	}

	public SkyLedgerConfig config() {
		return config;
	}

	/** Creates the main menu. Pass {@code null} as parent to close back to the game. */
	public Screen createMainMenu(Screen parent) {
		return new MainMenuScreen(parent, menuEntries);
	}

	private static List<MenuEntry> buildMenu(ListService lists, SidequestService sidequests, RecipeService recipes, HistoryService history, ItemCatalog catalog) {
		return List.of(
				MenuEntry.available(Component.translatable("skyledger.menu.lists"), parent -> new ListsScreen(parent, lists, catalog, recipes)),
				MenuEntry.available(Component.translatable("skyledger.menu.sidequests"), parent -> new SidequestsScreen(parent, sidequests, catalog, recipes)),
				MenuEntry.available(Component.translatable("skyledger.menu.history"), parent -> new HistoryScreen(parent, history)),
				MenuEntry.planned(Component.translatable("skyledger.menu.dashboard"))
		);
	}

	private static ExecutorService daemonExecutor(String name) {
		return Executors.newSingleThreadExecutor(runnable -> {
			Thread thread = new Thread(runnable, name);
			thread.setDaemon(true);
			return thread;
		});
	}
}
