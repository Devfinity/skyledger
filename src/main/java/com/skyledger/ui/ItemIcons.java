package com.skyledger.ui;

import com.skyledger.common.LegacyMaterials;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws a small item icon for a SkyBlock item, from the Minecraft material Hypixel lists for it.
 *
 * <p>This is the plain vanilla icon (a player head for pets, an enchanted book for books, and so on). Showing the
 * texture-pack look of an item (Furfsky and similar) is a separate planned step, see ARCHITECTURE.md section 7.
 * Unverified 26.2 names used here: {@code BuiltInRegistries.ITEM.getValue(Identifier)} and
 * {@code GuiGraphicsExtractor#item(ItemStack, int, int)}.
 */
public final class ItemIcons {

	public static final int SIZE = 16;

	private static final Map<String, ItemStack> CACHE = new HashMap<>();

	private ItemIcons() {
	}

	/** Draws the icon with its top-left corner at x, y. A missing or unknown material draws a paper icon. */
	public static void draw(GuiGraphicsExtractor graphics, String material, int x, int y) {
		graphics.item(stackFor(material), x, y);
	}

	/** Draws a crafting table icon (the recipe button). */
	public static void drawCraftingTable(GuiGraphicsExtractor graphics, int x, int y) {
		graphics.item(CRAFTING_TABLE, x, y);
	}

	private static final ItemStack CRAFTING_TABLE = new ItemStack(Items.CRAFTING_TABLE);

	private static ItemStack stackFor(String material) {
		return CACHE.computeIfAbsent(material == null ? "" : material, key -> {
			Item item = Items.PAPER;
			String modern = LegacyMaterials.modernName(key);
			if (modern != null) {
				try {
					Item found = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft", modern));
					if (found != null && found != Items.AIR) {
						item = found;
					}
				} catch (RuntimeException e) {
					// An odd material name: keep the paper icon.
				}
			}
			return new ItemStack(item);
		});
	}
}
