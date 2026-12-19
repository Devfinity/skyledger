package com.skyledger.pricing;

import java.util.HashMap;
import java.util.Map;

/**
 * The content of {@code prices.json}: the last known prices with the time each was retrieved, so
 * prices survive a restart and old values can be kept when a refresh fails.
 */
public final class PriceCacheData {

	public static final int CURRENT_SCHEMA_VERSION = 1;

	/**
	 * Bazaar prices of one product, as retrieved at {@code at}. Fields added after the first version
	 * default to 0 when an older {@code prices.json} is read, which means "not known".
	 */
	public static final class BazaarPoint {
		double buyPrice;
		double sellPrice;
		long at;
		double lowestSellOffer;
		long lowestSellOfferSize;
		double highestBuyOrder;
		long highestBuyOrderSize;
		long activeBuyOrders;
		long activeSellOrders;

		private BazaarPoint() {
		}

		BazaarPoint(double buyPrice, double sellPrice, long at, double lowestSellOffer, long lowestSellOfferSize,
				double highestBuyOrder, long highestBuyOrderSize, long activeBuyOrders, long activeSellOrders) {
			this.buyPrice = buyPrice;
			this.sellPrice = sellPrice;
			this.at = at;
			this.lowestSellOffer = lowestSellOffer;
			this.lowestSellOfferSize = lowestSellOfferSize;
			this.highestBuyOrder = highestBuyOrder;
			this.highestBuyOrderSize = highestBuyOrderSize;
			this.activeBuyOrders = activeBuyOrders;
			this.activeSellOrders = activeSellOrders;
		}
	}

	/** Lowest Buy-It-Now price of one item. */
	public static final class AuctionPoint {
		double coins;
		long at;

		private AuctionPoint() {
		}

		AuctionPoint(double coins, long at) {
			this.coins = coins;
			this.at = at;
		}
	}

	private int schemaVersion = CURRENT_SCHEMA_VERSION;
	private long bazaarSuccessAt;
	private long auctionSuccessAt;
	private Map<String, BazaarPoint> bazaar = new HashMap<>();
	private Map<String, AuctionPoint> auctions = new HashMap<>();

	public PriceCacheData() {
	}

	public int getSchemaVersion() {
		return schemaVersion;
	}

	long bazaarSuccessAt() {
		return bazaarSuccessAt;
	}

	long auctionSuccessAt() {
		return auctionSuccessAt;
	}

	Map<String, BazaarPoint> bazaar() {
		return bazaar == null ? Map.of() : bazaar;
	}

	Map<String, AuctionPoint> auctions() {
		return auctions == null ? Map.of() : auctions;
	}

	static PriceCacheData of(long bazaarSuccessAt, long auctionSuccessAt,
			Map<String, BazaarPoint> bazaar, Map<String, AuctionPoint> auctions) {
		PriceCacheData data = new PriceCacheData();
		data.bazaarSuccessAt = bazaarSuccessAt;
		data.auctionSuccessAt = auctionSuccessAt;
		data.bazaar = new HashMap<>(bazaar);
		data.auctions = new HashMap<>(auctions);
		return data;
	}
}
