package com.skyledger.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.skyledger.common.ItemInfo;
import com.skyledger.common.ItemNames;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Decides under which key an auctioned item is priced.
 *
 * <p>Most items have an id of their own ({@code HYPERION}) and that id is the key. A few ids stand for a whole
 * family ({@code PET}, {@code ENCHANTED_BOOK}, {@code RUNE}, {@code POTION}, {@code ATTRIBUTE_SHARD}); for those the
 * key is built from the item's own data so that different members never share a price:
 * <ul>
 *   <li>pet: {@code PET_<TYPE>_<TIER>} (for example {@code PET_PENGUIN_LEGENDARY}), level 1 only;</li>
 *   <li>enchanted book with exactly one enchantment: {@code ENCHANTMENT_<NAME>_<LEVEL>}, the same id the Bazaar uses;</li>
 *   <li>rune: {@code RUNE_<NAME>_<LEVEL>};</li>
 *   <li>potion: {@code POTION_<NAME>_<LEVEL>} plus flags;</li>
 *   <li>attribute shard with one attribute: {@code ATTRIBUTE_SHARD_<NAME>_<LEVEL>}.</li>
 * </ul>
 * A member that cannot be told apart (a book with several enchantments, a pet with a skin or a tier boost, ...) is
 * left out: an uncertain price is worse than none. The attribute names ({@code petInfo}, {@code enchantments},
 * {@code runes}, {@code potion}, {@code attributes}) are my understanding of the format and are unverified against live data.
 */
public final class AuctionItemKeys {

	/** The key to price an item under, and (for family members) a catalog entry the player can pick. */
	public record Resolved(String key, ItemInfo discovered) {
	}

	/** Ids that are a family but that I do not know how to tell apart; such listings are skipped. */
	static final Set<String> UNSUPPORTED_FAMILIES = Set.of(
			"PET_SKIN", "NEW_YEAR_CAKE", "PARTY_HAT_CRAB", "PARTY_HAT_CRAB_ANIMATED", "PARTY_HAT_SLOTH", "BALLOON_HAT_2024",
			"BALLOON_HAT_2025");

	/** Pets below this much experience are level 1 (level 2 needs 100 xp or more, depending on rarity). */
	static final double LEVEL_ONE_XP_LIMIT = 100;

	private static final String TIER_BOOST = "PET_ITEM_TIER_BOOST";

	private AuctionItemKeys() {
	}

	/** True for keys built here that are normally not on the Bazaar: pets, runes, potions and attribute shards. */
	public static boolean isAuctionOnlyKey(String key) {
		return key.startsWith("PET_") || key.startsWith("RUNE_") || key.startsWith("POTION_") || key.startsWith("ATTRIBUTE_SHARD_");
	}

	public static Optional<Resolved> resolve(ItemNbt.Stack stack) {
		String id = stack.id();
		Map<String, Object> extra = stack.extra();
		switch (id) {
			case "PET":
				return pet(extra);
			case "ENCHANTED_BOOK":
				return single(extra.get("enchantments"), "ENCHANTMENT_", null, "ENCHANTED_BOOK", true);
			case "RUNE":
			case "UNIQUE_RUNE":
				return single(extra.get("runes"), "RUNE_", " Rune", "NETHER_STAR", false);
			case "ATTRIBUTE_SHARD":
				return single(extra.get("attributes"), "ATTRIBUTE_SHARD_", " (Attribute Shard)", "PRISMARINE_SHARD", false);
			case "POTION":
				return potion(extra);
			default:
				if (UNSUPPORTED_FAMILIES.contains(id)) {
					return Optional.empty();
				}
				return Optional.of(new Resolved(id, null));
		}
	}

	private static Optional<Resolved> pet(Map<String, Object> extra) {
		Object info = extra.get("petInfo");
		if (!(info instanceof String json)) {
			return Optional.empty();
		}
		try {
			JsonElement parsed = JsonParser.parseString(json);
			if (!parsed.isJsonObject()) {
				return Optional.empty();
			}
			JsonObject pet = parsed.getAsJsonObject();
			String type = JsonFields.getString(pet, "type");
			String tier = JsonFields.getString(pet, "tier");
			if (type == null || tier == null || type.isBlank() || tier.isBlank()) {
				return Optional.empty();
			}
			// Level 1 only (your decision, 2026-12-19). Every rarity needs at least 100 xp for level 2, so a pet
			// with less than that is certainly level 1. A pet without a readable xp value is left out.
			double exp = JsonFields.getDouble(pet, "exp", -1);
			if (exp < 0 || exp >= LEVEL_ONE_XP_LIMIT) {
				return Optional.empty();
			}
			// A skinned pet or one with a tier boost costs more than its plain version; leave those out.
			String skin = JsonFields.getString(pet, "skin");
			String held = JsonFields.getString(pet, "heldItem");
			if ((skin != null && !skin.isBlank()) || TIER_BOOST.equals(held)) {
				return Optional.empty();
			}
			String key = "PET_" + clean(type) + "_" + clean(tier);
			String name = ItemNames.titleCase(type) + " (" + ItemNames.titleCase(tier) + " Pet, level 1 only)";
			return Optional.of(new Resolved(key, new ItemInfo(key, name, "SKULL_ITEM")));
		} catch (RuntimeException e) {
			return Optional.empty();
		}
	}

	/** Items whose data holds one compound of {@code name: level}; exactly one entry means an unambiguous item. */
	private static Optional<Resolved> single(Object compound, String prefix, String nameSuffix, String material, boolean book) {
		if (!(compound instanceof Map<?, ?> map) || map.size() != 1) {
			return Optional.empty();
		}
		Map.Entry<?, ?> entry = map.entrySet().iterator().next();
		if (!(entry.getKey() instanceof String name) || !(entry.getValue() instanceof Number level) || name.isBlank()) {
			return Optional.empty();
		}
		String key = prefix + clean(name) + "_" + level.longValue();
		String display = book
				? ItemNames.enchantmentBookName(key)
				: ItemNames.titleCase(name) + nameSuffix + " " + level.longValue();
		return display == null ? Optional.empty() : Optional.of(new Resolved(key, new ItemInfo(key, display, material)));
	}

	private static Optional<Resolved> potion(Map<String, Object> extra) {
		if (!(extra.get("potion") instanceof String name) || name.isBlank()) {
			return Optional.empty();
		}
		long level = extra.get("potion_level") instanceof Number n ? n.longValue() : 1;
		StringBuilder key = new StringBuilder("POTION_").append(clean(name)).append('_').append(level);
		StringBuilder display = new StringBuilder(ItemNames.titleCase(name)).append(" Potion ").append(ItemNames.level(level));
		for (String flag : new String[] {"enhanced", "extended", "splash"}) {
			if (extra.get(flag) instanceof Number n && n.intValue() != 0) {
				key.append('_').append(flag.toUpperCase(Locale.ROOT));
				display.append(" (").append(ItemNames.titleCase(flag)).append(')');
			}
		}
		return Optional.of(new Resolved(key.toString(), new ItemInfo(key.toString(), display.toString(), "POTION")));
	}

	private static String clean(String s) {
		return s.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
	}
}
