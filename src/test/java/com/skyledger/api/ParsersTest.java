package com.skyledger.api;

import com.skyledger.common.ItemInfo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParsersTest {

	private static final String BAZAAR = "{\"success\":true,\"lastUpdated\":1,\"products\":{"
			+ "\"ENCHANTED_DIAMOND\":{\"product_id\":\"ENCHANTED_DIAMOND\",\"sell_summary\":[{\"amount\":1,\"pricePerUnit\":1.0,\"orders\":1}],"
			+ "\"buy_summary\":[],\"quick_status\":{\"productId\":\"ENCHANTED_DIAMOND\",\"sellPrice\":1100.5,\"buyPrice\":1200.25}},"
			+ "\"BROKEN\":5,\"NOQUICK\":{\"product_id\":\"NOQUICK\"}}}";

	@Test
	void bazaarReadsQuickStatusOnly() throws Exception {
		Map<String, BazaarParser.Quote> quotes = BazaarParser.parse(BAZAAR);
		assertEquals(1, quotes.size());
		assertEquals(1200.25, quotes.get("ENCHANTED_DIAMOND").buyPrice(), 0.0001);
		assertEquals(1100.5, quotes.get("ENCHANTED_DIAMOND").sellPrice(), 0.0001);
	}

	@Test
	void bazaarRejectsBadAnswers() {
		assertThrows(ApiException.class, () -> BazaarParser.parse("{\"success\":false}"));
		assertThrows(ApiException.class, () -> BazaarParser.parse("not json"));
		assertThrows(ApiException.class, () -> BazaarParser.parse("[]"));
		assertThrows(ApiException.class, () -> BazaarParser.parse("{\"success\":true,\"products\":{}}"));
		assertThrows(ApiException.class, () -> BazaarParser.parse("{\"success\":true}"));
	}

	@Test
	void nbtReadsIdAndCount() {
		Optional<ItemNbt.Stack> stack = ItemNbt.read(NbtTestData.itemBytes("ENCHANTED_DIAMOND", 64));
		assertTrue(stack.isPresent());
		assertEquals("ENCHANTED_DIAMOND", stack.get().id());
		assertEquals(64, stack.get().count());
	}

	@Test
	void nbtGarbageGivesEmptyNotAnException() {
		assertFalse(ItemNbt.read("!!!not base64").isPresent());
		assertFalse(ItemNbt.read("AAAA").isPresent());
		assertFalse(ItemNbt.read("").isPresent());
	}

	@Test
	void auctionPageKeepsOnlyBinListingsPerSingleItem() throws Exception {
		String json = NbtTestData.page(0, 3,
				NbtTestData.auction("HYPERION", 1, 900_000_000L, true),
				NbtTestData.auction("HYPERION", 1, 800_000_000L, false),
				NbtTestData.auction("ENCHANTED_DIAMOND", 64, 64_000L, true),
				NbtTestData.auction("PET", 1, 5, true),
				"{\"bin\":true,\"starting_bid\":10,\"item_bytes\":\"garbage\"}");
		AuctionPageParser.Page page = AuctionPageParser.parse(json);
		assertEquals(0, page.page());
		assertEquals(3, page.totalPages());
		assertEquals(2, page.listings().size());
		assertEquals("HYPERION", page.listings().get(0).itemId());
		assertEquals(900_000_000.0, page.listings().get(0).pricePerItem(), 0.0001);
		assertEquals(1000.0, page.listings().get(1).pricePerItem(), 0.0001);
	}

	@Test
	void auctionItemBytesMayBeAnObjectWithData() throws Exception {
		String bytes = NbtTestData.itemBytes("SPONGE", 1);
		String json = "{\"success\":true,\"page\":0,\"totalPages\":1,\"lastUpdated\":1,\"auctions\":["
				+ "{\"bin\":true,\"starting_bid\":500,\"item_bytes\":{\"type\":0,\"data\":\"" + bytes + "\"}}]}";
		assertEquals("SPONGE", AuctionPageParser.parse(json).listings().get(0).itemId());
	}

	@Test
	void auctionRejectsBadAnswers() {
		assertThrows(ApiException.class, () -> AuctionPageParser.parse("{\"success\":true}"));
		assertThrows(ApiException.class, () -> AuctionPageParser.parse("{\"success\":false,\"page\":0,\"totalPages\":1,\"auctions\":[]}"));
	}

	@Test
	void itemListStripsColourCodesAndSkipsDamagedEntries() throws Exception {
		String json = "{\"success\":true,\"items\":[{\"id\":\"HYPERION\",\"name\":\"§6Hyperion\"},{\"id\":\"X\"},5,{\"name\":\"no id\"}]}";
		List<ItemInfo> items = ItemListParser.parse(json);
		assertEquals(1, items.size());
		assertEquals("Hyperion", items.get(0).name());
		assertThrows(ApiException.class, () -> ItemListParser.parse("{\"success\":true,\"items\":[]}"));
	}

	private static final String BAZAAR_BOOKS = "{\"success\":true,\"products\":{\"BOOKED\":{"
			+ "\"buy_summary\":[{\"amount\":50,\"pricePerUnit\":1210.5,\"orders\":3},{\"amount\":9,\"pricePerUnit\":1220.0,\"orders\":1}],"
			+ "\"sell_summary\":[{\"amount\":70,\"pricePerUnit\":1100.0,\"orders\":2}],"
			+ "\"quick_status\":{\"sellPrice\":1105.0,\"buyPrice\":1215.0,\"sellOrders\":12,\"buyOrders\":34}},"
			+ "\"EMPTYBOOKS\":{\"buy_summary\":[],\"sell_summary\":[],\"quick_status\":{\"sellPrice\":1.0,\"buyPrice\":2.0}}}}";

	@Test
	void bazaarReadsBothQuickStatusAndTheTopOfEachOrderBook() throws Exception {
		BazaarParser.Quote q = BazaarParser.parse(BAZAAR_BOOKS).get("BOOKED");
		assertEquals(1215.0, q.buyPrice(), 0.0001);
		assertEquals(1105.0, q.sellPrice(), 0.0001);
		// buy_summary[0] is the lowest sell offer, sell_summary[0] the highest buy order.
		assertEquals(1210.5, q.lowestSellOffer(), 0.0001);
		assertEquals(50, q.lowestSellOfferSize());
		assertEquals(1100.0, q.highestBuyOrder(), 0.0001);
		assertEquals(70, q.highestBuyOrderSize());
		assertEquals(34, q.activeBuyOrders());
		assertEquals(12, q.activeSellOrders());
		BazaarParser.Quote empty = BazaarParser.parse(BAZAAR_BOOKS).get("EMPTYBOOKS");
		assertEquals(0.0, empty.lowestSellOffer(), 0.0001);
		assertEquals(0, empty.highestBuyOrderSize());
	}

	private static String auctionJson(String... auctions) {
		return "{\"success\":true,\"page\":0,\"totalPages\":1,\"lastUpdated\":2000,\"auctions\":[" + String.join(",", auctions) + "]}";
	}

	private static String binAuction(String id, long price, String extra) {
		return "{\"bin\":true,\"starting_bid\":" + price + extra + ",\"item_bytes\":\"" + NbtTestData.itemBytes(id, 1) + "\"}";
	}

	@Test
	void auctionSkipsClaimedAndAlreadyEndedListings() throws Exception {
		AuctionPageParser.Page page = AuctionPageParser.parse(auctionJson(
				binAuction("A", 100, ",\"end\":9999"),
				binAuction("B", 100, ",\"claimed\":true,\"end\":9999"),
				binAuction("C", 100, ",\"end\":1500"),
				binAuction("D", 100, "")));
		assertEquals(2, page.listings().size());
		assertEquals("A", page.listings().get(0).itemId());
		assertEquals("D", page.listings().get(1).itemId());
		assertEquals(4, page.auctionsSeen());
		assertEquals(4, page.withBinField());
	}

	@Test
	void auctionCountsHowManyAuctionsCarryABinField() throws Exception {
		String noBinField = "{\"starting_bid\":5,\"item_bytes\":\"" + NbtTestData.itemBytes("A", 1) + "\"}";
		AuctionPageParser.Page page = AuctionPageParser.parse(auctionJson(noBinField, noBinField));
		assertEquals(2, page.auctionsSeen());
		assertEquals(0, page.withBinField());
		assertTrue(page.listings().isEmpty());
	}
}
