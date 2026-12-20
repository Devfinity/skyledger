package com.skyledger.recipes;

import java.util.regex.Pattern;

/** Small helpers for the ids used in recipe data. */
public final class RecipeIds {

	private static final Pattern VANILLA_VARIANT = Pattern.compile("([A-Z0-9_]+)-(\\d+)");

	private RecipeIds() {
	}

	/**
	 * The id to ask the price service about. Recipe data writes vanilla variants as {@code INK_SACK-4}; the market
	 * writes them {@code INK_SACK:4}. <b>Unverified</b> against the live Bazaar: if a variant has no such product
	 * it simply has no price, it is never guessed.
	 */
	public static String priceId(String recipeId) {
		var matcher = VANILLA_VARIANT.matcher(recipeId);
		return matcher.matches() ? matcher.group(1) + ":" + matcher.group(2) : recipeId;
	}

	/** Splits {@code ID:count} at the last colon. A missing or broken count means 1. */
	public static Ingredient parseIngredient(String text) {
		String trimmed = text.trim();
		int colon = trimmed.lastIndexOf(':');
		if (colon > 0) {
			try {
				int amount = Integer.parseInt(trimmed.substring(colon + 1).trim());
				if (amount >= 1) {
					return new Ingredient(trimmed.substring(0, colon).trim(), amount);
				}
				return new Ingredient(trimmed.substring(0, colon).trim(), 1);
			} catch (NumberFormatException e) {
				// Not a count: the colon belongs to the id.
			}
		}
		return new Ingredient(trimmed, 1);
	}

	/** True for a vanilla-variant id such as COAL-1 or INK_SACK-4. */
	public static boolean isVariant(String recipeId) {
		return VANILLA_VARIANT.matcher(recipeId).matches();
	}
}
