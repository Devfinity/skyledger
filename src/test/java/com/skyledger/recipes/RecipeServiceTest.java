package com.skyledger.recipes;

import com.skyledger.pricing.MutableClock;
import com.skyledger.pricing.PriceLookup;
import com.skyledger.pricing.PriceMethod;
import com.skyledger.pricing.TestPrices;
import com.skyledger.pricing.UnavailableReason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeServiceTest {

	/** A recipe source with recipes written by hand. */
	private static final class MapSource implements RecipeSource {
		final Map<String, List<Recipe>> recipes = new HashMap<>();
		boolean loaded = true;
		final Map<String, com.skyledger.recipes.NpcOffer> offers = new HashMap<>();

		@Override
		public Optional<com.skyledger.recipes.NpcOffer> npcOffer(String itemId) {
			return Optional.ofNullable(offers.get(itemId));
		}

		@Override
		public boolean isLoaded() {
			return loaded;
		}

		@Override
		public List<Recipe> recipesFor(String itemId) {
			return recipes.getOrDefault(itemId, List.of());
		}

		@Override
		public Optional<String> displayName(String itemId) {
			return Optional.empty();
		}

		@Override
		public void requestLoadIfNeeded() {
		}

		@Override
		public void requestReload() {
		}

		@Override
		public boolean isDownloading() {
			return false;
		}

		@Override
		public int itemCount() {
			return recipes.size();
		}

		@Override
		public Optional<String> lastError() {
			return Optional.empty();
		}
	}

	private MutableClock clock;
	private MapSource source;
	private final Map<String, Double> coins = new HashMap<>();
	private final Set<String> auctionOnly = new java.util.HashSet<>();
	private final Set<String> stale = new java.util.HashSet<>();
	private final List<String> asked = new ArrayList<>();
	private RecipeService service;

	@BeforeEach
	void setUp() {
		clock = new MutableClock();
		source = new MapSource();
		TestPrices prices = new TestPrices(id -> {
			asked.add(id);
			Double price = coins.get(id);
			if (price == null) {
				return PriceLookup.unavailable(UnavailableReason.NOT_LISTED);
			}
			if (auctionOnly.contains(id)) {
				return PriceLookup.fresh(PriceMethod.AUCTION_LOWEST_BIN, price, clock.instant());
			}
			return stale.contains(id)
					? PriceLookup.stale(PriceMethod.BAZAAR_INSTANT_BUY, price, clock.instant())
					: PriceLookup.fresh(PriceMethod.BAZAAR_INSTANT_BUY, price, clock.instant());
		});
		service = new RecipeService(source, prices, new FakeCatalog().add("A", "Alpha", "DIAMOND"));
	}

	private static Recipe craft(int count, Object... idsAndAmounts) {
		List<Ingredient> list = new ArrayList<>();
		for (int i = 0; i < idsAndAmounts.length; i += 2) {
			list.add(new Ingredient((String) idsAndAmounts[i], (Integer) idsAndAmounts[i + 1]));
		}
		return new Recipe(RecipeType.CRAFTING, count, list, 0);
	}

	private void recipe(String id, Recipe... recipes) {
		source.recipes.put(id, List.of(recipes));
	}

	@Test
	void craftingCostAddsUpTheRawMaterials() {
		recipe("A", craft(1, "B", 2, "C", 1));
		coins.put("B", 10.0);
		coins.put("C", 5.0);
		coins.put("A", 100.0);
		var result = service.breakdown("A", 1);
		assertEquals(RecipeService.Status.OK, result.status());
		assertEquals(25.0, result.craftCoins());
		assertEquals(100.0, result.buyCoins().doubleValue());
		assertEquals(0, result.unpricedLeaves());
		assertEquals(2, result.leaves().size());
		assertEquals("Alpha", result.name());
	}

	@Test
	void quantityScalesTheTotals() {
		recipe("A", craft(1, "B", 2));
		coins.put("B", 10.0);
		var result = service.breakdown("A", 5);
		assertEquals(100.0, result.craftCoins());
		assertEquals(10.0, result.leaves().get(0).amount());
	}

	@Test
	void theOutputCountDividesTheCost() {
		// One craft of 18 X makes 9 A: each A costs 2 X.
		recipe("A", craft(9, "X", 18));
		coins.put("X", 1.0);
		assertEquals(2.0, service.breakdown("A", 1).craftCoins());
		assertEquals(18.0, service.breakdown("A", 9).craftCoins());
		assertEquals(1, service.breakdown("A", 9).steps().get(0).crafts());
		assertEquals(2, service.breakdown("A", 10).steps().get(0).crafts());
		assertEquals(9, service.breakdown("A", 1).recipe().outputCount());
	}

	@Test
	void anIntermediateItemIsNeverCountedWithItsOwnIngredients() {
		// A needs B and C. Both need D. B and C are very expensive to buy but are not leaves, so they cost nothing extra.
		recipe("A", craft(1, "B", 1, "C", 1));
		recipe("B", craft(1, "D", 2));
		recipe("C", craft(1, "D", 3));
		coins.put("B", 1_000_000.0);
		coins.put("C", 1_000_000.0);
		coins.put("D", 10.0);
		var result = service.breakdown("A", 1);
		assertEquals(1, result.leaves().size());
		assertEquals("D", result.leaves().get(0).id());
		assertEquals(5.0, result.leaves().get(0).amount());
		assertEquals(50.0, result.craftCoins());
		// The steps still show B and C, with their direct buying price next to the crafting cost.
		var b = result.steps().stream().filter(step -> step.id().equals("B")).findFirst().orElseThrow();
		assertEquals(1_000_000.0, b.buyCoins().doubleValue());
		assertEquals(20.0, b.craftCoins().doubleValue());
		assertEquals(RecipeType.CRAFTING, b.type());
	}

	@Test
	void theCheapestRecipeIsUsed() {
		recipe("A", craft(1, "X", 10), craft(1, "Y", 1));
		coins.put("X", 5.0);
		coins.put("Y", 20.0);
		var result = service.breakdown("A", 1);
		assertEquals(2, result.recipeCount());
		assertEquals(20.0, result.craftCoins());
		assertEquals("Y", result.leaves().get(0).id());
		coins.put("Y", 100.0);
		assertEquals(50.0, service.breakdown("A", 1).craftCoins());
	}

	@Test
	void aRecipeWithFullPricesBeatsACheaperLookingOneWithMissingPrices() {
		recipe("A", craft(1, "X", 1), craft(1, "Y", 1, "Z", 1));
		coins.put("X", 500.0);
		coins.put("Y", 1.0);
		// Z has no price, so the second recipe only looks cheap.
		var result = service.breakdown("A", 1);
		assertEquals(500.0, result.craftCoins());
		assertEquals(0, result.unpricedLeaves());
	}

	@Test
	void withoutAnyPricesTheFirstRecipeIsUsed() {
		recipe("A", craft(1, "X", 1), craft(1, "Y", 1));
		var result = service.breakdown("A", 1);
		assertEquals("X", result.leaves().get(0).id());
		assertEquals(1, result.unpricedLeaves());
	}

	@Test
	void aForgeRecipeCanBeTheCheapestAndKeepsItsType() {
		recipe("A", craft(1, "X", 100), new Recipe(RecipeType.FORGE, 1, List.of(new Ingredient("Y", 2)), 28800));
		coins.put("X", 10.0);
		coins.put("Y", 20.0);
		var result = service.breakdown("A", 1);
		assertEquals(RecipeType.FORGE, result.recipe().type());
		assertEquals(28800, result.recipe().durationSeconds());
		assertEquals(40.0, result.craftCoins());
		assertEquals(RecipeType.FORGE, result.steps().get(0).type());
	}

	@Test
	void aMissingPriceIsCountedAndNeverZeroCoins() {
		recipe("A", craft(1, "B", 2, "C", 1));
		coins.put("B", 10.0);
		var result = service.breakdown("A", 1);
		assertEquals(1, result.unpricedLeaves());
		assertEquals(20.0, result.craftCoins());
		var c = result.leaves().stream().filter(leaf -> leaf.id().equals("C")).findFirst().orElseThrow();
		assertNull(c.coins());
		assertFalse(c.price().hasPrice());
		assertNull(result.buyCoins());
	}

	@Test
	void stalePricesAreCounted() {
		recipe("A", craft(1, "B", 1, "C", 1));
		coins.put("B", 10.0);
		coins.put("C", 10.0);
		stale.add("C");
		var result = service.breakdown("A", 1);
		assertEquals(1, result.staleLeaves());
		assertEquals(20.0, result.craftCoins());
	}

	@Test
	void anItemWithoutARecipeIsReportedAndNeverFree() {
		coins.put("A", 50.0);
		var result = service.breakdown("A", 3);
		assertEquals(RecipeService.Status.NO_RECIPE, result.status());
		assertEquals(0, result.craftCoins());
		assertEquals(150.0, result.buyCoins().doubleValue());
		assertTrue(result.steps().isEmpty());
		source.loaded = false;
		assertEquals(RecipeService.Status.NOT_LOADED, service.breakdown("A", 1).status());
	}

	@Test
	void aRecipeLoopEndsAndTreatsTheRepeatedItemAsRaw() {
		recipe("A", craft(1, "B", 1, "R", 1));
		recipe("B", craft(1, "A", 1));
		coins.put("A", 7.0);
		coins.put("R", 3.0);
		var result = service.breakdown("A", 1);
		assertEquals(RecipeService.Status.OK, result.status());
		assertNotNull(result.leaves());
		assertEquals(10.0, result.craftCoins());
	}

	@Test
	void aVeryDeepChainIsCutAndFlagged() {
		for (int i = 0; i < 40; i++) {
			recipe("N" + i, craft(1, "N" + (i + 1), 1));
		}
		coins.put("N40", 1.0);
		var result = service.breakdown("N0", 1);
		assertTrue(result.truncated());
		assertEquals(1, result.leaves().size());
	}

	@Test
	void vanillaVariantsAreLookedUpInTheMarketForm() {
		recipe("A", craft(1, "INK_SACK-4", 32));
		coins.put("INK_SACK:4", 2.0);
		var result = service.breakdown("A", 1);
		assertEquals(64.0, result.craftCoins());
		assertTrue(asked.contains("INK_SACK:4"));
		assertFalse(asked.contains("INK_SACK-4"));
		assertEquals("INK_SACK-4", result.leaves().get(0).id());
	}

	@Test
	void anNpcOfferIsReportedAndMakesAnItemObtainable() {
		source.offers.put("A", new NpcOffer("Bob", 20));
		coins.put("A", 50.0);
		assertTrue(service.isObtainable("A"));
		var result = service.breakdown("A", 3);
		assertEquals(RecipeService.Status.NO_RECIPE, result.status());
		assertEquals("Bob", result.npc().npc());
		assertEquals(20.0, result.npc().coinsPerUnit());
		assertFalse(service.isObtainable("Z"));
		assertNull(service.breakdown("Z", 1).npc());
	}

	@Test
	void aVanillaVariantMaterialIgnoresAnAuctionPrice() {
		// COAL:1 only exists as an odd auction listing: that is not the price of charcoal.
		recipe("A", craft(1, "COAL-1", 160));
		coins.put("COAL:1", 937_500.0);
		auctionOnly.add("COAL:1");
		var result = service.breakdown("A", 1);
		assertEquals(1, result.unpricedLeaves());
		assertFalse(result.leaves().get(0).price().hasPrice());
		// A normal item keeps its auction price.
		recipe("B", craft(1, "SWORD", 1));
		coins.put("SWORD", 50.0);
		auctionOnly.add("SWORD");
		assertEquals(50.0, service.breakdown("B", 1).craftCoins());
	}

	@Test
	void priceRefreshAsksForEveryRecipeOption() {
		recipe("A", craft(1, "B", 1), craft(1, "C", 1));
		recipe("B", craft(1, "D", 1));
		service.requestPriceRefresh("A", true);
		// TestPrices keeps the last wanted set.
		var prices = (TestPrices) field("prices");
		assertEquals(Set.of("A", "B", "C", "D"), prices.lastWanted);
	}

	private Object field(String name) {
		try {
			var f = RecipeService.class.getDeclaredField(name);
			f.setAccessible(true);
			return f.get(service);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	@Test
	void realRecipeFilesWorkEndToEnd() throws IOException {
		NeuRecipeSource real = new NeuRecipeSource(url -> new ByteArrayInputStream(callRealArchive()), "test://", null,
				new com.skyledger.storage.AsyncSaver<>(new com.skyledger.storage.JsonFileStore<>(
						java.nio.file.Files.createTempFile("r", ".json"), RecipeData.class, RecipeData::new), "t"),
				Runnable::run, clock);
		real.requestLoadIfNeeded();
		assertTrue(real.isLoaded());
		TestPrices prices = TestPrices.deterministic(clock);
		RecipeService realService = new RecipeService(real, prices, new FakeCatalog());

		var block = realService.breakdown("ENCHANTED_COAL_BLOCK", 2);
		assertEquals(RecipeService.Status.OK, block.status());
		assertEquals(RecipeType.CRAFTING, block.recipe().type());
		assertEquals("Enchanted Coal", realService.nameOf("ENCHANTED_COAL"));
		double sum = block.leaves().stream().mapToDouble(leaf -> leaf.coins()).sum();
		assertEquals(sum, block.craftCoins(), 1e-6);
		// 2 blocks need 2 x 160 enchanted coal, and each of those needs 160 coal (or the coal block route, 160/9 blocks).
		assertTrue(block.leaves().stream().anyMatch(leaf -> leaf.id().equals("COAL") || leaf.id().equals("COAL_BLOCK")));

		var diamond = realService.breakdown("ENCHANTED_DIAMOND", 9);
		assertEquals(2, diamond.recipeCount());

		var refined = realService.breakdown("REFINED_DIAMOND", 1);
		assertEquals(RecipeType.FORGE, refined.recipe().type());
		assertEquals("Refined Diamond", refined.name());

		var charcoal = realService.breakdown("ENCHANTED_CHARCOAL", 1);
		assertEquals("COAL-1", charcoal.leaves().get(0).id());
		assertEquals(RecipeService.Status.NO_RECIPE, realService.breakdown("STONK_PICKAXE", 1).status());
		assertEquals(RecipeService.Status.NO_RECIPE, realService.breakdown("NOT_AN_ITEM", 1).status());
	}

	private static byte[] callRealArchive() {
		try {
			return NeuRecipeSourceTest.realArchive();
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}
}
