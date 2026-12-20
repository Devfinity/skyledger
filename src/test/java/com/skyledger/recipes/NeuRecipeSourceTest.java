package com.skyledger.recipes;

import com.google.gson.JsonParser;
import com.skyledger.pricing.MutableClock;
import com.skyledger.storage.AsyncSaver;
import com.skyledger.storage.JsonFileStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Parsing and loading recipes. The item files in src/test/resources/neu are real files of NotEnoughUpdates-REPO. */
class NeuRecipeSourceTest {

	static final String[] REAL_FILES = {"ENCHANTED_DIAMOND", "ENCHANTED_COAL", "ENCHANTED_COAL_BLOCK", "REFINED_DIAMOND",
			"ENCHANTED_LAPIS_LAZULI", "ENCHANTED_CHARCOAL", "HYPERION", "ENCHANTED_FIREWORK_ROCKET", "ENCHANTED_RAW_SALMON",
			"STONK_PICKAXE", "AN_NPC"};

	@TempDir
	Path dir;

	private MutableClock clock;
	private AsyncSaver<RecipeData> saver;
	private JsonFileStore<RecipeData> store;
	private byte[] archive;
	private IOException failure;
	private int downloads;

	static String real(String name) throws IOException {
		try (InputStream in = NeuRecipeSourceTest.class.getResourceAsStream("/neu/" + name + ".json")) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	/** A zip shaped like GitHub's archive of the repository: one top folder, an items folder, and some other files. */
	static byte[] realArchive() throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
			put(zip, "NotEnoughUpdates-REPO-master/README.md", "# not an item");
			put(zip, "NotEnoughUpdates-REPO-master/constants/bonuses.json", "{\"internalname\":\"NOT_AN_ITEM\",\"recipe\":{\"A1\":\"X:1\"}}");
			for (String name : REAL_FILES) {
				put(zip, "NotEnoughUpdates-REPO-master/items/" + name + ".json", real(name));
			}
			put(zip, "NotEnoughUpdates-REPO-master/items/BROKEN.json", "{ this is not json");
			put(zip, "NotEnoughUpdates-REPO-master/items/EMPTY.json", "{\"internalname\":\"EMPTY\"}");
		}
		return bytes.toByteArray();
	}

	private static void put(ZipOutputStream zip, String name, String content) throws IOException {
		zip.putNextEntry(new ZipEntry(name));
		zip.write(content.getBytes(StandardCharsets.UTF_8));
		zip.closeEntry();
	}

	@BeforeEach
	void setUp() throws IOException {
		clock = new MutableClock();
		store = new JsonFileStore<>(dir.resolve("recipes.json"), RecipeData.class, RecipeData::new);
		saver = new AsyncSaver<>(store, "test-recipes");
		archive = realArchive();
	}

	@AfterEach
	void close() {
		saver.close();
	}

	private NeuRecipeSource source(RecipeData stored) {
		ArchiveFetcher fetcher = url -> {
			downloads++;
			if (failure != null) {
				throw failure;
			}
			return new ByteArrayInputStream(archive);
		};
		return new NeuRecipeSource(fetcher, "test://archive", stored, saver, Runnable::run, clock);
	}

	@Test
	void ingredientsAreSplitAtTheLastColon() {
		assertEquals(new Ingredient("ENCHANTED_DIAMOND", 32), RecipeIds.parseIngredient("ENCHANTED_DIAMOND:32"));
		assertEquals(new Ingredient("COAL-1", 32), RecipeIds.parseIngredient("COAL-1:32"));
		assertEquals(new Ingredient("INK_SACK", 4), RecipeIds.parseIngredient("INK_SACK:4"));
		assertEquals(new Ingredient("SPONGE", 1), RecipeIds.parseIngredient("SPONGE"));
		assertEquals(new Ingredient("SPONGE", 1), RecipeIds.parseIngredient(" SPONGE:0 "));
	}

	@Test
	void vanillaVariantsGetTheMarketForm() {
		assertEquals("INK_SACK:4", RecipeIds.priceId("INK_SACK-4"));
		assertEquals("COAL:1", RecipeIds.priceId("COAL-1"));
		assertEquals("ENCHANTED_DIAMOND", RecipeIds.priceId("ENCHANTED_DIAMOND"));
		assertEquals("INK_SACK:4", RecipeIds.priceId("INK_SACK:4"));
	}

	@Test
	void aRealItemWithTwoCraftingRecipesIsParsed() throws IOException {
		var item = NeuRecipeParser.parseItem(JsonParser.parseString(real("ENCHANTED_DIAMOND")).getAsJsonObject()).orElseThrow();
		assertEquals("ENCHANTED_DIAMOND", item.id());
		assertEquals(2, item.recipes.size());
		assertEquals(List.of("DIAMOND:160"), item.recipes.get(0).in);
		assertEquals(1, item.recipes.get(0).count);
		assertEquals(List.of("DIAMOND_BLOCK:160"), item.recipes.get(1).in);
		assertEquals(9, item.recipes.get(1).count);
		assertEquals("Enchanted Diamond", item.name);
	}

	@Test
	void theOldRecipeObjectIsParsedToo() throws IOException {
		var salmon = NeuRecipeParser.parseItem(JsonParser.parseString(real("ENCHANTED_RAW_SALMON")).getAsJsonObject()).orElseThrow();
		assertEquals(List.of("RAW_FISH-1:160"), salmon.recipes.get(0).in);
		var hyperion = NeuRecipeParser.parseItem(JsonParser.parseString(real("HYPERION")).getAsJsonObject()).orElseThrow();
		assertEquals(1, hyperion.recipes.size());
		assertEquals(List.of("GIANT_FRAGMENT_LASER:8", "NECRON_BLADE:1"), hyperion.recipes.get(0).in);
	}

	@Test
	void aForgeRecipeKeepsItsTime() throws IOException {
		var refined = NeuRecipeParser.parseItem(JsonParser.parseString(real("REFINED_DIAMOND")).getAsJsonObject()).orElseThrow();
		assertEquals("FORGE", refined.recipes.get(0).type);
		assertEquals(28800, refined.recipes.get(0).duration);
		assertEquals(List.of("ENCHANTED_DIAMOND_BLOCK:2"), refined.recipes.get(0).in);
	}

	@Test
	void anItemThatIsOnlyTradedHasNoRecipe() throws IOException {
		assertTrue(NeuRecipeParser.parseItem(JsonParser.parseString(real("STONK_PICKAXE")).getAsJsonObject()).isEmpty());
	}

	@Test
	void aRealNpcFileGivesItsCoinOffers() throws IOException {
		var offers = NeuRecipeParser.parseNpcOffers(JsonParser.parseString(real("AN_NPC")).getAsJsonObject());
		assertFalse(offers.isEmpty());
		var sand = offers.stream().filter(o -> o.item.equals("SAND-1")).findFirst().orElseThrow();
		assertEquals(20.0, sand.coins);
		assertEquals(1, sand.count);
		assertEquals("An", sand.npc);
		// A file without shop lines gives nothing.
		assertTrue(NeuRecipeParser.parseNpcOffers(JsonParser.parseString(real("HYPERION")).getAsJsonObject()).isEmpty());
	}

	@Test
	void shopLinesThatCostItemsAreIgnored() {
		var file = JsonParser.parseString("{\"internalname\":\"X\",\"displayname\":\"\u00a79Bob (NPC)\",\"recipes\":["
				+ "{\"type\":\"npc_shop\",\"cost\":[\"SKYBLOCK_COIN:100\"],\"result\":\"A:4\"},"
				+ "{\"type\":\"npc_shop\",\"cost\":[\"B:2\"],\"result\":\"C\"},"
				+ "{\"type\":\"npc_shop\",\"cost\":[\"SKYBLOCK_COIN:5\",\"B:1\"],\"result\":\"D\"}]}").getAsJsonObject();
		var offers = NeuRecipeParser.parseNpcOffers(file);
		assertEquals(1, offers.size());
		assertEquals("A", offers.get(0).item);
		assertEquals(4, offers.get(0).count);
		assertEquals("Bob", offers.get(0).npc);
	}

	@Test
	void theSourceKnowsTheCheapestNpcPricePerUnit() {
		NeuRecipeSource source = source(null);
		source.requestLoadIfNeeded();
		var sand = source.npcOffer("SAND-1").orElseThrow();
		assertEquals(20.0, sand.coinsPerUnit());
		// The market form of a variant id finds it too.
		assertEquals(20.0, source.npcOffer("SAND:1").orElseThrow().coinsPerUnit());
		assertTrue(source.npcOffer("ENCHANTED_DIAMOND").isEmpty());
		assertTrue(source.npcOffer("BLAZE_ROD").isPresent());
	}

	@Test
	void theSameRecipeInBothShapesIsKeptOnce() {
		var file = JsonParser.parseString("{\"internalname\":\"X\",\"recipe\":{\"A1\":\"A:1\",\"count\":2},"
				+ "\"recipes\":[{\"type\":\"crafting\",\"A1\":\"A:1\",\"count\":2}]}").getAsJsonObject();
		assertEquals(1, NeuRecipeParser.parseItem(file).orElseThrow().recipes.size());
	}

	@Test
	void theArchiveKeepsOnlyItemFilesWithRecipes() throws IOException {
		List<RecipeData.StoredItem> items = NeuRecipeSource.readArchive(new ByteArrayInputStream(archive)).items();
		// 11 real files: STONK_PICKAXE (trade only) and AN_NPC (shop only) have no recipe, so 9. The constants file, README, broken and empty files are skipped.
		assertEquals(9, items.size());
		assertTrue(items.stream().noneMatch(item -> item.id().equals("NOT_AN_ITEM")));
	}

	@Test
	void aDownloadFillsTheSourceAndTheFile() {
		NeuRecipeSource source = source(null);
		assertFalse(source.isLoaded());
		assertTrue(source.recipesFor("ENCHANTED_DIAMOND").isEmpty());
		source.requestLoadIfNeeded();
		assertTrue(source.isLoaded());
		assertFalse(source.isDownloading());
		assertEquals(9, source.itemCount());
		assertEquals(2, source.recipesFor("ENCHANTED_DIAMOND").size());
		assertEquals(9, source.recipesFor("ENCHANTED_DIAMOND").get(1).outputCount());
		assertEquals(RecipeType.FORGE, source.recipesFor("REFINED_DIAMOND").get(0).type());
		assertEquals(28800, source.recipesFor("REFINED_DIAMOND").get(0).durationSeconds());
		assertEquals("Enchanted Diamond", source.displayName("ENCHANTED_DIAMOND").orElseThrow());
		assertTrue(source.lastError().isEmpty());
		assertTrue(source.recipesFor("STONK_PICKAXE").isEmpty());
		saver.close();
		// A restart reads the cache without downloading.
		NeuRecipeSource again = source(store.load());
		assertTrue(again.isLoaded());
		assertEquals(9, again.itemCount());
		again.requestLoadIfNeeded();
		assertEquals(1, downloads);
	}

	@Test
	void freshDataIsNotDownloadedAgainButOldDataIs() {
		NeuRecipeSource source = source(null);
		source.requestLoadIfNeeded();
		source.requestLoadIfNeeded();
		assertEquals(1, downloads);
		clock.advance(Duration.ofDays(8));
		source.requestLoadIfNeeded();
		assertEquals(2, downloads);
		source.requestReload();
		assertEquals(3, downloads);
	}

	@Test
	void aFailedDownloadKeepsTheOldRecipesAndNamesTheError() {
		NeuRecipeSource source = source(null);
		source.requestLoadIfNeeded();
		failure = new IOException("HTTP 503 from github.com");
		clock.advance(Duration.ofDays(8));
		source.requestLoadIfNeeded();
		assertTrue(source.isLoaded());
		assertEquals(2, source.recipesFor("ENCHANTED_DIAMOND").size());
		assertTrue(source.lastError().orElseThrow().contains("503"));
		// It does not hammer GitHub: a quick retry is held back, a later one is allowed.
		int before = downloads;
		source.requestLoadIfNeeded();
		assertEquals(before, downloads);
		clock.advance(Duration.ofMinutes(16));
		failure = null;
		source.requestLoadIfNeeded();
		assertEquals(before + 1, downloads);
		assertTrue(source.lastError().isEmpty());
	}

	@Test
	void anArchiveWithoutRecipesIsAFailureNotAnEmptyList() throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
			put(zip, "NotEnoughUpdates-REPO-master/README.md", "hello");
		}
		archive = bytes.toByteArray();
		NeuRecipeSource source = source(null);
		source.requestLoadIfNeeded();
		assertFalse(source.isLoaded());
		assertTrue(source.lastError().orElseThrow().contains("no recipes"));
	}
}
