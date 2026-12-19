package com.skyledger.api;

import com.skyledger.common.ItemInfo;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuctionItemKeysTest {

	private static Optional<AuctionItemKeys.Resolved> resolve(String itemBytes) {
		return AuctionItemKeys.resolve(ItemNbt.read(itemBytes).orElseThrow());
	}

	@Test
	void anOrdinaryItemIsPricedUnderItsOwnId() {
		AuctionItemKeys.Resolved r = resolve(NbtTestData.itemBytes("HYPERION", 1)).orElseThrow();
		assertEquals("HYPERION", r.key());
		assertEquals(null, r.discovered());
	}

	@Test
	void aPetIsPricedByTypeAndTierAndOffersACatalogEntry() {
		AuctionItemKeys.Resolved r = resolve(NbtTestData.pet("PENGUIN", "LEGENDARY", null, null)).orElseThrow();
		assertEquals("PET_PENGUIN_LEGENDARY", r.key());
		ItemInfo info = r.discovered();
		assertEquals("PET_PENGUIN_LEGENDARY", info.id());
		assertEquals("Penguin (Legendary Pet, level 1 only)", info.name());
		assertEquals("SKULL_ITEM", info.material());
	}

	@Test
	void differentPetTiersNeverShareAKey() {
		String epic = resolve(NbtTestData.pet("PENGUIN", "EPIC", null, null)).orElseThrow().key();
		String legendary = resolve(NbtTestData.pet("PENGUIN", "LEGENDARY", null, null)).orElseThrow().key();
		assertTrue(!epic.equals(legendary));
	}

	@Test
	void skinnedPetsTierBoostedPetsAndPetsWithoutInfoAreLeftOut() {
		assertTrue(resolve(NbtTestData.pet("PENGUIN", "EPIC", "PENGUIN_SKIN", null)).isEmpty());
		assertTrue(resolve(NbtTestData.pet("PENGUIN", "EPIC", null, "PET_ITEM_TIER_BOOST")).isEmpty());
		assertTrue(resolve(NbtTestData.itemBytes("PET", 1)).isEmpty());
		// A held item that is not a tier boost does not change the pet's price key.
		assertEquals("PET_PENGUIN_EPIC", resolve(NbtTestData.pet("PENGUIN", "EPIC", null, "PET_ITEM_FOOD")).orElseThrow().key());
	}

	@Test
	void onlyLevelOnePetsAreKept() {
		assertEquals("PET_PENGUIN_EPIC", resolve(NbtTestData.pet("PENGUIN", "EPIC", null, null, 0)).orElseThrow().key());
		assertEquals("PET_PENGUIN_EPIC", resolve(NbtTestData.pet("PENGUIN", "EPIC", null, null, 99.5)).orElseThrow().key());
		assertTrue(resolve(NbtTestData.pet("PENGUIN", "EPIC", null, null, 100)).isEmpty());
		assertTrue(resolve(NbtTestData.pet("PENGUIN", "EPIC", null, null, 18_608_500)).isEmpty());
	}

	@Test
	void aSingleEnchantmentBookUsesTheBazaarId() {
		AuctionItemKeys.Resolved r = resolve(NbtTestData.withCompound("ENCHANTED_BOOK", "enchantments", "ultimate_legion", "1")).orElseThrow();
		assertEquals("ENCHANTMENT_ULTIMATE_LEGION_1", r.key());
		assertEquals("Ultimate Legion I (Enchanted Book)", r.discovered().name());
		assertEquals("ENCHANTED_BOOK", r.discovered().material());
	}

	@Test
	void aBookWithSeveralEnchantmentsIsLeftOut() {
		assertTrue(resolve(NbtTestData.withCompound("ENCHANTED_BOOK", "enchantments", "sharpness", "6", "protection", "6")).isEmpty());
		assertTrue(resolve(NbtTestData.itemBytes("ENCHANTED_BOOK", 1)).isEmpty());
	}

	@Test
	void runesAndPotionsGetKeysFromTheirOwnData() {
		AuctionItemKeys.Resolved rune = resolve(NbtTestData.withCompound("RUNE", "runes", "MUSIC", "3")).orElseThrow();
		assertEquals("RUNE_MUSIC_3", rune.key());
		assertEquals("Music Rune 3", rune.discovered().name());
		AuctionItemKeys.Resolved potion = resolve(NbtTestData.potion("jump", 2)).orElseThrow();
		assertEquals("POTION_JUMP_2", potion.key());
		assertEquals("Jump Potion II", potion.discovered().name());
		assertNotNull(potion.discovered().material());
	}

	@Test
	void familiesIDoNotKnowHowToTellApartAreStillSkipped() {
		assertTrue(resolve(NbtTestData.itemBytes("PARTY_HAT_CRAB", 1)).isEmpty());
	}

	@Test
	void aPageKeepsPetListingsUnderTheirKeysAndReportsThemForTheCatalog() throws Exception {
		String json = NbtTestData.page(0, 1,
				NbtTestData.auctionOf(NbtTestData.pet("PENGUIN", "LEGENDARY", null, null), 2_000_000),
				NbtTestData.auctionOf(NbtTestData.pet("PENGUIN", "LEGENDARY", null, null), 1_500_000),
				NbtTestData.auctionOf(NbtTestData.withCompound("ENCHANTED_BOOK", "enchantments", "ultimate_legion", "1"), 900_000));
		AuctionPageParser.Page page = AuctionPageParser.parse(json);
		assertEquals(3, page.listings().size());
		assertEquals("PET_PENGUIN_LEGENDARY", page.listings().get(0).itemId());
		assertEquals(2, page.discovered().size());
	}
}
