package com.skyledger.ui;

import com.skyledger.common.IconNames;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
 * <p>No ItemStack is created when this class loads (it is loaded early, from SkyLedgerApp.create, when item components
 * are not bound yet); stacks are only created while drawing.
 *
 * <p>This is the plain vanilla icon (a player head for pets, an enchanted book for books, and so on). Showing the
 * texture-pack look of an item (Furfsky and similar) is a separate planned step, see ARCHITECTURE.md section 7.
 * Unverified 26.2 names used here: {@code BuiltInRegistries.ITEM.getValue(Identifier)} and
 * {@code GuiGraphicsExtractor#item(ItemStack, int, int)}.
 */
public final class ItemIcons {

	public static final int SIZE = 16;

	private static final Map<String, ItemStack> CACHE = new HashMap<>();
	private static boolean skyblockData = true;

	private ItemIcons() {
	}

	/** Whether icon stacks carry the SkyBlock id (for texture packs). Set once at startup from the config. */
	public static void setSkyblockData(boolean enabled) {
		skyblockData = enabled;
		CACHE.clear();
	}

	/**
	 * Draws the icon with its top-left corner at x, y. {@code itemId} is optional: it is tried as a vanilla item name
	 * when the Hypixel material does not give an icon. A paper icon is drawn only when nothing can be identified.
	 */
	public static void draw(GuiGraphicsExtractor graphics, String material, String itemId, int x, int y) {
		graphics.item(stackFor(material, itemId), x, y);
	}

	/** Same as {@link #draw(GuiGraphicsExtractor, String, String, int, int)} without an item id. */
	public static void draw(GuiGraphicsExtractor graphics, String material, int x, int y) {
		draw(graphics, material, null, x, y);
	}

	/** Draws a crafting table icon (the recipe button). */
	public static void drawCraftingTable(GuiGraphicsExtractor graphics, int x, int y) {
		if (craftingTable == null) {
			// Created on first draw, never in a static initializer: stacks need bound item components, which only
			// exist once the game has finished loading its registries (a screen being drawn is well after that).
			craftingTable = new ItemStack(Items.CRAFTING_TABLE);
		}
		graphics.item(craftingTable, x, y);
	}

	private static ItemStack craftingTable;
	private static final Logger LOGGER = LoggerFactory.getLogger("skyledger");

	private static ItemStack stackFor(String material, String itemId) {
		String cacheKey = (material == null ? "" : material) + "|" + (itemId == null ? "" : itemId);
		return CACHE.computeIfAbsent(cacheKey, key -> {
			for (String name : IconNames.candidates(material, itemId)) {
				try {
					Item found = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft", name));
					if (found != null && found != Items.AIR) {
						ItemStack stack = new ItemStack(found);
						if (skyblockData && itemId != null && itemId.matches("[A-Z0-9_]+")) {
							SkyblockStacks.tag(stack, itemId);
						}
						return stack;
					}
				} catch (RuntimeException e) {
					// An odd name: try the next candidate.
				}
			}
			// Logged once per distinct item (the result is cached), so a log shows exactly which items get paper.
			LOGGER.info("No vanilla icon for item id '{}' (material '{}'): showing paper", itemId, material);
			return new ItemStack(Items.PAPER);
		});
	}
}
