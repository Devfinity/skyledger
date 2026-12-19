package com.skyledger.pricing;

import com.skyledger.api.FakeHttp;
import com.skyledger.api.HypixelApi;
import com.skyledger.common.ItemInfo;
import com.skyledger.api.NbtTestData;
import com.skyledger.storage.AsyncSaver;
import com.skyledger.storage.JsonFileStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CachedPriceServiceTest {

	private static final CachedPriceService.Timings TIMINGS = new CachedPriceService.Timings(
			Duration.ofMinutes(10), Duration.ofMinutes(5), Duration.ofSeconds(30),
			Duration.ofMinutes(30), Duration.ofMinutes(15), Duration.ofMinutes(3),
			Duration.ofHours(24), Duration.ZERO, Duration.ofMinutes(30));

	private static String bazaar(double diamondBuy, double diamondSell, boolean withSponge) {
		return "{\"success\":true,\"products\":{"
				+ "\"ENCHANTED_DIAMOND\":{\"quick_status\":{\"buyPrice\":" + diamondBuy + ",\"sellPrice\":" + diamondSell + "}}"
				+ (withSponge ? ",\"ENCHANTED_SPONGE\":{\"quick_status\":{\"buyPrice\":50.0,\"sellPrice\":40.0}}" : "")
				+ "}}";
	}

	@TempDir
	Path dir;

	private final FakeHttp http = new FakeHttp();
	private final MutableClock clock = new MutableClock();
	private final List<Runnable> queued = new ArrayList<>();
	private AsyncSaver<PriceCacheData> saver;
	private BazaarMode savedMode = BazaarMode.INSTANT_BUY;

	@AfterEach
	void close() {
		if (saver != null) {
			saver.close();
		}
	}

	private final List<ItemInfo> discovered = new ArrayList<>();

	private CachedPriceService create(PriceCacheData stored, Executor executor) {
		JsonFileStore<PriceCacheData> store = new JsonFileStore<>(dir.resolve("prices.json"), PriceCacheData.class, PriceCacheData::new);
		saver = new AsyncSaver<>(store, "test");
		BazaarModeSetting setting = new BazaarModeSetting(BazaarMode.INSTANT_BUY, mode -> savedMode = mode);
		return new CachedPriceService(new HypixelApi(http), stored, saver, setting, executor, clock, TIMINGS, discovered::addAll);
	}

	private CachedPriceService create() {
		return create(new PriceCacheData(), Runnable::run);
	}

	private static final Set<String> DIAMOND = Set.of("ENCHANTED_DIAMOND");

	@Test
	void nothingIsLoadedBeforeTheFirstRefresh() {
		CachedPriceService prices = create();
		PriceLookup p = prices.lookup("ENCHANTED_DIAMOND");
		assertEquals(PriceState.UNAVAILABLE, p.state());
		assertEquals(UnavailableReason.NOT_LOADED, p.reason());
	}

	@Test
	void bazaarModeSwitchesBetweenBuyAndSellPriceWithoutDownloading() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		CachedPriceService prices = create();
		assertEquals(RefreshResult.STARTED, prices.requestRefresh(DIAMOND, false));

		PriceLookup instant = prices.lookup("ENCHANTED_DIAMOND");
		assertEquals(PriceState.FRESH, instant.state());
		assertEquals(PriceMethod.BAZAAR_INSTANT_BUY, instant.method());
		assertEquals(1200, instant.coins(), 0.0001);

		prices.setBazaarMode(BazaarMode.BUY_ORDER);
		assertEquals(BazaarMode.BUY_ORDER, savedMode);
		PriceLookup order = prices.lookup("ENCHANTED_DIAMOND");
		assertEquals(PriceMethod.BAZAAR_BUY_ORDER, order.method());
		assertEquals(1100, order.coins(), 0.0001);
		assertEquals(1, http.countContaining("bazaar"));
	}

	@Test
	void priceAgesFromFreshToStaleToExpired() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		CachedPriceService prices = create();
		prices.requestRefresh(DIAMOND, false);
		clock.advance(Duration.ofMinutes(11));
		assertEquals(PriceState.STALE, prices.lookup("ENCHANTED_DIAMOND").state());
		assertEquals(1200, prices.lookup("ENCHANTED_DIAMOND").coins(), 0.0001);
		clock.advance(Duration.ofHours(25));
		PriceLookup expired = prices.lookup("ENCHANTED_DIAMOND");
		assertEquals(PriceState.UNAVAILABLE, expired.state());
		assertEquals(UnavailableReason.EXPIRED, expired.reason());
	}

	@Test
	void failedRefreshKeepsOldPricesAndReportsTheError() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		CachedPriceService prices = create();
		prices.requestRefresh(DIAMOND, false);
		clock.advance(Duration.ofMinutes(20));
		http.answers.put("/skyblock/bazaar", null);
		assertEquals(RefreshResult.STARTED, prices.requestRefresh(DIAMOND, false));
		PriceLookup p = prices.lookup("ENCHANTED_DIAMOND");
		assertEquals(PriceState.STALE, p.state());
		assertEquals(1200, p.coins(), 0.0001);
		assertNotNull(prices.status().bazaarError());
	}

	@Test
	void itemMissingFromALaterSuccessfulAnswerKeepsItsOldValueAndAges() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, true));
		CachedPriceService prices = create();
		Set<String> both = Set.of("ENCHANTED_DIAMOND", "ENCHANTED_SPONGE");
		prices.requestRefresh(both, false);
		clock.advance(Duration.ofMinutes(20));
		http.answers.put("/skyblock/bazaar", bazaar(1300, 1200, false));
		prices.requestRefresh(both, false);
		assertEquals(PriceState.FRESH, prices.lookup("ENCHANTED_DIAMOND").state());
		PriceLookup sponge = prices.lookup("ENCHANTED_SPONGE");
		assertEquals(PriceState.STALE, sponge.state());
		assertEquals(50, sponge.coins(), 0.0001);
	}

	@Test
	void gateRefusesRefreshesThatAreTooSoonOrUnneeded() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		CachedPriceService prices = create();
		assertEquals(RefreshResult.NOTHING_TO_DO, prices.requestRefresh(Set.of(), true));
		assertEquals(RefreshResult.STARTED, prices.requestRefresh(DIAMOND, false));
		assertEquals(RefreshResult.NOTHING_TO_DO, prices.requestRefresh(DIAMOND, false));
		assertEquals(RefreshResult.TOO_SOON, prices.requestRefresh(DIAMOND, true));
		clock.advance(Duration.ofSeconds(31));
		assertEquals(RefreshResult.STARTED, prices.requestRefresh(DIAMOND, true));
		assertEquals(2, http.countContaining("bazaar"));
	}

	@Test
	void secondRequestWhileRunningIsBusy() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		CachedPriceService prices = create(new PriceCacheData(), queued::add);
		assertEquals(RefreshResult.STARTED, prices.requestRefresh(DIAMOND, false));
		assertTrue(prices.status().refreshing());
		assertEquals(RefreshResult.BUSY, prices.requestRefresh(DIAMOND, true));
		queued.get(0).run();
		assertFalse(prices.status().refreshing());
		assertEquals(1, http.countContaining("bazaar"));
	}

	@Test
	void automaticRefreshesBackOffAfterFailures() {
		http.answers.put("/skyblock/bazaar", null);
		CachedPriceService prices = create();
		prices.requestRefresh(DIAMOND, false);
		clock.advance(Duration.ofSeconds(40));
		assertEquals(RefreshResult.NOTHING_TO_DO, prices.requestRefresh(DIAMOND, false));
		clock.advance(Duration.ofSeconds(30));
		assertEquals(RefreshResult.STARTED, prices.requestRefresh(DIAMOND, false));
	}

	private void auctionAnswers(String... pages) {
		for (int i = 0; i < pages.length; i++) {
			http.answers.put("/skyblock/auctions?page=" + i, pages[i]);
		}
	}

	@Test
	void auctionScanFindsLowestBinAcrossPagesOnlyWhenNeeded() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		auctionAnswers(
				NbtTestData.page(0, 3, NbtTestData.auction("HYPERION", 1, 900_000_000L, true)),
				NbtTestData.page(1, 3, NbtTestData.auction("HYPERION", 1, 850_000_000L, true),
						NbtTestData.auction("SPONGE", 2, 1000, true)),
				NbtTestData.page(2, 3, NbtTestData.auction("HYPERION", 1, 870_000_000L, true)));
		CachedPriceService prices = create();

		prices.requestRefresh(DIAMOND, false);
		assertEquals(0, http.countContaining("auctions"));

		clock.advance(Duration.ofHours(1));
		prices.requestRefresh(Set.of("ENCHANTED_DIAMOND", "HYPERION", "SPONGE"), false);
		assertEquals(3, http.countContaining("auctions"));
		PriceLookup hyperion = prices.lookup("HYPERION");
		assertEquals(PriceMethod.AUCTION_LOWEST_BIN, hyperion.method());
		assertEquals(850_000_000.0, hyperion.coins(), 0.0001);
		assertEquals(500.0, prices.lookup("SPONGE").coins(), 0.0001);
		assertEquals(UnavailableReason.NOT_LISTED, prices.lookup("NEVER_SOLD").reason());
		assertNotNull(prices.status().auctionsUpdated());
	}

	@Test
	void auctionScanWithAFailedPageCommitsNothing() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		auctionAnswers(
				NbtTestData.page(0, 3, NbtTestData.auction("HYPERION", 1, 900_000_000L, true)),
				NbtTestData.page(1, 3, NbtTestData.auction("HYPERION", 1, 850_000_000L, true)),
				NbtTestData.page(2, 3, NbtTestData.auction("HYPERION", 1, 870_000_000L, true)));
		CachedPriceService prices = create();
		Set<String> wanted = Set.of("ENCHANTED_DIAMOND", "HYPERION");
		prices.requestRefresh(wanted, false);
		assertEquals(850_000_000.0, prices.lookup("HYPERION").coins(), 0.0001);

		clock.advance(Duration.ofHours(1));
		auctionAnswers(
				NbtTestData.page(0, 3, NbtTestData.auction("HYPERION", 1, 100L, true)),
				NbtTestData.page(1, 3, NbtTestData.auction("HYPERION", 1, 100L, true)),
				null);
		prices.requestRefresh(wanted, false);
		PriceLookup kept = prices.lookup("HYPERION");
		assertEquals(850_000_000.0, kept.coins(), 0.0001);
		assertEquals(PriceState.STALE, kept.state());
		assertNotNull(prices.status().auctionError());
	}

	@Test
	void pricesSurviveARestart() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		CachedPriceService prices = create();
		prices.requestRefresh(DIAMOND, false);
		saver.close();

		JsonFileStore<PriceCacheData> store = new JsonFileStore<>(dir.resolve("prices.json"), PriceCacheData.class, PriceCacheData::new);
		CachedPriceService again = create(store.load(), Runnable::run);
		PriceLookup p = again.lookup("ENCHANTED_DIAMOND");
		assertEquals(PriceState.FRESH, p.state());
		assertEquals(1200, p.coins(), 0.0001);
		assertEquals(RefreshResult.NOTHING_TO_DO, again.requestRefresh(DIAMOND, false));
	}

	@Test
	void bazaarProductWithNoOffersIsNotListed() {
		http.answers.put("/skyblock/bazaar", bazaar(0, 0, false));
		CachedPriceService prices = create();
		prices.requestRefresh(DIAMOND, false);
		assertEquals(UnavailableReason.NOT_LISTED, prices.lookup("ENCHANTED_DIAMOND").reason());
	}

	private static String bookedBazaar(String id, double buy, double sell, double sellOffer, double buyOrder) {
		return "\"" + id + "\":{\"buy_summary\":[{\"amount\":50,\"pricePerUnit\":" + sellOffer + ",\"orders\":3}],"
				+ "\"sell_summary\":[{\"amount\":70,\"pricePerUnit\":" + buyOrder + ",\"orders\":2}],"
				+ "\"quick_status\":{\"buyPrice\":" + buy + ",\"sellPrice\":" + sell + ",\"buyOrders\":34,\"sellOrders\":12}}";
	}

	@Test
	void instantBuyUsesBuyPriceAndBuyOrderBeatsTheHighestBuyOrderByATenth() {
		http.answers.put("/skyblock/bazaar", "{\"success\":true,\"products\":{"
				+ bookedBazaar("ENCHANTED_DIAMOND", 1215, 1105, 1210.5, 1100) + "}}");
		CachedPriceService prices = create();
		prices.requestRefresh(DIAMOND, false);
		assertEquals(1215, prices.lookup("ENCHANTED_DIAMOND").coins(), 0.0001);
		prices.setBazaarMode(BazaarMode.BUY_ORDER);
		PriceLookup order = prices.lookup("ENCHANTED_DIAMOND");
		assertEquals(1100.1, order.coins(), 0.0001);
		assertEquals(PriceMethod.BAZAAR_BUY_ORDER, order.method());
	}

	@Test
	void bazaarDetailsExposeInstantPricesAndTheOrderBooks() {
		http.answers.put("/skyblock/bazaar", "{\"success\":true,\"products\":{"
				+ bookedBazaar("ENCHANTED_DIAMOND", 1215, 1105, 1210.5, 1100) + "}}");
		CachedPriceService prices = create();
		assertTrue(prices.bazaarDetails("ENCHANTED_DIAMOND").isEmpty());
		prices.requestRefresh(DIAMOND, false);
		BazaarDetails d = prices.bazaarDetails("ENCHANTED_DIAMOND").get();
		assertEquals(1215, d.instantBuy(), 0.0001);
		assertEquals(1105, d.instantSell(), 0.0001);
		assertEquals(1210.5, d.lowestSellOffer(), 0.0001);
		assertEquals(50, d.lowestSellOfferSize());
		assertEquals(1100, d.highestBuyOrder(), 0.0001);
		assertEquals(70, d.highestBuyOrderSize());
		assertEquals(PriceState.FRESH, d.state());
		clock.advance(Duration.ofMinutes(11));
		assertEquals(PriceState.STALE, prices.bazaarDetails("ENCHANTED_DIAMOND").get().state());
		clock.advance(Duration.ofHours(25));
		assertTrue(prices.bazaarDetails("ENCHANTED_DIAMOND").isEmpty());
		assertTrue(prices.bazaarDetails("UNKNOWN").isEmpty());
	}

	@Test
	void reversedBuyAndSellValuesRaiseAWarning() {
		StringBuilder products = new StringBuilder();
		for (int i = 0; i < 12; i++) {
			// buyPrice below sellPrice: impossible in a real market, so the fields must be the wrong way round.
			products.append(i == 0 ? "" : ",").append(bookedBazaar("P" + i, 90, 100, 95, 105));
		}
		http.answers.put("/skyblock/bazaar", "{\"success\":true,\"products\":{" + products + "}}");
		CachedPriceService prices = create();
		prices.requestRefresh(Set.of("P0"), false);
		assertNotNull(prices.status().warning());
	}

	@Test
	void sensibleBuyAndSellValuesRaiseNoWarning() {
		StringBuilder products = new StringBuilder();
		for (int i = 0; i < 12; i++) {
			products.append(i == 0 ? "" : ",").append(bookedBazaar("P" + i, 105, 100, 104, 101));
		}
		http.answers.put("/skyblock/bazaar", "{\"success\":true,\"products\":{" + products + "}}");
		CachedPriceService prices = create();
		prices.requestRefresh(Set.of("P0"), false);
		assertEquals(null, prices.status().warning());
	}

	@Test
	void rateLimitPausesEveryRefreshUntilRetryAfter() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		CachedPriceService prices = create();
		prices.requestRefresh(DIAMOND, false);
		clock.advance(Duration.ofMinutes(20));
		http.errors.put("/skyblock/bazaar", new com.skyledger.api.ApiException("HTTP 429", 429, 600));
		prices.requestRefresh(DIAMOND, false);
		assertNotNull(prices.status().rateLimitedUntil());
		http.errors.clear();
		clock.advance(Duration.ofMinutes(9));
		assertEquals(RefreshResult.TOO_SOON, prices.requestRefresh(DIAMOND, true));
		assertEquals(2, http.countContaining("bazaar"));
		clock.advance(Duration.ofMinutes(2));
		assertEquals(RefreshResult.STARTED, prices.requestRefresh(DIAMOND, true));
		assertEquals(null, prices.status().rateLimitedUntil());
		assertEquals(PriceState.FRESH, prices.lookup("ENCHANTED_DIAMOND").state());
	}

	@Test
	void scanFollowsAPageCountThatGrowsDuringTheScan() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		auctionAnswers(
				NbtTestData.page(0, 2, NbtTestData.auction("HYPERION", 1, 900_000_000L, true)),
				NbtTestData.page(1, 3, NbtTestData.auction("HYPERION", 1, 880_000_000L, true)),
				NbtTestData.page(2, 3, NbtTestData.auction("SPONGE", 1, 700, true)));
		CachedPriceService prices = create();
		prices.requestRefresh(Set.of("ENCHANTED_DIAMOND", "HYPERION"), false);
		assertEquals(3, http.countContaining("auctions"));
		assertEquals(880_000_000.0, prices.lookup("HYPERION").coins(), 0.0001);
		assertEquals(700.0, prices.lookup("SPONGE").coins(), 0.0001);
	}

	@Test
	void scanRejectsAPageWithTheWrongNumber() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		auctionAnswers(
				NbtTestData.page(0, 2, NbtTestData.auction("HYPERION", 1, 900_000_000L, true)),
				NbtTestData.page(0, 2, NbtTestData.auction("HYPERION", 1, 100L, true)));
		CachedPriceService prices = create();
		prices.requestRefresh(Set.of("ENCHANTED_DIAMOND", "HYPERION"), false);
		assertEquals(UnavailableReason.NOT_LOADED, prices.lookup("HYPERION").reason());
		assertNotNull(prices.status().auctionError());
		assertEquals(null, prices.status().auctionsUpdated());
	}

	@Test
	void scanWithoutAnyBinFieldIsAFailureNotAnEmptyResult() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		String noBin = "{\"starting_bid\":5,\"item_bytes\":\"" + NbtTestData.itemBytes("HYPERION", 1) + "\"}";
		auctionAnswers(NbtTestData.page(0, 1, noBin, noBin));
		CachedPriceService prices = create();
		prices.requestRefresh(Set.of("ENCHANTED_DIAMOND", "HYPERION"), false);
		assertNotNull(prices.status().auctionError());
		assertEquals(null, prices.status().auctionsUpdated());
		assertEquals(UnavailableReason.NOT_LOADED, prices.lookup("HYPERION").reason());
	}

	@Test
	void anIncompleteScanNeverReplacesOrHidesEarlierLowestBinValues() {
		http.answers.put("/skyblock/bazaar", bazaar(1200, 1100, false));
		auctionAnswers(
				NbtTestData.page(0, 2, NbtTestData.auction("HYPERION", 1, 900_000_000L, true)),
				NbtTestData.page(1, 2, NbtTestData.auction("HYPERION", 1, 850_000_000L, true)));
		CachedPriceService prices = create();
		Set<String> wanted = Set.of("ENCHANTED_DIAMOND", "HYPERION");
		prices.requestRefresh(wanted, false);
		var before = prices.status().auctionsUpdated();
		clock.advance(Duration.ofHours(1));
		http.errors.put("/skyblock/auctions?page=1", new com.skyledger.api.ApiException("HTTP 503", 503));
		prices.requestRefresh(wanted, false);
		assertEquals(before, prices.status().auctionsUpdated());
		assertEquals(850_000_000.0, prices.lookup("HYPERION").coins(), 0.0001);
		assertEquals(PriceState.STALE, prices.lookup("HYPERION").state());
		assertNotNull(prices.status().auctionError());
	}

	@Test
	void aFailureWithoutAMessageStillSaysWhatWentWrong() {
		http.errors.put("/skyblock/bazaar", new java.io.IOException());
		CachedPriceService prices = create();
		prices.requestRefresh(DIAMOND, false);
		String error = prices.status().bazaarError();
		assertNotNull(error);
		assertTrue(error.contains("IOException"), error);
		assertFalse(error.contains("null"), error);
	}

	@Test
	void petsAreStillPricedWhenTheBazaarIsDown() {
		http.errors.put("/skyblock/bazaar", new java.io.IOException("connection reset"));
		auctionAnswers(NbtTestData.page(0, 1,
				NbtTestData.auctionOf(NbtTestData.pet("PENGUIN", "LEGENDARY", null, null), 2_000_000),
				NbtTestData.auctionOf(NbtTestData.pet("PENGUIN", "LEGENDARY", null, null), 1_500_000)));
		CachedPriceService prices = create();
		prices.requestRefresh(Set.of("PET_PENGUIN_LEGENDARY"), false);
		assertNotNull(prices.status().bazaarError());
		PriceLookup pet = prices.lookup("PET_PENGUIN_LEGENDARY");
		assertEquals(PriceMethod.AUCTION_LOWEST_BIN, pet.method());
		assertEquals(1_500_000.0, pet.coins(), 0.0001);
		assertEquals(null, prices.status().auctionError());
	}

	@Test
	void bookPetAndRuneKeysMatchWhatTheCatalogLearnsFromTheScan() {
		http.answers.put("/skyblock/bazaar", "{\"success\":true,\"products\":{"
				+ "\"ENCHANTMENT_ULTIMATE_LEGION_1\":{\"quick_status\":{\"buyPrice\":1000.0,\"sellPrice\":900.0}}}}");
		auctionAnswers(NbtTestData.page(0, 1,
				NbtTestData.auctionOf(NbtTestData.pet("PENGUIN", "EPIC", null, null), 1_000_000),
				NbtTestData.auctionOf(NbtTestData.withCompound("RUNE", "runes", "MUSIC", "3"), 5_000)));
		CachedPriceService prices = create();
		prices.requestRefresh(Set.of("ENCHANTMENT_ULTIMATE_LEGION_1", "PET_PENGUIN_EPIC", "RUNE_MUSIC_3"), false);
		assertEquals(1000.0, prices.lookup("ENCHANTMENT_ULTIMATE_LEGION_1").coins(), 0.0001);
		assertEquals(1_000_000.0, prices.lookup("PET_PENGUIN_EPIC").coins(), 0.0001);
		assertEquals(5_000.0, prices.lookup("RUNE_MUSIC_3").coins(), 0.0001);
		List<String> ids = discovered.stream().map(ItemInfo::id).toList();
		assertTrue(ids.contains("ENCHANTMENT_ULTIMATE_LEGION_1"), ids.toString());
		assertTrue(ids.contains("PET_PENGUIN_EPIC"), ids.toString());
		assertTrue(ids.contains("RUNE_MUSIC_3"), ids.toString());
		assertEquals("Ultimate Legion I (Enchanted Book)", discovered.stream()
				.filter(i -> i.id().equals("ENCHANTMENT_ULTIMATE_LEGION_1")).findFirst().orElseThrow().name());
	}

	@Test
	void aBazaarOutageDoesNotTriggerAFullScanForOrdinaryItems() {
		http.errors.put("/skyblock/bazaar", new java.io.IOException("connection reset"));
		CachedPriceService prices = create();
		prices.requestRefresh(Set.of("HYPERION"), false);
		assertEquals(0, http.countContaining("auctions"));
		assertNotNull(prices.status().bazaarError());
	}
}
