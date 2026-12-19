package com.skyledger.common;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Readable names for item ids that Hypixel does not give a name (enchantment books, pets, ...). */
public final class ItemNames {

	private static final Pattern ENCHANTMENT_ID = Pattern.compile("^ENCHANTMENT_(.+)_(\\d+)$");
	private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X",
			"XI", "XII", "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX"};

	private ItemNames() {
	}

	/** "ultimate_legion" or "ULTIMATE_LEGION" becomes "Ultimate Legion". */
	public static String titleCase(String idLike) {
		StringBuilder out = new StringBuilder();
		for (String word : idLike.trim().split("[_\\s]+")) {
			if (word.isEmpty()) {
				continue;
			}
			if (out.length() > 0) {
				out.append(' ');
			}
			out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1).toLowerCase(Locale.ROOT));
		}
		return out.toString();
	}

	/** 5 becomes "V"; levels above 20 stay as digits. */
	public static String level(long level) {
		return level >= 1 && level < ROMAN.length ? ROMAN[(int) level] : Long.toString(level);
	}

	/** "Legion V (Enchanted Book)" for the id "ENCHANTMENT_LEGION_5"; null if the id is not an enchantment id. */
	public static String enchantmentBookName(String enchantmentId) {
		Matcher m = ENCHANTMENT_ID.matcher(enchantmentId);
		if (!m.matches()) {
			return null;
		}
		return titleCase(m.group(1)) + " " + level(Long.parseLong(m.group(2))) + " (Enchanted Book)";
	}

	/** A name for a Bazaar product that the item list does not contain. */
	public static String bazaarName(String productId) {
		String book = enchantmentBookName(productId);
		return book != null ? book : titleCase(productId);
	}
}
