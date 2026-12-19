package com.skyledger.pricing;

/**
 * How a price was obtained. Names are stored in goal snapshots, so never rename a value.
 */
public enum PriceMethod {
	/** Bazaar: the price to buy right now (the API's quick_status.buyPrice). */
	BAZAAR_INSTANT_BUY,
	/** Bazaar: the price you would pay with a buy order (approximated by quick_status.sellPrice). */
	BAZAAR_BUY_ORDER,
	/** Auction house: the cheapest Buy-It-Now listing of the item, per single item. */
	AUCTION_LOWEST_BIN
}
