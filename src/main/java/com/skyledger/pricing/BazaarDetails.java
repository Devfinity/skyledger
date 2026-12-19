package com.skyledger.pricing;

import java.time.Instant;

/**
 * Everything known about one product on the Bazaar, for the details screen. A value of 0 means
 * "not known" (for example an empty order book).
 *
 * @param instantBuy          price to buy instantly (quick_status.buyPrice)
 * @param instantSell         price to sell instantly (quick_status.sellPrice)
 * @param lowestSellOffer     cheapest sell offer from the order book, and how many items are offered at that price
 * @param highestBuyOrder     highest buy order from the order book, and how many items are wanted at that price
 * @param activeBuyOrders     number of active orders reported on the buy side
 * @param activeSellOrders    number of active orders reported on the sell side
 * @param fetchedAt           when this was retrieved
 * @param state               FRESH or STALE (an unavailable product has no details)
 */
public record BazaarDetails(
		double instantBuy, double instantSell,
		double lowestSellOffer, long lowestSellOfferSize,
		double highestBuyOrder, long highestBuyOrderSize,
		long activeBuyOrders, long activeSellOrders,
		Instant fetchedAt, PriceState state) {
}
