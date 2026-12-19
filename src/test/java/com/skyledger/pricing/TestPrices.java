package com.skyledger.pricing;

import java.time.Clock;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static java.lang.Math.floorMod;

/** A {@link PriceService} for tests: prices come from a function, refreshes do nothing. */
public final class TestPrices implements PriceService {

	private final Function<String, PriceLookup> prices;
	private BazaarMode mode = BazaarMode.INSTANT_BUY;
	public int refreshRequests;
	public Set<String> lastWanted = Set.of();

	public TestPrices(Function<String, PriceLookup> prices) {
		this.prices = prices;
	}

	/** Every item id gets a repeatable fresh price between 100 and 100,000. */
	public static TestPrices deterministic(Clock clock) {
		return new TestPrices(id -> PriceLookup.fresh(PriceMethod.BAZAAR_INSTANT_BUY,
				100 + floorMod(id.hashCode(), 99_901), clock.instant()));
	}

	@Override
	public PriceLookup lookup(String itemId) {
		return prices.apply(itemId);
	}

	@Override
	public RefreshResult requestRefresh(Set<String> wantedItemIds, boolean manual) {
		refreshRequests++;
		lastWanted = wantedItemIds;
		return RefreshResult.STARTED;
	}

	@Override
	public PriceStatus status() {
		return PriceStatus.IDLE;
	}

	@Override
	public Optional<BazaarDetails> bazaarDetails(String itemId) {
		return Optional.empty();
	}

	@Override
	public BazaarMode bazaarMode() {
		return mode;
	}

	@Override
	public void setBazaarMode(BazaarMode newMode) {
		mode = newMode;
	}
}
