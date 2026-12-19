package com.skyledger.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.Map;

/**
 * Reads {@code /skyblock/bazaar}.
 *
 * <p>What the official documentation says (fetched 2026-12-17): {@code quick_status.buyPrice} and
 * {@code sellPrice} are "the weighted average of the top 2% of orders by volume", and
 * {@code buy_summary} / {@code sell_summary} are "the current top 30 orders for each transaction
 * type". The documentation does not say which side is which.
 *
 * <p>Reading used here (it matches the task description and most community tools, but is NOT stated by
 * the documentation, so {@code CachedPriceService} checks it against the data and warns if it looks reversed):
 * <ul>
 *   <li>{@code buyPrice}: the price to buy instantly (from existing sell offers).</li>
 *   <li>{@code sellPrice}: the price to sell instantly (into existing buy orders).</li>
 *   <li>{@code buy_summary[0]}: the lowest sell offer, which is the best instant-buy price.</li>
 *   <li>{@code sell_summary[0]}: the highest buy order, which is the best instant-sell price.</li>
 * </ul>
 */
public final class BazaarParser {

	/**
	 * Prices of one product. Order-book values are 0 when that book is empty.
	 *
	 * @param buyPrice            quick_status.buyPrice (instant buy, weighted average)
	 * @param sellPrice           quick_status.sellPrice (instant sell, weighted average)
	 * @param lowestSellOffer     buy_summary[0].pricePerUnit: the cheapest sell offer
	 * @param lowestSellOfferSize items offered at that price
	 * @param highestBuyOrder     sell_summary[0].pricePerUnit: the highest buy order
	 * @param highestBuyOrderSize items wanted at that price
	 * @param activeBuyOrders     quick_status.buyOrders: number of active orders on the side that buyPrice describes
	 * @param activeSellOrders    quick_status.sellOrders
	 */
	public record Quote(double buyPrice, double sellPrice,
			double lowestSellOffer, long lowestSellOfferSize,
			double highestBuyOrder, long highestBuyOrderSize,
			long activeBuyOrders, long activeSellOrders) {
	}

	private BazaarParser() {
	}

	public static Map<String, Quote> parse(String json) throws ApiException {
		JsonObject root = JsonFields.parseObject(json, "Bazaar");
		JsonObject products = JsonFields.getObject(root, "products");
		if (products == null) {
			throw new ApiException("Bazaar: the answer has no 'products'");
		}
		Map<String, Quote> result = new HashMap<>();
		for (Map.Entry<String, JsonElement> entry : products.entrySet()) {
			if (!entry.getValue().isJsonObject()) {
				continue;
			}
			JsonObject product = entry.getValue().getAsJsonObject();
			JsonObject quick = JsonFields.getObject(product, "quick_status");
			if (quick == null) {
				continue;
			}
			JsonObject sellOffer = firstOrder(product, "buy_summary");
			JsonObject buyOrder = firstOrder(product, "sell_summary");
			result.put(entry.getKey(), new Quote(
					JsonFields.getDouble(quick, "buyPrice", 0),
					JsonFields.getDouble(quick, "sellPrice", 0),
					sellOffer == null ? 0 : JsonFields.getDouble(sellOffer, "pricePerUnit", 0),
					sellOffer == null ? 0 : JsonFields.getLong(sellOffer, "amount", 0),
					buyOrder == null ? 0 : JsonFields.getDouble(buyOrder, "pricePerUnit", 0),
					buyOrder == null ? 0 : JsonFields.getLong(buyOrder, "amount", 0),
					JsonFields.getLong(quick, "buyOrders", 0),
					JsonFields.getLong(quick, "sellOrders", 0)));
		}
		if (result.isEmpty()) {
			throw new ApiException("Bazaar: the answer contained no products");
		}
		return result;
	}

	private static JsonObject firstOrder(JsonObject product, String key) {
		JsonElement e = product.get(key);
		if (e == null || !e.isJsonArray()) {
			return null;
		}
		JsonArray array = e.getAsJsonArray();
		return array.size() > 0 && array.get(0).isJsonObject() ? array.get(0).getAsJsonObject() : null;
	}
}
