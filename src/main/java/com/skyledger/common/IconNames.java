package com.skyledger.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Works out which vanilla item names (the part after {@code minecraft:}) may stand for a SkyBlock item, best guess
 * first. The screen asks Minecraft's registry about each name in turn and draws the first one that exists.
 *
 * <p>Order: (1) the material Hypixel lists for the item, converted from its 1.8 name; (2) the SkyBlock id itself in
 * lower case, which is the vanilla name for plain items such as DIAMOND or COBBLESTONE. Nothing here is invented:
 * a name only becomes an icon if the real registry has an item of that name.
 */
public final class IconNames {

	private IconNames() {
	}

	/** Candidate vanilla names, best first. Empty when there is no material and no usable id. */
	public static List<String> candidates(String material, String itemId) {
		List<String> result = new ArrayList<>();
		String fromMaterial = LegacyMaterials.modernName(material);
		if (fromMaterial != null) {
			result.add(fromMaterial);
		}
		if (itemId != null && !itemId.isBlank()) {
			String id = itemId.trim().toLowerCase(Locale.ROOT);
			// Only plain registry-style names (letters, digits, underscore). Variant ids like COAL-1 are not.
			if (id.matches("[a-z0-9_]+") && !result.contains(id)) {
				result.add(id);
			}
		}
		return result;
	}
}
