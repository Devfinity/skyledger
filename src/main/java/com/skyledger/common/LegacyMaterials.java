package com.skyledger.common;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Hypixel's item list names materials the way Minecraft 1.8 did ({@code SKULL_ITEM}, {@code WOOD_SWORD},
 * {@code INK_SACK}). This turns such a name into the modern item name (the part after {@code minecraft:}),
 * so a screen can draw a matching icon. The result is only a guess at a registry name: the caller must check
 * that the item exists and fall back to a generic icon if it does not.
 */
public final class LegacyMaterials {

	private static final Map<String, String> SPECIAL = new HashMap<>();

	static {
		String[] pairs = {
				"SKULL_ITEM", "player_head", "SKULL", "skeleton_skull", "INK_SACK", "ink_sac",
				"RAW_FISH", "cod", "COOKED_FISH", "cooked_cod", "RAW_CHICKEN", "chicken", "RAW_BEEF", "beef",
				"PORK", "porkchop", "GRILLED_PORK", "cooked_porkchop", "MUSHROOM_SOUP", "mushroom_stew",
				"EXP_BOTTLE", "experience_bottle", "EYE_OF_ENDER", "ender_eye", "ENDER_STONE", "end_stone",
				"SULPHUR", "gunpowder", "SEEDS", "wheat_seeds", "CARROT_ITEM", "carrot", "POTATO_ITEM", "potato",
				"NETHER_STALK", "nether_wart", "NETHER_BRICK_ITEM", "nether_brick", "MELON", "melon_slice",
				"SPECKLED_MELON", "glistering_melon_slice", "WATCH", "clock", "REDSTONE_COMPARATOR", "comparator",
				"DIODE", "repeater", "FIREBALL", "fire_charge", "FIREWORK", "firework_rocket",
				"FIREWORK_CHARGE", "firework_star", "BOOK_AND_QUILL", "writable_book", "LOG", "oak_log",
				"LOG_2", "acacia_log", "LEAVES", "oak_leaves", "LEAVES_2", "acacia_leaves", "WOOD", "oak_planks",
				"SAPLING", "oak_sapling", "WEB", "cobweb", "SNOW_BALL", "snowball", "STORAGE_MINECART", "chest_minecart",
				"POWERED_MINECART", "furnace_minecart", "EXPLOSIVE_MINECART", "tnt_minecart", "SIGN", "oak_sign",
				"WOOD_DOOR", "oak_door", "WOODEN_DOOR", "oak_door", "BED", "red_bed", "EMPTY_MAP", "map", "MAP", "filled_map",
				"BREWING_STAND_ITEM", "brewing_stand", "CAULDRON_ITEM", "cauldron", "FLOWER_POT_ITEM", "flower_pot",
				"THIN_GLASS", "glass_pane", "STAINED_GLASS", "white_stained_glass", "STAINED_GLASS_PANE", "white_stained_glass_pane",
				"WOOL", "white_wool", "CARPET", "white_carpet", "HARD_CLAY", "terracotta", "STAINED_CLAY", "white_terracotta",
				"CLAY_BRICK", "brick", "SMOOTH_BRICK", "stone_bricks", "COBBLE_WALL", "cobblestone_wall",
				"WORKBENCH", "crafting_table", "BURNING_FURNACE", "furnace", "MYCEL", "mycelium", "SOIL", "farmland",
				"LONG_GRASS", "short_grass", "DOUBLE_PLANT", "sunflower", "YELLOW_FLOWER", "dandelion", "RED_ROSE", "poppy",
				"CARROT_STICK", "carrot_on_a_stick", "MONSTER_EGG", "pig_spawn_egg", "MONSTER_EGGS", "infested_stone",
				"BANNER", "white_banner", "STEP", "stone_slab", "WOOD_STEP", "oak_slab", "WOOD_STAIRS", "oak_stairs",
				"FENCE", "oak_fence", "TRAP_DOOR", "oak_trapdoor", "FENCE_GATE", "oak_fence_gate", "PISTON_BASE", "piston",
				"PISTON_STICKY_BASE", "sticky_piston", "ENCHANTMENT_TABLE", "enchanting_table", "WOOD_BUTTON", "oak_button",
				"REDSTONE_TORCH_ON", "redstone_torch", "COMMAND", "command_block", "LEASH", "lead", "NAME_TAG", "name_tag",
				"GOLD_RECORD", "music_disc_13", "GREEN_RECORD", "music_disc_cat", "RECORD_3", "music_disc_blocks",
				"CHEST", "chest", "TRAPPED_CHEST", "trapped_chest", "ENDER_CHEST", "ender_chest", "RAW_MUTTON", "mutton",
				"MUTTON", "cooked_mutton", "RABBIT", "rabbit", "RABBIT_FOOT", "rabbit_foot", "RABBIT_HIDE", "rabbit_hide",
				"EXPLOSIVE", "tnt", "TNT", "tnt", "IRON_FENCE", "iron_bars", "WATER_LILY", "lily_pad", "DEAD_BUSH", "dead_bush",
				"IRON_BARDING", "iron_horse_armor", "GOLD_BARDING", "golden_horse_armor", "DIAMOND_BARDING", "diamond_horse_armor",
				"COAL", "coal", "SKULL_ITEM_WITHER", "wither_skeleton_skull", "LEATHER", "leather", "FEATHER", "feather"
		};
		for (int i = 0; i + 1 < pairs.length; i += 2) {
			SPECIAL.put(pairs[i], pairs[i + 1]);
		}
	}

	private LegacyMaterials() {
	}

	/** The modern item name for a Hypixel material name, or {@code null} for null or blank input. */
	public static String modernName(String legacy) {
		if (legacy == null || legacy.isBlank()) {
			return null;
		}
		String upper = legacy.trim().toUpperCase(Locale.ROOT);
		String special = SPECIAL.get(upper);
		if (special != null) {
			return special;
		}
		String name = upper.toLowerCase(Locale.ROOT);
		if (name.endsWith("_spade")) {
			name = name.substring(0, name.length() - "_spade".length()) + "_shovel";
		}
		if (name.startsWith("wood_") && isTool(name.substring(5))) {
			name = "wooden_" + name.substring(5);
		}
		if (name.startsWith("gold_") && (isTool(name.substring(5)) || isArmor(name.substring(5)))) {
			name = "golden_" + name.substring(5);
		}
		return name;
	}

	private static boolean isTool(String s) {
		return s.equals("sword") || s.equals("pickaxe") || s.equals("axe") || s.equals("shovel") || s.equals("hoe");
	}

	private static boolean isArmor(String s) {
		return s.equals("helmet") || s.equals("chestplate") || s.equals("leggings") || s.equals("boots");
	}
}
