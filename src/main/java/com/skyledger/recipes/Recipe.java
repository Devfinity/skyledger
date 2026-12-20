package com.skyledger.recipes;

import java.util.List;

/**
 * One way to make an item.
 *
 * @param outputCount     how many items one craft makes (at least 1); cost per item is the total divided by this
 * @param ingredients     the ingredients, each id once, with the amounts added up over the grid
 * @param durationSeconds forge time, or 0 for a crafting-grid recipe
 */
public record Recipe(RecipeType type, int outputCount, List<Ingredient> ingredients, int durationSeconds) {

	public Recipe {
		outputCount = Math.max(1, outputCount);
		ingredients = List.copyOf(ingredients);
		durationSeconds = Math.max(0, durationSeconds);
	}
}
