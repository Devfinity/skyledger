package com.skyledger.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ItemNamesTest {

	@Test
	void namesForBazaarOnlyIds() {
		assertEquals("Legion V (Enchanted Book)", ItemNames.bazaarName("ENCHANTMENT_LEGION_5"));
		assertEquals("Ultimate Wise I (Enchanted Book)", ItemNames.bazaarName("ENCHANTMENT_ULTIMATE_WISE_1"));
		assertEquals("Some Odd Product", ItemNames.bazaarName("SOME_ODD_PRODUCT"));
		assertNull(ItemNames.enchantmentBookName("HYPERION"));
		assertEquals("25", ItemNames.level(25));
	}

	@Test
	void legacyMaterialsBecomeModernItemNames() {
		assertEquals("player_head", LegacyMaterials.modernName("SKULL_ITEM"));
		assertEquals("wooden_sword", LegacyMaterials.modernName("WOOD_SWORD"));
		assertEquals("golden_pickaxe", LegacyMaterials.modernName("GOLD_PICKAXE"));
		assertEquals("diamond_shovel", LegacyMaterials.modernName("DIAMOND_SPADE"));
		assertEquals("diamond_sword", LegacyMaterials.modernName("DIAMOND_SWORD"));
		assertEquals("gold_ingot", LegacyMaterials.modernName("GOLD_INGOT"));
		assertNull(LegacyMaterials.modernName(" "));
		assertNull(LegacyMaterials.modernName(null));
	}
}
