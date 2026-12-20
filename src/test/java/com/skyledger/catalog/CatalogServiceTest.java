package com.skyledger.catalog;

import com.skyledger.common.ItemInfo;

import com.skyledger.api.FakeHttp;
import com.skyledger.api.HypixelApi;
import com.skyledger.pricing.MutableClock;
import com.skyledger.storage.AsyncSaver;
import com.skyledger.storage.JsonFileStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogServiceTest {

	private static final String ITEMS = "{\"success\":true,\"items\":["
			+ "{\"id\":\"HYPERION\",\"name\":\"Hyperion\"},"
			+ "{\"id\":\"ENCHANTED_DIAMOND\",\"name\":\"Enchanted Diamond\"},"
			+ "{\"id\":\"ENCHANTED_DIAMOND_BLOCK\",\"name\":\"Enchanted Diamond Block\"},"
			+ "{\"id\":\"DIAMOND\",\"name\":\"Diamond\"},"
			+ "{\"id\":\"BLUE_DIAMOND_RING\",\"name\":\"Blue Diamond Ring\"},"
			+ "{\"id\":\"SPONGE\",\"name\":\"Sponge\"}]}";

	@TempDir
	Path dir;

	private final FakeHttp http = new FakeHttp();
	private final MutableClock clock = new MutableClock();
	private AsyncSaver<CatalogData> saver;

	@AfterEach
	void close() {
		if (saver != null) {
			saver.close();
		}
	}

	private CatalogService create(CatalogData stored) {
		JsonFileStore<CatalogData> store = new JsonFileStore<>(dir.resolve("items.json"), CatalogData.class, CatalogData::new);
		saver = new AsyncSaver<>(store, "test");
		return new CatalogService(new HypixelApi(http), stored, saver, Runnable::run, clock);
	}

	@Test
	void downloadsOnceAndSearchesRankedBestFirst() throws Exception {
		http.answers.put("/resources/skyblock/items", ITEMS);
		CatalogService catalog = create(new CatalogData());
		assertFalse(catalog.isLoaded());
		catalog.requestLoadIfNeeded();
		assertTrue(catalog.isLoaded());

		List<ItemInfo> found = catalog.search("diamond", 10);
		assertEquals("Diamond", found.get(0).name());
		assertEquals(4, found.size());
		assertEquals("Enchanted Diamond", catalog.search("enchanted diamond", 10).get(0).name());
		assertEquals("Enchanted Diamond", catalog.search("  ENCHANTED   diamond ", 1).get(0).name());
		assertEquals(1, catalog.search("blue ring", 10).size());
		assertTrue(catalog.search("zzz", 10).isEmpty());
		assertEquals("SPONGE", catalog.search("sponge", 5).get(0).id());
		assertEquals("HYPERION", catalog.search("hyperion", 5).get(0).id());
		assertEquals("Diamond", catalog.find("DIAMOND").get().name());

		catalog.requestLoadIfNeeded();
		assertEquals(1, http.countContaining("/items"));
		saver.close();
		assertTrue(Files.exists(dir.resolve("items.json")));
	}

	@Test
	void savedListIsUsedWithoutDownloadUntilItIsAWeekOld() throws Exception {
		http.answers.put("/resources/skyblock/items", ITEMS);
		CatalogService first = create(new CatalogData());
		first.requestLoadIfNeeded();
		saver.close();

		JsonFileStore<CatalogData> store = new JsonFileStore<>(dir.resolve("items.json"), CatalogData.class, CatalogData::new);
		CatalogService second = create(store.load());
		assertTrue(second.isLoaded());
		second.requestLoadIfNeeded();
		assertEquals(1, http.countContaining("/items"));

		clock.advance(Duration.ofDays(8));
		second.requestLoadIfNeeded();
		assertEquals(2, http.countContaining("/items"));
	}

	@Test
	void failedDownloadKeepsOldListAndRetriesLater() {
		http.answers.put("/resources/skyblock/items", null);
		CatalogService catalog = create(new CatalogData());
		catalog.requestLoadIfNeeded();
		assertFalse(catalog.isLoaded());
		assertTrue(catalog.lastError().isPresent());

		catalog.requestLoadIfNeeded();
		assertEquals(1, http.countContaining("/items"));
		clock.advance(Duration.ofMinutes(6));
		http.answers.put("/resources/skyblock/items", ITEMS);
		catalog.requestLoadIfNeeded();
		assertTrue(catalog.isLoaded());
		assertFalse(catalog.lastError().isPresent());
	}

	private static final List<ItemInfo> FOUND = List.of(
			new ItemInfo("ENCHANTMENT_ULTIMATE_LEGION_1", "Ultimate Legion I (Enchanted Book)", "ENCHANTED_BOOK"),
			new ItemInfo("ENCHANTMENT_LEGION_5", "Legion V (Enchanted Book)", "ENCHANTED_BOOK"),
			new ItemInfo("PET_PENGUIN_LEGENDARY", "Penguin (Legendary Pet, level 1 only)", "SKULL_ITEM"),
			new ItemInfo("PET_PENGUIN_EPIC", "Penguin (Epic Pet, level 1 only)", "SKULL_ITEM"),
			new ItemInfo("HYPERION", "Hyperion copy", null));

	@Test
	void discoveredItemsAreSearchableAndKnownIdsAreIgnored() {
		http.answers.put("/resources/skyblock/items", ITEMS);
		CatalogService catalog = create(new CatalogData());
		catalog.requestLoadIfNeeded();
		catalog.addDiscovered(FOUND);
		assertEquals(2, catalog.search("penguin", 10).size());
		assertEquals("Hyperion", catalog.find("HYPERION").orElseThrow().name());
		List<ItemInfo> books = catalog.search("legion book", 10);
		assertEquals(2, books.size());
		assertEquals("ENCHANTED_BOOK", books.get(0).material());
		// The level can be typed as a digit: the id words are searched too.
		assertEquals("ENCHANTMENT_LEGION_5", catalog.search("legion 5", 10).get(0).id());
	}

	@Test
	void discoveredItemsSurviveARestartAndAnItemListRefresh() throws Exception {
		http.answers.put("/resources/skyblock/items", ITEMS);
		CatalogService first = create(new CatalogData());
		first.requestLoadIfNeeded();
		first.addDiscovered(FOUND);
		saver.close();
		JsonFileStore<CatalogData> store = new JsonFileStore<>(dir.resolve("items.json"), CatalogData.class, CatalogData::new);
		CatalogService second = create(store.load());
		assertTrue(second.isLoaded());
		assertEquals(2, second.search("penguin", 10).size());
		// A new download of the official list keeps what was discovered.
		clock.advance(Duration.ofDays(8));
		second.requestLoadIfNeeded();
		assertEquals(2, second.search("penguin", 10).size());
	}

	@Test
	void aTypoStillFindsTheItem() {
		http.answers.put("/resources/skyblock/items", ITEMS);
		CatalogService catalog = create(new CatalogData());
		catalog.requestLoadIfNeeded();
		catalog.addDiscovered(FOUND);
		List<ItemInfo> hits = catalog.search("pungein", 10);
		assertEquals("Penguin (Epic Pet, level 1 only)", hits.get(0).name());
		assertTrue(catalog.search("zzzzzzz", 10).isEmpty());
		assertEquals(1, CatalogService.distance("ab", "ba"));
	}

	@Test
	void aTypoPrefersNameWordsOverIdWords() {
		// Real game data: many short-named items have ids like DUNGEON_KEY, which is as close to "pungein" as "penguin" is.
		StringBuilder items = new StringBuilder("{\"success\":true,\"items\":[");
		String[] shortNames = {"Key", "Trap", "Decoy", "Hammer", "Journal", "Fireball", "Old Disc", "Lever", "Map"};
		for (int i = 0; i < shortNames.length; i++) {
			items.append("{\"id\":\"DUNGEON_").append(shortNames[i].toUpperCase().replace(' ', '_')).append("\",\"name\":\"")
					.append(shortNames[i]).append("\"},");
		}
		items.append("{\"id\":\"PENGUIN_BED\",\"name\":\"Penguin Bed\"}]}");
		http.answers.put("/resources/skyblock/items", items.toString());
		CatalogService catalog = create(new CatalogData());
		catalog.requestLoadIfNeeded();
		List<ItemInfo> hits = catalog.search("pungein", 7);
		assertEquals("Penguin Bed", hits.get(0).name());
	}

	@Test
	void aPetIsListedBeforeEquallyGoodCosmetics() {
		http.answers.put("/resources/skyblock/items", "{\"success\":true,\"items\":["
				+ "{\"id\":\"PENGUIN_BED\",\"name\":\"Penguin Bed\"},"
				+ "{\"id\":\"PENGUIN_CHAIR\",\"name\":\"Penguin Chair\"}]}");
		CatalogService catalog = create(new CatalogData());
		catalog.requestLoadIfNeeded();
		catalog.addDiscovered(FOUND);
		assertEquals("Penguin (Epic Pet, level 1 only)", catalog.search("penguin", 10).get(0).name());
		assertEquals("Penguin (Epic Pet, level 1 only)", catalog.search("pungein", 10).get(0).name());
	}

	@Test
	void itemsWithoutAPriceRankAfterPricedOnesWithTheSameMatch() {
		http.answers.put("/resources/skyblock/items", "{\"success\":true,\"items\":["
				+ "{\"id\":\"ENCHANTED_GRIFFIN_FEATHER\",\"name\":\"Enchanted Griffin Feather\"},"
				+ "{\"id\":\"ENCHANTED_GRIFFIN_STONE\",\"name\":\"Enchanted Griffin Stones\"}]}");
		CatalogService catalog = create(new CatalogData());
		catalog.requestLoadIfNeeded();
		catalog.setPricedCheck(id -> id.equals("ENCHANTED_GRIFFIN_STONE"));
		assertEquals("Enchanted Griffin Stones", catalog.search("enchanted griffin", 10).get(0).name());
		assertFalse(catalog.isPriced("ENCHANTED_GRIFFIN_FEATHER"));
		assertEquals(2, catalog.search("enchanted griffin", 10).size());
	}

	@Test
	void discoveredItemsAloneDoNotCountAsADownloadedItemList() {
		http.answers.put("/resources/skyblock/items", ITEMS);
		CatalogService catalog = create(new CatalogData());
		catalog.addDiscovered(FOUND);
		assertFalse(catalog.isLoaded());
		catalog.requestLoadIfNeeded();
		assertTrue(catalog.isLoaded());
	}
}
