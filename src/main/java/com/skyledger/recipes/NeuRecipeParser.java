package com.skyledger.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reads one item file of NotEnoughUpdates-REPO (MIT licence, see ARCHITECTURE.md section 9) and keeps only its
 * crafting and forge recipes. NPC shops, trades, drops and the like are ignored.
 *
 * <p>Two shapes exist: an old {@code recipe} object (a 3x3 grid with keys A1..C3) and a {@code recipes} array whose
 * entries have a {@code type}. Ingredients look like {@code ENCHANTED_DIAMOND:32}.
 */
public final class NeuRecipeParser {

	private static final String[] GRID = {"A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3"};
	private static final Pattern COLOR_CODE = Pattern.compile("\u00a7.");

	private NeuRecipeParser() {
	}

	/** The recipes of one item file, or empty if it has none that count. Never throws for odd data. */
	public static Optional<RecipeData.StoredItem> parseItem(JsonObject file) {
		String internalName = text(file, "internalname");
		if (internalName == null || internalName.isBlank()) {
			return Optional.empty();
		}
		List<RecipeData.StoredRecipe> recipes = new ArrayList<>();

		if (file.has("recipe") && file.get("recipe").isJsonObject()) {
			JsonObject grid = file.getAsJsonObject("recipe");
			RecipeData.StoredRecipe recipe = grid(grid, number(grid, "count", 1));
			if (recipe != null) {
				recipes.add(recipe);
			}
		}
		if (file.has("recipes") && file.get("recipes").isJsonArray()) {
			for (JsonElement element : file.getAsJsonArray("recipes")) {
				if (!element.isJsonObject()) {
					continue;
				}
				JsonObject entry = element.getAsJsonObject();
				String type = text(entry, "type");
				RecipeData.StoredRecipe found = null;
				if ("crafting".equals(type)) {
					found = grid(entry, number(entry, "count", 1));
				} else if ("forge".equals(type)) {
					found = forge(entry);
				}
				final RecipeData.StoredRecipe recipe = found;
				if (recipe != null && recipes.stream().noneMatch(known -> sameRecipe(known, recipe))) {
					recipes.add(recipe);
				}
			}
		}
		if (recipes.isEmpty()) {
			return Optional.empty();
		}
		String name = text(file, "displayname");
		name = name == null ? "" : COLOR_CODE.matcher(name).replaceAll("").trim();
		return Optional.of(new RecipeData.StoredItem(internalName, name, recipes));
	}

	/**
	 * The coin offers of an NPC item file ({@code npc_shop} recipes whose only cost is coins). Shop lines that cost
	 * items, or that give no clear result, are ignored.
	 */
	public static List<RecipeData.StoredOffer> parseNpcOffers(JsonObject file) {
		List<RecipeData.StoredOffer> offers = new ArrayList<>();
		if (!file.has("recipes") || !file.get("recipes").isJsonArray()) {
			return offers;
		}
		String npc = text(file, "displayname");
		npc = npc == null ? "" : COLOR_CODE.matcher(npc).replaceAll("").replace("(NPC)", "").trim();
		for (JsonElement element : file.getAsJsonArray("recipes")) {
			if (!element.isJsonObject()) {
				continue;
			}
			JsonObject entry = element.getAsJsonObject();
			if (!"npc_shop".equals(text(entry, "type")) || !entry.has("cost") || !entry.get("cost").isJsonArray()
					|| entry.getAsJsonArray("cost").size() != 1) {
				continue;
			}
			String cost = entry.getAsJsonArray("cost").get(0).isJsonPrimitive() ? entry.getAsJsonArray("cost").get(0).getAsString() : null;
			String result = text(entry, "result");
			if (cost == null || result == null || result.isBlank() || !cost.startsWith("SKYBLOCK_COIN:")) {
				continue;
			}
			Ingredient coins = RecipeIds.parseIngredient(cost);
			Ingredient sold = RecipeIds.parseIngredient(result);
			if (coins.amount() > 0 && sold.amount() > 0) {
				offers.add(new RecipeData.StoredOffer(sold.id(), sold.amount(), coins.amount(), npc));
			}
		}
		return offers;
	}

	/** The same recipe can appear both as the old {@code recipe} object and in the {@code recipes} array. */
	private static boolean sameRecipe(RecipeData.StoredRecipe a, RecipeData.StoredRecipe b) {
		return a.type.equals(b.type) && a.count == b.count && a.duration == b.duration && a.in.equals(b.in);
	}

	private static RecipeData.StoredRecipe grid(JsonObject object, int count) {
		Map<String, Integer> amounts = new LinkedHashMap<>();
		for (String key : GRID) {
			String cell = text(object, key);
			if (cell == null || cell.isBlank()) {
				continue;
			}
			Ingredient ingredient = RecipeIds.parseIngredient(cell);
			amounts.merge(ingredient.id(), ingredient.amount(), Integer::sum);
		}
		return stored("CRAFTING", count, 0, amounts);
	}

	private static RecipeData.StoredRecipe forge(JsonObject object) {
		Map<String, Integer> amounts = new LinkedHashMap<>();
		JsonElement inputs = object.get("inputs");
		if (inputs != null && inputs.isJsonArray()) {
			JsonArray array = inputs.getAsJsonArray();
			for (JsonElement input : array) {
				if (input.isJsonPrimitive() && !input.getAsString().isBlank()) {
					Ingredient ingredient = RecipeIds.parseIngredient(input.getAsString());
					amounts.merge(ingredient.id(), ingredient.amount(), Integer::sum);
				}
			}
		}
		return stored("FORGE", number(object, "count", 1), number(object, "duration", 0), amounts);
	}

	private static RecipeData.StoredRecipe stored(String type, int count, int duration, Map<String, Integer> amounts) {
		if (amounts.isEmpty()) {
			return null;
		}
		List<String> in = new ArrayList<>();
		amounts.forEach((id, amount) -> in.add(id + ":" + amount));
		return new RecipeData.StoredRecipe(type, Math.max(1, count), Math.max(0, duration), in);
	}

	private static String text(JsonObject object, String key) {
		JsonElement element = object.get(key);
		return element != null && element.isJsonPrimitive() ? element.getAsString() : null;
	}

	private static int number(JsonObject object, String key, int fallback) {
		JsonElement element = object.get(key);
		if (element != null && element.isJsonPrimitive()) {
			try {
				return (int) Math.min(Integer.MAX_VALUE, Math.max(0, element.getAsLong()));
			} catch (NumberFormatException e) {
				return fallback;
			}
		}
		return fallback;
	}
}
