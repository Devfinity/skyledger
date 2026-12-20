package com.skyledger.catalog;

import com.skyledger.common.ItemInfo;

import java.util.List;
import java.util.Optional;

/** Knows which SkyBlock items exist. Never blocks and never touches the network when asked a question. */
public interface ItemCatalog {

	boolean isLoaded();

	Optional<ItemInfo> find(String itemId);

	/** Best matches for what the player typed, best first, at most {@code limit}. */
	List<ItemInfo> search(String query, int limit);

	/**
	 * Adds items seen in Bazaar or auction answers that the official list lacks (enchantment books, pets, runes, ...).
	 * Ids the catalog already knows are ignored. Safe to call from any thread.
	 */
	void addDiscovered(List<ItemInfo> items);

	/**
	 * True unless a price check says the item has no price anywhere. Items that no one sells (for example items
	 * Hypixel lists but that cannot be obtained) are unpriced; they stay searchable but rank below priced items.
	 */
	default boolean isPriced(String itemId) {
		return true;
	}

	/** Starts a background download if the list is missing or old. Returns immediately. */
	void requestLoadIfNeeded();

	/** The last download problem, if the most recent attempt failed. */
	Optional<String> lastError();
}
