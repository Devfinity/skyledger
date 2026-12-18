package com.skyledger.pricing;

import com.skyledger.common.ItemKeys;

import java.time.Clock;

/**
 * Temporary prices for Phase 2. The number is derived from the item key, so it is repeatable
 * (the same name always gets the same price) but it is NOT a market price. Phase 3 replaces this
 * class with real Bazaar and Auction House data behind the same {@link PriceService} interface.
 */
public final class PlaceholderPriceService implements PriceService {

	private static final int MIN_COINS = 100;
	private static final int SPREAD = 99_901;

	private final Clock clock;

	public PlaceholderPriceService(Clock clock) {
		this.clock = clock;
	}

	@Override
	public PriceLookup lookup(String itemKey) {
		String key = ItemKeys.normalize(itemKey);
		if (key.isEmpty()) {
			return PriceLookup.unavailable(UnavailableReason.NOT_LISTED);
		}

		// String.hashCode() is specified by the Java language, so this is stable across runs.
		double coins = MIN_COINS + Math.floorMod(key.hashCode(), SPREAD);
		return PriceLookup.fresh(PriceMethod.PLACEHOLDER, coins, clock.instant());
	}
}
