package com.skyledger.common;

import java.util.Locale;

/** Helpers for the text that identifies an item to the pricing layer. */
public final class ItemKeys {

	private ItemKeys() {
	}

	/**
	 * Normalises a typed item name so that "Enchanted  Diamond" and "enchanted diamond" are the same key.
	 * Returns an empty string for null or blank input.
	 */
	public static String normalize(String name) {
		if (name == null) {
			return "";
		}
		return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
	}
}
