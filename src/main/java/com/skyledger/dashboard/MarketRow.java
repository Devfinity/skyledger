package com.skyledger.dashboard;

import com.skyledger.pricing.PriceState;

/**
 * One tracked item (needed by an open list or sidequest) with the prices Hypixel's markets give for it.
 * A price that does not exist for this item is null, never 0: a Bazaar product has instant-buy and instant-sell,
 * an auction item has a lowest BIN, and most items have only one of the two kinds.
 *
 * @param name         item name
 * @param itemId       SkyBlock item id
 * @param quantity     how many are still needed in total across open goals
 * @param instantBuy   Bazaar instant-buy price of one, or null
 * @param instantSell  Bazaar instant-sell price of one, or null
 * @param lowestBin    lowest BIN price of one, or null
 * @param state        FRESH, STALE or UNAVAILABLE for the price used in the totals
 * @param lineCoins    price used in the totals times quantity, or null without a price
 */
public record MarketRow(String name, String itemId, int quantity, Double instantBuy, Double instantSell, Double lowestBin,
		PriceState state, Double lineCoins) {
}
