package com.skyledger.recipes;

/** One ingredient of a recipe: a recipe-data item id and how many are used. */
public record Ingredient(String id, int amount) {
}
