package com.skyledger.pricing;

/**
 * Supplies item prices to the rest of the mod. Features ask this interface and never make network
 * requests themselves.
 *
 * <p>Implementations must be fast and must never block: they answer from memory only. Real network
 * refreshes (Phase 3) run on a background thread behind this interface.
 */
public interface PriceService {

	/**
	 * Looks up the price of one unit.
	 *
	 * @param itemKey the item's identity as the caller knows it: a SkyBlock item id once an entry is
	 *                linked to a real item, otherwise the normalised name the user typed
	 */
	PriceLookup lookup(String itemKey);
}
