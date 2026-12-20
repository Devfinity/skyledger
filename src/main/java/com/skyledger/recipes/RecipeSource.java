package com.skyledger.recipes;

import java.util.List;
import java.util.Optional;

/**
 * Where recipes come from. The rest of the mod only sees this interface, so the data source can change without
 * touching the cost calculation. Never invents a recipe: an item without one returns an empty list.
 */
public interface RecipeSource {

	/** True once recipe data is available in memory (downloaded now or read from the cache). */
	boolean isLoaded();

	/** All known recipes for an item id (empty if none, or if nothing is loaded yet). Never blocks. */
	List<Recipe> recipesFor(String itemId);

	/** The cheapest NPC that sells an item for coins, if any. Never blocks. */
	Optional<NpcOffer> npcOffer(String itemId);

	/** The name the recipe data gives an item, if it has one. */
	Optional<String> displayName(String itemId);

	/** Starts a background download when there is no data or it is old. Cheap to call often. */
	void requestLoadIfNeeded();

	/** Starts a download now, unless one is already running. */
	void requestReload();

	boolean isDownloading();

	/** How many items have at least one recipe. */
	int itemCount();

	/** The reason the last download failed, or empty. */
	Optional<String> lastError();
}
