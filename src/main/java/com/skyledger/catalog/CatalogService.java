package com.skyledger.catalog;

import com.skyledger.common.ItemInfo;

import com.skyledger.api.HypixelApi;
import com.skyledger.api.ItemListParser;
import com.skyledger.common.ItemKeys;
import com.skyledger.storage.AsyncSaver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The item list from Hypixel's resources endpoint, cached in {@code items.json} and refreshed in
 * the background when it is missing or older than a week. The list is static game data, so one
 * download per week is plenty.
 */
public final class CatalogService implements ItemCatalog {

	private static final Logger LOGGER = LoggerFactory.getLogger("skyledger/catalog");
	private static final Duration MAX_AGE = Duration.ofDays(7);
	private static final Duration RETRY_AFTER_FAILURE = Duration.ofMinutes(5);

	/** An immutable view of the item list: official items first, then discovered ones the list does not have. */
	private record View(List<ItemInfo> official, List<ItemInfo> discovered, List<ItemInfo> items,
			Map<String, ItemInfo> byId, List<String> names, List<String> searchTexts) {
		static View of(List<ItemInfo> official, List<ItemInfo> discovered) {
			Map<String, ItemInfo> byId = new HashMap<>();
			List<ItemInfo> all = new ArrayList<>();
			List<ItemInfo> keptDiscovered = new ArrayList<>();
			for (ItemInfo item : official) {
				if (byId.putIfAbsent(item.id(), item) == null) {
					all.add(item);
				}
			}
			for (ItemInfo item : discovered) {
				if (byId.putIfAbsent(item.id(), item) == null) {
					all.add(item);
					keptDiscovered.add(item);
				}
			}
			List<String> names = new ArrayList<>();
			List<String> texts = new ArrayList<>();
			for (ItemInfo item : all) {
				String name = ItemKeys.normalize(item.name());
				names.add(name);
				// The id words let "legion 5" find "Legion V (Enchanted Book)", whose id ends in _5.
				texts.add(name + " " + ItemKeys.normalize(item.id().replace('_', ' ')));
			}
			return new View(List.copyOf(official), List.copyOf(keptDiscovered), List.copyOf(all), byId,
					List.copyOf(names), List.copyOf(texts));
		}
	}

	private final HypixelApi api;
	private final AsyncSaver<CatalogData> saver;
	private final Executor worker;
	private final Clock clock;
	private final AtomicReference<View> view = new AtomicReference<>(View.of(List.of(), List.of()));
	private final AtomicReference<String> error = new AtomicReference<>();
	/** Says whether an item has a price. Set once after the price service exists (the two depend on each other). */
	private volatile java.util.function.Predicate<String> pricedCheck = id -> true;
	private final AtomicBoolean running = new AtomicBoolean();
	private volatile long fetchedAtMillis;
	private volatile long lastAttemptMillis;

	public CatalogService(HypixelApi api, CatalogData stored, AsyncSaver<CatalogData> saver, Executor worker, Clock clock) {
		this.api = api;
		this.saver = saver;
		this.worker = worker;
		this.clock = clock;
		if (stored.getSchemaVersion() <= CatalogData.CURRENT_SCHEMA_VERSION) {
			this.view.set(View.of(stored.toItems(), stored.toDiscovered()));
			this.fetchedAtMillis = stored.getFetchedAtMillis();
		}
	}

	@Override
	public boolean isLoaded() {
		return !view.get().official().isEmpty();
	}

	/** Sets the price check. Called once at start-up by the wiring code. */
	public void setPricedCheck(java.util.function.Predicate<String> check) {
		this.pricedCheck = check == null ? id -> true : check;
	}

	@Override
	public boolean isPriced(String itemId) {
		return pricedCheck.test(itemId);
	}

	@Override
	public Optional<ItemInfo> find(String itemId) {
		return Optional.ofNullable(view.get().byId().get(itemId));
	}

	@Override
	public List<ItemInfo> search(String query, int limit) {
		String normalized = ItemKeys.normalize(query);
		if (normalized.isEmpty() || limit < 1) {
			return List.of();
		}
		String[] tokens = normalized.split(" ");
		String idQuery = normalized.replace(' ', '_');
		View current = view.get();

		List<Scored> hits = collect(current, normalized, tokens, idQuery, false);
		if (hits.isEmpty()) {
			// Nothing matches exactly: tolerate a typo (for example "pungein" for "penguin").
			hits = collect(current, normalized, tokens, idQuery, true);
		}
		java.util.function.Predicate<String> priced = pricedCheck;
		hits.sort(Comparator.<Scored>comparingInt(Scored::score)
				.thenComparingInt(s -> isRealPet(s.item().id()) ? 0 : 1)
				.thenComparingInt(s -> priced.test(s.item().id()) ? 0 : 1)
				.thenComparingInt(s -> s.item().name().length())
				.thenComparing(s -> s.item().name())
				.thenComparing(s -> s.item().id()));
		List<ItemInfo> result = new ArrayList<>();
		for (Scored s : hits) {
			if (result.size() >= limit) {
				break;
			}
			result.add(s.item());
		}
		return result;
	}

	/** Pets are listed before cosmetics and other items with an equally good match (not pet skins or pet items). */
	private static boolean isRealPet(String id) {
		return id.startsWith("PET_") && !id.startsWith("PET_SKIN") && !id.startsWith("PET_ITEM");
	}

	private record Scored(ItemInfo item, int score) {
	}

	private static List<Scored> collect(View current, String normalized, String[] tokens, String idQuery, boolean fuzzy) {
		List<Scored> hits = new ArrayList<>();
		for (int i = 0; i < current.items().size(); i++) {
			ItemInfo item = current.items().get(i);
			int score = fuzzy
					? fuzzyScore(current.names().get(i), current.searchTexts().get(i), tokens)
					: score(current.names().get(i), current.searchTexts().get(i), normalized, tokens);
			if (score < 0 && item.id().equalsIgnoreCase(idQuery)) {
				score = 0;
			}
			if (score >= 0) {
				hits.add(new Scored(item, score));
			}
		}
		return hits;
	}

	/** Lower is better; -1 means no match. Every typed word must appear in the name (or, less well, in the id). */
	private static int score(String name, String searchText, String query, String[] tokens) {
		boolean inName = true;
		for (String token : tokens) {
			if (!searchText.contains(token)) {
				return -1;
			}
			inName &= name.contains(token);
		}
		if (!inName) {
			return 5;
		}
		if (name.equals(query)) {
			return 0;
		}
		if (name.startsWith(query)) {
			return 1;
		}
		if (name.contains(" " + query)) {
			return 2;
		}
		return name.contains(query) ? 3 : 4;
	}

	/** A typo that only matches a word of the item id (not of its name) ranks this many steps worse. */
	private static final int ID_ONLY_PENALTY = 3;

	/**
	 * Typo tolerance: each typed word must be in the text, or within a small edit distance of one of its words.
	 * Words of the item's name rank better than words that only appear in its id: without that, "pungein" matched
	 * ids such as DUNGEON_KEY equally well and the short names pushed Penguin out of the visible rows.
	 */
	private static int fuzzyScore(String name, String searchText, String[] tokens) {
		String[] words = searchText.split(" ");
		int nameWordCount = name.split(" ").length;
		int total = 0;
		for (String token : tokens) {
			if (searchText.contains(token)) {
				continue;
			}
			int allowed = token.length() >= 7 ? 2 : token.length() >= 4 ? 1 : 0;
			if (allowed == 0) {
				return -1;
			}
			int best = Integer.MAX_VALUE;
			for (int w = 0; w < words.length; w++) {
				String word = words[w];
				if (Math.abs(word.length() - token.length()) <= allowed) {
					int d = distance(token, word);
					if (d <= allowed) {
						best = Math.min(best, d + (w < nameWordCount ? 0 : ID_ONLY_PENALTY));
					}
				}
			}
			if (best == Integer.MAX_VALUE) {
				return -1;
			}
			total += best;
		}
		return 10 + total;
	}

	/** Edit distance where swapping two neighbouring letters counts as one change. */
	static int distance(String a, String b) {
		int[][] d = new int[a.length() + 1][b.length() + 1];
		for (int i = 0; i <= a.length(); i++) {
			d[i][0] = i;
		}
		for (int j = 0; j <= b.length(); j++) {
			d[0][j] = j;
		}
		for (int i = 1; i <= a.length(); i++) {
			for (int j = 1; j <= b.length(); j++) {
				int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
				d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
				if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
					d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
				}
			}
		}
		return d[a.length()][b.length()];
	}

	@Override
	public void addDiscovered(List<ItemInfo> items) {
		if (items == null || items.isEmpty()) {
			return;
		}
		boolean changed = false;
		synchronized (this) {
			View old = view.get();
			List<ItemInfo> merged = new ArrayList<>(old.discovered());
			for (ItemInfo item : items) {
				if (item != null && item.id() != null && !item.id().isBlank() && item.name() != null && !item.name().isBlank()
						&& !old.byId().containsKey(item.id())) {
					merged.add(item);
					old = View.of(old.official(), merged);
					changed = true;
				}
			}
			if (changed) {
				view.set(old);
				saver.save(CatalogData.of(old.official(), old.discovered(), fetchedAtMillis));
			}
		}
	}

	@Override
	public void requestLoadIfNeeded() {
		long now = clock.millis();
		boolean fresh = isLoaded() && now - fetchedAtMillis < MAX_AGE.toMillis();
		boolean recentlyFailed = error.get() != null && now - lastAttemptMillis < RETRY_AFTER_FAILURE.toMillis();
		if (fresh || recentlyFailed || !running.compareAndSet(false, true)) {
			return;
		}
		lastAttemptMillis = now;
		try {
			worker.execute(this::download);
		} catch (RuntimeException e) {
			running.set(false);
			throw e;
		}
	}

	@Override
	public Optional<String> lastError() {
		return Optional.ofNullable(error.get());
	}

	private void download() {
		try {
			List<ItemInfo> items = ItemListParser.parse(api.itemsJson());
			long now = clock.millis();
			synchronized (this) {
				View old = view.get();
				View updated = View.of(items, old.discovered());
				view.set(updated);
				fetchedAtMillis = now;
				error.set(null);
				saver.save(CatalogData.of(updated.official(), updated.discovered(), now));
			}
		} catch (Exception e) {
			// A failed download keeps the old list (if any); only the error message changes.
			LOGGER.warn("Could not download the item list", e);
			error.set("Item list download failed: " + com.skyledger.api.Errors.describe(e));
		} finally {
			running.set(false);
		}
	}
}
