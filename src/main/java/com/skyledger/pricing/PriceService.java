package com.skyledger.pricing;

import java.util.Optional;
import java.util.Set;

/**
 * Supplies item prices to the rest of the mod. Features ask this interface and never make network
 * requests themselves.
 *
 * <p>{@link #lookup} must be fast and must never block: it answers from memory only. Real network
 * refreshes run on a background thread behind {@link #requestRefresh}.
 */
public interface PriceService {

	/**
	 * Looks up the price of one unit.
	 *
	 * @param itemId a SkyBlock item id such as {@code ENCHANTED_DIAMOND}
	 */
	PriceLookup lookup(String itemId);

	/**
	 * Asks for fresher prices for the given items. Returns at once; the answer arrives later and is
	 * visible through {@link #lookup}. The refresh gate decides whether a network call happens.
	 *
	 * @param manual true when the player pressed a refresh button (allowed sooner than an automatic one)
	 */
	RefreshResult requestRefresh(Set<String> wantedItemIds, boolean manual);

	PriceStatus status();

	/** Bazaar buy and sell information for the details screen; empty if the item is not a known Bazaar product. */
	Optional<BazaarDetails> bazaarDetails(String itemId);

	BazaarMode bazaarMode();

	void setBazaarMode(BazaarMode mode);
}
