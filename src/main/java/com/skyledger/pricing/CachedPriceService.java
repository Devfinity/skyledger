package com.skyledger.pricing;

import com.skyledger.api.ApiException;
import com.skyledger.api.AuctionItemKeys;
import com.skyledger.api.AuctionPageParser;
import com.skyledger.api.BazaarParser;
import com.skyledger.api.Errors;
import com.skyledger.api.HypixelApi;
import com.skyledger.common.ItemInfo;
import com.skyledger.common.ItemNames;
import com.skyledger.pricing.PriceCacheData.AuctionPoint;
import com.skyledger.pricing.PriceCacheData.BazaarPoint;
import com.skyledger.storage.AsyncSaver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Real prices from Hypixel: Bazaar quick-status and lowest Buy-It-Now.
 *
 * <p>Rules (ARCHITECTURE.md section 7):
 * <ul>
 *   <li>{@link #lookup} only reads memory. All downloads run on the worker thread.</li>
 *   <li>One refresh gate: a refresh starts only if none is running and the minimum interval since
 *       the last attempt has passed. After failures the automatic interval doubles (up to a cap).</li>
 *   <li>Automatic refreshes only start when the data is older than its auto-refresh age. Nothing
 *       is downloaded at all when no linked item is on a list.</li>
 *   <li>A failed refresh never removes prices. An item missing from a successful answer keeps its
 *       old value and old timestamp, so it ages from FRESH to STALE to EXPIRED.</li>
 *   <li>The auction scan runs only if a wanted item is not on the Bazaar, and its results are
 *       committed only if every page was fetched.</li>
 * </ul>
 */
public final class CachedPriceService implements PriceService {

	private static final Logger LOGGER = LoggerFactory.getLogger("skyledger/pricing");
	private static final int MAX_AUCTION_PAGES = 500;
	private static final Duration FORGET_AFTER = Duration.ofDays(7);
	/** Added to the highest buy order: the smallest step that puts a new buy order first in line. */
	static final double OUTBID = 0.1;
	private static final Duration DEFAULT_RATE_LIMIT_WAIT = Duration.ofMinutes(5);
	private static final String REVERSED_WARNING =
			"Bazaar buy and sell values look reversed. Prices may be wrong: please report this.";

	/** All timing rules in one place. */
	public record Timings(
			Duration bazaarFresh, Duration bazaarAutoRefresh, Duration bazaarMinInterval,
			Duration auctionFresh, Duration auctionAutoRefresh, Duration auctionMinInterval,
			Duration expire, Duration pageDelay, Duration maxBackoff) {

		public static Timings defaults() {
			return new Timings(
					Duration.ofMinutes(10), Duration.ofMinutes(5), Duration.ofSeconds(30),
					Duration.ofMinutes(30), Duration.ofMinutes(15), Duration.ofMinutes(3),
					Duration.ofHours(24), Duration.ofMillis(300), Duration.ofMinutes(30));
		}
	}

	/** Immutable prices; replaced as a whole so readers never see a half-updated state. */
	private record State(Map<String, BazaarPoint> bazaar, Map<String, AuctionPoint> auctions,
			long bazaarSuccessAt, long auctionSuccessAt) {
	}

	/** Gate bookkeeping for one source. */
	private static final class Gate {
		long lastAttempt;
		int failures;
		String error;
		String warning;
	}

	private final HypixelApi api;
	private final AsyncSaver<PriceCacheData> saver;
	private final BazaarModeSetting modeSetting;
	private final Executor worker;
	private final Clock clock;
	private final Timings timings;
	private final Consumer<List<ItemInfo>> discoveries;
	private final Object lock = new Object();
	private final Gate bazaarGate = new Gate();
	private final Gate auctionGate = new Gate();

	private volatile State state;
	private volatile boolean refreshing;
	private volatile String progress;
	/** Hypixel asked us to wait (HTTP 429): no refresh of any kind before this time. */
	private volatile long blockedUntil;

	public CachedPriceService(HypixelApi api, PriceCacheData stored, AsyncSaver<PriceCacheData> saver,
			BazaarModeSetting modeSetting, Executor worker, Clock clock, Timings timings,
			Consumer<List<ItemInfo>> discoveries) {
		this.api = api;
		this.discoveries = discoveries;
		this.saver = saver;
		this.modeSetting = modeSetting;
		this.worker = worker;
		this.clock = clock;
		this.timings = timings;
		boolean usable = stored.getSchemaVersion() <= PriceCacheData.CURRENT_SCHEMA_VERSION;
		this.state = usable
				? new State(new HashMap<>(stored.bazaar()), new HashMap<>(stored.auctions()),
						stored.bazaarSuccessAt(), stored.auctionSuccessAt())
				: new State(Map.of(), Map.of(), 0, 0);
	}

	// ---- reading (memory only) ----

	@Override
	public PriceLookup lookup(String itemId) {
		State s = state;
		long now = clock.millis();
		BazaarPoint bazaar = s.bazaar().get(itemId);
		if (bazaar != null) {
			boolean instant = modeSetting.get() == BazaarMode.INSTANT_BUY;
			double coins;
			if (instant) {
				coins = bazaar.buyPrice;
			} else {
				// A buy order: beat the highest existing buy order by 0.1. If that book is empty, fall back to
				// the instant-sell price, which is the best estimate of where buy orders sit.
				coins = bazaar.highestBuyOrder > 0 ? bazaar.highestBuyOrder + OUTBID : bazaar.sellPrice;
			}
			if (coins <= 0) {
				return PriceLookup.unavailable(UnavailableReason.NOT_LISTED);
			}
			return classify(instant ? PriceMethod.BAZAAR_INSTANT_BUY : PriceMethod.BAZAAR_BUY_ORDER,
					coins, bazaar.at, now, timings.bazaarFresh());
		}
		AuctionPoint auction = s.auctions().get(itemId);
		if (auction != null) {
			return classify(PriceMethod.AUCTION_LOWEST_BIN, auction.coins, auction.at, now, timings.auctionFresh());
		}
		// Not found. "Not loaded" while a source we would need has never succeeded; otherwise it is not for sale.
		if (s.bazaarSuccessAt() == 0 || s.auctionSuccessAt() == 0) {
			return PriceLookup.unavailable(UnavailableReason.NOT_LOADED);
		}
		return PriceLookup.unavailable(UnavailableReason.NOT_LISTED);
	}

	private PriceLookup classify(PriceMethod method, double coins, long at, long now, Duration freshWindow) {
		long age = now - at;
		if (age > timings.expire().toMillis()) {
			return PriceLookup.unavailable(UnavailableReason.EXPIRED);
		}
		Instant fetchedAt = Instant.ofEpochMilli(at);
		return age <= freshWindow.toMillis()
				? PriceLookup.fresh(method, coins, fetchedAt)
				: PriceLookup.stale(method, coins, fetchedAt);
	}

	@Override
	public PriceStatus status() {
		State s = state;
		long now = clock.millis();
		synchronized (lock) {
			return new PriceStatus(
					s.bazaarSuccessAt() == 0 ? null : Instant.ofEpochMilli(s.bazaarSuccessAt()),
					s.auctionSuccessAt() == 0 ? null : Instant.ofEpochMilli(s.auctionSuccessAt()),
					refreshing, progress, bazaarGate.error, auctionGate.error, bazaarGate.warning,
					blockedUntil > now ? Instant.ofEpochMilli(blockedUntil) : null);
		}
	}

	@Override
	public Optional<BazaarDetails> bazaarDetails(String itemId) {
		BazaarPoint p = state.bazaar().get(itemId);
		if (p == null) {
			return Optional.empty();
		}
		long age = clock.millis() - p.at;
		if (age > timings.expire().toMillis()) {
			return Optional.empty();
		}
		return Optional.of(new BazaarDetails(p.buyPrice, p.sellPrice, p.lowestSellOffer, p.lowestSellOfferSize,
				p.highestBuyOrder, p.highestBuyOrderSize, p.activeBuyOrders, p.activeSellOrders,
				Instant.ofEpochMilli(p.at), age <= timings.bazaarFresh().toMillis() ? PriceState.FRESH : PriceState.STALE));
	}

	@Override
	public BazaarMode bazaarMode() {
		return modeSetting.get();
	}

	@Override
	public void setBazaarMode(BazaarMode mode) {
		modeSetting.set(mode);
	}

	// ---- the refresh gate ----

	@Override
	public RefreshResult requestRefresh(Set<String> wantedItemIds, boolean manual) {
		if (wantedItemIds.isEmpty()) {
			return RefreshResult.NOTHING_TO_DO;
		}
		Set<String> wanted = Set.copyOf(wantedItemIds);
		boolean runBazaar;
		boolean auctionsDue;
		synchronized (lock) {
			if (refreshing) {
				return RefreshResult.BUSY;
			}
			long now = clock.millis();
			State s = state;
			runBazaar = due(bazaarGate, s.bazaarSuccessAt(), now, manual,
					timings.bazaarMinInterval(), timings.bazaarAutoRefresh());
			auctionsDue = due(auctionGate, s.auctionSuccessAt(), now, manual,
					timings.auctionMinInterval(), timings.auctionAutoRefresh());
			// A scan is only worth starting if some wanted item is not on the Bazaar. Right after a Bazaar
			// refresh that is checked again inside runRefresh, because the answer may change the picture.
			auctionsDue = auctionsDue && (runBazaar || needsAuctions(wanted, s));
			if (!runBazaar && !auctionsDue) {
				return manual ? RefreshResult.TOO_SOON : RefreshResult.NOTHING_TO_DO;
			}
			if (runBazaar) {
				bazaarGate.lastAttempt = now;
			}
			refreshing = true;
		}
		try {
			final boolean scanDue = auctionsDue;
			worker.execute(() -> runRefresh(wanted, runBazaar, scanDue));
		} catch (RuntimeException e) {
			synchronized (lock) {
				refreshing = false;
			}
			throw e;
		}
		return RefreshResult.STARTED;
	}

	private boolean due(Gate gate, long lastSuccess, long now, boolean manual, Duration minInterval, Duration autoAge) {
		if (now < blockedUntil) {
			return false;
		}
		long sinceAttempt = now - gate.lastAttempt;
		if (manual) {
			return sinceAttempt >= minInterval.toMillis();
		}
		long backoff = minInterval.toMillis();
		for (int i = 0; i < gate.failures && backoff < timings.maxBackoff().toMillis(); i++) {
			backoff *= 2;
		}
		backoff = Math.min(backoff, Math.max(timings.maxBackoff().toMillis(), minInterval.toMillis()));
		boolean old = lastSuccess == 0 || now - lastSuccess >= autoAge.toMillis();
		return old && sinceAttempt >= backoff;
	}

	private void runRefresh(Set<String> wanted, boolean runBazaar, boolean auctionsDue) {
		try {
			if (runBazaar) {
				refreshBazaar();
			}
			State s = state;
			if (auctionsDue && needsAuctions(wanted, s)) {
				synchronized (lock) {
					auctionGate.lastAttempt = clock.millis();
				}
				scanAuctions();
			}
		} finally {
			progress = null;
			synchronized (lock) {
				refreshing = false;
			}
		}
	}

	/**
	 * True if some wanted item can only be priced by the auction house. Normally that is any item that is not a
	 * Bazaar product. While the Bazaar has never loaded we cannot tell, so only items that are never on the
	 * Bazaar (pets, runes, potions, attribute shards) count; this keeps a Bazaar outage from triggering a full
	 * scan for every item.
	 */
	private static boolean needsAuctions(Set<String> wanted, State s) {
		for (String id : wanted) {
			if (s.bazaar().containsKey(id)) {
				continue;
			}
			if (s.bazaarSuccessAt() > 0 || AuctionItemKeys.isAuctionOnlyKey(id)) {
				return true;
			}
		}
		return false;
	}

	// ---- downloads (worker thread) ----

	private void refreshBazaar() {
		progress = "Bazaar";
		Map<String, BazaarParser.Quote> quotes;
		try {
			quotes = BazaarParser.parse(api.bazaarJson());
			long at = clock.millis();
			synchronized (lock) {
				State old = state;
				Map<String, BazaarPoint> merged = new HashMap<>(old.bazaar());
				for (Map.Entry<String, BazaarParser.Quote> e : quotes.entrySet()) {
					BazaarParser.Quote q = e.getValue();
					merged.put(e.getKey(), new BazaarPoint(q.buyPrice(), q.sellPrice(), at,
							q.lowestSellOffer(), q.lowestSellOfferSize(), q.highestBuyOrder(), q.highestBuyOrderSize(),
							q.activeBuyOrders(), q.activeSellOrders()));
				}
				merged.values().removeIf(p -> at - p.at > FORGET_AFTER.toMillis());
				state = new State(merged, old.auctions(), at, old.auctionSuccessAt());
				bazaarGate.failures = 0;
				bazaarGate.error = null;
				bazaarGate.warning = looksReversed(quotes) ? REVERSED_WARNING : null;
			}
		} catch (IOException | RuntimeException e) {
			// Every failure is logged with its stack trace and shown with its class name, because some JDK
			// exceptions have no message at all (the screen used to say "update failed: null").
			LOGGER.warn("Bazaar refresh failed", e);
			synchronized (lock) {
				bazaarGate.failures++;
				bazaarGate.error = "Bazaar update failed: " + Errors.describe(e);
				noteRateLimit(e);
			}
			return;
		}
		if (bazaarGate.warning != null) {
			LOGGER.warn(REVERSED_WARNING);
		}
		// Saving and telling the catalog happen after the prices are in memory: a problem here must not
		// turn a successful download into a "failed" update.
		tellCatalog(bazaarItems(quotes.keySet()));
		persist();
	}

	/** Bazaar products as catalog candidates; the catalog ignores the ids it already knows. */
	private static List<ItemInfo> bazaarItems(Set<String> productIds) {
		List<ItemInfo> items = new ArrayList<>();
		for (String id : productIds) {
			String material = ItemNames.enchantmentBookName(id) != null ? "ENCHANTED_BOOK" : null;
			items.add(new ItemInfo(id, ItemNames.bazaarName(id), material));
		}
		return items;
	}

	private void tellCatalog(List<ItemInfo> items) {
		try {
			discoveries.accept(items);
		} catch (RuntimeException e) {
			LOGGER.warn("Could not pass new items to the catalog", e);
		}
	}

	private void scanAuctions() {
		try {
			Map<String, Double> lowest = new HashMap<>();
			Map<String, ItemInfo> found = new HashMap<>();
			int seen = 0;
			int withBin = 0;
			int total = 1;
			int fetched = 0;
			// The page count is re-read from every answer: auctions are created and end during a scan, so the
			// number of pages can change by one. The scan is complete only when every page from 0 up to the
			// latest reported total was fetched exactly once.
			for (int page = 0; page < total; page++) {
				progress = page == 0 ? "auctions: starting" : "auctions " + (page + 1) + "/" + total;
				if (page > 0) {
					pause();
				}
				AuctionPageParser.Page answer = fetchPage(page);
				if (answer.page() != page) {
					throw new IOException("Asked for auction page " + page + " but received page " + answer.page());
				}
				total = answer.totalPages();
				if (total > MAX_AUCTION_PAGES) {
					throw new IOException("The auction house reports " + total + " pages; refusing to scan that many");
				}
				seen += answer.auctionsSeen();
				withBin += answer.withBinField();
				merge(lowest, answer);
				for (ItemInfo item : answer.discovered()) {
					found.putIfAbsent(item.id(), item);
				}
				fetched++;
			}
			if (fetched != total) {
				throw new IOException("Fetched " + fetched + " of " + total + " auction pages");
			}
			if (seen > 0 && withBin == 0) {
				throw new IOException("The auction answer has no 'bin' field; the format may have changed");
			}
			if (seen > 100 && lowest.isEmpty()) {
				throw new IOException("No Buy-It-Now listings found among " + seen + " auctions; discarding the scan");
			}
			long at = clock.millis();
			synchronized (lock) {
				State old = state;
				Map<String, AuctionPoint> merged = new HashMap<>(old.auctions());
				for (Map.Entry<String, Double> e : lowest.entrySet()) {
					merged.put(e.getKey(), new AuctionPoint(e.getValue(), at));
				}
				merged.values().removeIf(p -> at - p.at > FORGET_AFTER.toMillis());
				state = new State(old.bazaar(), merged, old.bazaarSuccessAt(), at);
				auctionGate.failures = 0;
				auctionGate.error = null;
			}
			tellCatalog(new ArrayList<>(found.values()));
			persist();
		} catch (IOException | RuntimeException e) {
			// Nothing was committed: the previous prices stay exactly as they were.
			LOGGER.warn("Auction scan failed, keeping the previous prices", e);
			synchronized (lock) {
				auctionGate.failures++;
				auctionGate.error = "Auction scan failed: " + Errors.describe(e);
				noteRateLimit(e);
			}
		}
	}

	/** After an HTTP 429 nothing is requested until the server's Retry-After time (default 5 minutes) has passed. */
	private void noteRateLimit(Exception e) {
		if (e instanceof ApiException api && api.status() == 429) {
			long wait = Math.max(api.retryAfterSeconds() * 1000, DEFAULT_RATE_LIMIT_WAIT.toMillis());
			blockedUntil = clock.millis() + wait;
			LOGGER.warn("Hypixel rate limit reached; pausing price updates for {} seconds", wait / 1000);
		}
	}

	/**
	 * True if the data suggests buy and sell are the wrong way round: in at least 70% of at least 10
	 * products the "buy" side is cheaper than the "sell" side, which a real market cannot show.
	 */
	static boolean looksReversed(Map<String, BazaarParser.Quote> quotes) {
		int compared = 0;
		int reversed = 0;
		for (BazaarParser.Quote q : quotes.values()) {
			boolean quick = q.buyPrice() > 0 && q.sellPrice() > 0;
			boolean book = q.lowestSellOffer() > 0 && q.highestBuyOrder() > 0;
			if (!quick && !book) {
				continue;
			}
			compared++;
			boolean quickReversed = quick && q.buyPrice() < q.sellPrice();
			boolean bookReversed = book && q.lowestSellOffer() < q.highestBuyOrder();
			if (quickReversed || bookReversed) {
				reversed++;
			}
		}
		return compared >= 10 && reversed * 10 >= compared * 7;
	}

	/** One page, with a single retry because a long scan will occasionally hit a hiccup. */
	private AuctionPageParser.Page fetchPage(int page) throws IOException {
		try {
			return AuctionPageParser.parse(api.auctionsPageJson(page));
		} catch (IOException first) {
			pause();
			return AuctionPageParser.parse(api.auctionsPageJson(page));
		}
	}

	private static void merge(Map<String, Double> lowest, AuctionPageParser.Page page) {
		for (AuctionPageParser.Listing listing : page.listings()) {
			lowest.merge(listing.itemId(), listing.pricePerItem(), Math::min);
		}
	}

	private void pause() throws IOException {
		long millis = timings.pageDelay().toMillis();
		if (millis <= 0) {
			return;
		}
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted");
		}
	}

	private void persist() {
		State s = state;
		saver.save(PriceCacheData.of(s.bazaarSuccessAt(), s.auctionSuccessAt(), s.bazaar(), s.auctions()));
	}
}
