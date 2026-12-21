package com.skyledger.common;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IconNamesTest {

	@Test
	void materialComesFirstThenTheIdAsVanillaName() {
		assertEquals(List.of("diamond_sword", "hyperion"), IconNames.candidates("DIAMOND_SWORD", "HYPERION"));
	}

	@Test
	void legacyMaterialsAreConverted() {
		assertEquals("golden_sword", IconNames.candidates("GOLD_SWORD", "X").get(0));
		assertEquals("wooden_pickaxe", IconNames.candidates("WOOD_PICKAXE", "X").get(0));
		assertEquals("iron_shovel", IconNames.candidates("IRON_SPADE", "X").get(0));
		assertEquals("diamond_horse_armor", IconNames.candidates("DIAMOND_BARDING", "X").get(0));
	}

	@Test
	void plainIdIsUsedWhenThereIsNoMaterial() {
		assertEquals(List.of("diamond"), IconNames.candidates(null, "DIAMOND"));
		assertEquals(List.of("cobblestone"), IconNames.candidates("", "COBBLESTONE"));
	}

	@Test
	void variantIdsAreNotTriedAsVanillaNames() {
		assertTrue(IconNames.candidates(null, "COAL-1").isEmpty());
		assertTrue(IconNames.candidates(null, "ENCHANTMENT_SHARPNESS_7;x").isEmpty());
	}

	@Test
	void sameNameIsNotListedTwice() {
		assertEquals(List.of("diamond"), IconNames.candidates("DIAMOND", "DIAMOND"));
	}

	@Test
	void nothingKnownGivesNoCandidates() {
		assertTrue(IconNames.candidates(null, null).isEmpty());
		assertTrue(IconNames.candidates("  ", " ").isEmpty());
	}
}
