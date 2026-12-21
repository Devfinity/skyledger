package com.skyledger.ui;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Soft support for SkyBlock texture packs such as FurfSky Reborn. Those packs work through the Catharsis mod, which
 * recognises a SkyBlock item by the id stored in the item's custom data (the same place Hypixel puts it). Putting the
 * id on a stack that SkyLedger draws as an icon lets Catharsis restyle it; without Catharsis the data is invisible and
 * the icon stays the plain vanilla item.
 *
 * <p>Nothing here depends on Catharsis or any pack: no class of theirs is referenced. Unverified: the 26.2 names
 * {@code DataComponents.CUSTOM_DATA}, {@code CustomData.of(CompoundTag)}, {@code CompoundTag#putString}, and whether
 * Catharsis reads {@code custom_data.id} on stacks that a mod draws (to be tested in Phase 8 with the packs installed).
 * Only plain items are covered: pets, enchanted books, runes and potions need extra data that SkyLedger does not store.
 */
final class SkyblockStacks {

	private SkyblockStacks() {
	}

	/** Adds {@code id} as custom data. Never throws: on any problem the stack is left as it was. */
	static void tag(ItemStack stack, String skyblockId) {
		if (skyblockId == null || skyblockId.isBlank()) {
			return;
		}
		try {
			CompoundTag tag = new CompoundTag();
			tag.putString("id", skyblockId);
			stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		} catch (RuntimeException e) {
			// Leave the plain vanilla stack.
		}
	}
}
