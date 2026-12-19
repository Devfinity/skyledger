package com.skyledger.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import com.skyledger.common.ItemInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads one page of {@code /skyblock/auctions}. Only Buy-It-Now listings are kept, and each is
 * reduced to a SkyBlock item id and a price per single item.
 *
 * <p>Items whose id does not identify one product (pets, enchanted books, runes, potions, ...) are priced
 * under a key built from their own data, see {@link AuctionItemKeys}.
 */
public final class AuctionPageParser {

	/** One Buy-It-Now listing. */
	public record Listing(String itemId, double pricePerItem) {
	}

	/**
	 * @param auctionsSeen  auction objects in the page
	 * @param withBinField  how many of them carried a boolean {@code bin} field. The documentation's sample for
	 *                      this endpoint has no such field, so a page with auctions but none with it means the
	 *                      format is not what we expect, and the scan must not pretend there are no BIN listings.
	 * @param discovered    family members (pets, books, runes, ...) seen on this page, for the item search
	 */
	public record Page(int page, int totalPages, long lastUpdated, List<Listing> listings,
			int auctionsSeen, int withBinField, List<ItemInfo> discovered) {
	}

	private AuctionPageParser() {
	}

	/** The API documentation shows item_bytes as an object with a "data" string; older answers use a plain string. Accept both. */
	private static String itemBytes(JsonObject auction) {
		String plain = JsonFields.getString(auction, "item_bytes");
		if (plain != null) {
			return plain;
		}
		JsonObject nested = JsonFields.getObject(auction, "item_bytes");
		return nested == null ? null : JsonFields.getString(nested, "data");
	}

	public static Page parse(String json) throws ApiException {
		JsonObject root = JsonFields.parseObject(json, "Auctions");
		int page = (int) JsonFields.getLong(root, "page", -1);
		int totalPages = (int) JsonFields.getLong(root, "totalPages", -1);
		long lastUpdated = JsonFields.getLong(root, "lastUpdated", 0);
		JsonElement auctions = root.get("auctions");
		if (page < 0 || totalPages < 1 || auctions == null || !auctions.isJsonArray()) {
			throw new ApiException("Auctions: the answer is missing page, totalPages or auctions");
		}
		JsonArray array = auctions.getAsJsonArray();
		List<Listing> listings = new ArrayList<>();
		Map<String, ItemInfo> discovered = new LinkedHashMap<>();
		int seen = 0;
		int withBin = 0;
		for (JsonElement element : array) {
			if (!element.isJsonObject()) {
				continue;
			}
			JsonObject auction = element.getAsJsonObject();
			seen++;
			if (auction.has("bin") && auction.get("bin").isJsonPrimitive() && auction.get("bin").getAsJsonPrimitive().isBoolean()) {
				withBin++;
			}
			if (!JsonFields.getBoolean(auction, "bin", false)) {
				continue;
			}
			// Only live listings: not already claimed, and not past their end time (both in the API's own clock).
			if (JsonFields.getBoolean(auction, "claimed", false)) {
				continue;
			}
			long end = JsonFields.getLong(auction, "end", 0);
			if (end > 0 && lastUpdated > 0 && end <= lastUpdated) {
				continue;
			}
			double startingBid = JsonFields.getDouble(auction, "starting_bid", 0);
			String bytes = itemBytes(auction);
			if (startingBid <= 0 || bytes == null) {
				continue;
			}
			Optional<ItemNbt.Stack> stack = ItemNbt.read(bytes);
			if (stack.isEmpty()) {
				continue;
			}
			Optional<AuctionItemKeys.Resolved> resolved = AuctionItemKeys.resolve(stack.get());
			if (resolved.isEmpty()) {
				continue;
			}
			listings.add(new Listing(resolved.get().key(), startingBid / stack.get().count()));
			if (resolved.get().discovered() != null) {
				discovered.putIfAbsent(resolved.get().key(), resolved.get().discovered());
			}
		}
		return new Page(page, totalPages, lastUpdated, listings, seen, withBin, new ArrayList<>(discovered.values()));
	}
}
