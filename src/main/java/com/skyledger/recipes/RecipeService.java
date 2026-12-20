package com.skyledger.recipes;

import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.ItemInfo;
import com.skyledger.common.ItemNames;
import com.skyledger.pricing.PriceLookup;
import com.skyledger.pricing.PriceMethod;
import com.skyledger.pricing.UnavailableReason;
import com.skyledger.pricing.PriceService;
import com.skyledger.pricing.PriceState;
import com.skyledger.pricing.RefreshResult;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Breaks an item down into its recipe and works out what crafting it costs.
 *
 * <p>Rules (ARCHITECTURE.md section 9):
 * <ul>
 *   <li>Recipes are never invented. An item without one is reported as "no recipe", never as free.</li>
 *   <li>Crafting cost and buying cost are separate. The crafting cost goes all the way down to the raw materials
 *       (items without a recipe) and adds up only those, grouped by id, so an intermediate item is never counted
 *       together with its own ingredients.</li>
 *   <li>One craft makes {@code outputCount} items, so the cost per item is the total divided by that number.</li>
 *   <li>When an item has several recipes, the cheapest by current prices is used (a recipe with fewer
 *       unpriced materials wins first). Without any prices the first recipe is used.</li>
 *   <li>A material without a price is counted separately and never as 0 coins.</li>
 *   <li>Recipe loops are cut (the repeated item is treated as a raw material) and the depth and size are capped.</li>
 *   <li>Prices come only through {@link PriceService}, so fresh, stale and unavailable carry through.</li>
 * </ul>
 */
public final class RecipeService {

	public static final int MAX_DEPTH = 12;
	public static final int MAX_NODES = 1500;
	/** Most ids asked of the price service at once. */
	private static final int MAX_PRICE_IDS = 800;

	public enum Status {
		/** The recipes have not been downloaded yet, so nothing can be said about this item. */
		NOT_LOADED,
		/** Recipes are loaded and this item has none. */
		NO_RECIPE,
		OK
	}

	/** A raw material of the whole tree: its total amount over all steps, and what that costs. */
	public record Leaf(String id, String name, double amount, PriceLookup price, Double coins) {
	}

	/**
	 * One line of the step tree.
	 *
	 * @param type           how it is made, or null for a raw material
	 * @param crafts         how many crafts are needed (whole crafts), 0 for a raw material
	 * @param buyCoins       cost of buying this amount directly, or null if there is no price
	 * @param craftCoins     cost of crafting this amount down to the raw materials, or null for a raw material
	 * @param craftIncomplete true if some raw material in craftCoins has no price (so the sum is too low)
	 */
	public record Step(int depth, String id, String name, double amount, RecipeType type, int crafts,
			PriceLookup buy, Double buyCoins, Double craftCoins, boolean craftIncomplete) {
	}

	/**
	 * The result for one item.
	 *
	 * @param recipe       the recipe used for the item itself (null unless status is OK)
	 * @param recipeCount  how many recipes the item has
	 * @param craftCoins   crafting cost of the priced raw materials (too low if {@code unpricedLeaves} is above 0)
	 * @param buyCoins     cost of buying the item directly, or null if it has no price
	 * @param truncated    true if the tree was cut because it was too deep or too large
	 */
	public record Breakdown(Status status, String itemId, String name, int quantity, Recipe recipe, int recipeCount,
			List<Step> steps, List<Leaf> leaves, double craftCoins, int unpricedLeaves, int staleLeaves,
			PriceLookup buy, Double buyCoins, boolean truncated, NpcOffer npc) {
	}

	/** Best way to make one unit of an item: the recipe (null = raw material), coins per unit and unpriced units. */
	private record Plan(Recipe recipe, double coins, double unpriced) {
	}

	private final RecipeSource source;
	private final PriceService prices;
	private final ItemCatalog catalog;

	public RecipeService(RecipeSource source, PriceService prices, ItemCatalog catalog) {
		this.source = source;
		this.prices = prices;
		this.catalog = catalog;
	}

	// ---- recipe data ----

	public boolean isLoaded() {
		return source.isLoaded();
	}

	public boolean isDownloading() {
		return source.isDownloading();
	}

	public int itemCount() {
		return source.itemCount();
	}

	public Optional<String> lastError() {
		return source.lastError();
	}

	public com.skyledger.pricing.PriceStatus priceStatus() {
		return prices.status();
	}

	public void requestRecipeLoad() {
		source.requestLoadIfNeeded();
	}

	public void reloadRecipes() {
		source.requestReload();
	}

	/** True if the item can be crafted, forged or bought from an NPC (so the recipe screen has something to show). */
	public boolean isObtainable(String itemId) {
		return hasRecipe(itemId) || npcOffer(itemId).isPresent();
	}

	public Optional<NpcOffer> npcOffer(String itemId) {
		return source.npcOffer(itemId);
	}

	public boolean hasRecipe(String itemId) {
		return !source.recipesFor(itemId).isEmpty();
	}

	// ---- names ----

	public String nameOf(String id) {
		Optional<ItemInfo> info = catalog.find(id);
		if (info.isEmpty()) {
			info = catalog.find(RecipeIds.priceId(id));
		}
		if (info.isPresent()) {
			return info.get().name();
		}
		return source.displayName(id).orElseGet(() -> ItemNames.bazaarName(id));
	}

	/** The vanilla material to draw an icon for, or null (a paper icon is drawn). */
	public String materialOf(String id) {
		return catalog.find(id).or(() -> catalog.find(RecipeIds.priceId(id))).map(ItemInfo::material).orElse(null);
	}

	// ---- prices ----

	/** Every item id the breakdown of an item may need a price for (all recipes, all levels), as price ids. */
	/**
	 * The price of a recipe id. A vanilla-variant id (COAL-1, INK_SACK-4) is a plain commodity: only a Bazaar price is
	 * accepted for it, because the lowest Buy-It-Now of some odd auction with the same id says nothing about its value.
	 */
	private PriceLookup priceOf(String recipeId) {
		PriceLookup found = prices.lookup(RecipeIds.priceId(recipeId));
		if (RecipeIds.isVariant(recipeId) && found.hasPrice() && found.method() == PriceMethod.AUCTION_LOWEST_BIN) {
			return PriceLookup.unavailable(UnavailableReason.NOT_LISTED);
		}
		return found;
	}

	public Set<String> priceIdsFor(String itemId) {
		Set<String> seen = new LinkedHashSet<>();
		Set<String> visited = new HashSet<>();
		Deque<String[]> queue = new ArrayDeque<>();
		queue.add(new String[] {itemId, "0"});
		while (!queue.isEmpty() && seen.size() < MAX_PRICE_IDS) {
			String[] next = queue.poll();
			String id = next[0];
			int depth = Integer.parseInt(next[1]);
			if (!visited.add(id)) {
				continue;
			}
			seen.add(RecipeIds.priceId(id));
			if (depth >= MAX_DEPTH) {
				continue;
			}
			for (Recipe recipe : source.recipesFor(id)) {
				for (Ingredient ingredient : recipe.ingredients()) {
					queue.add(new String[] {ingredient.id(), Integer.toString(depth + 1)});
				}
			}
		}
		return seen;
	}

	public RefreshResult requestPriceRefresh(String itemId, boolean manual) {
		return prices.requestRefresh(priceIdsFor(itemId), manual);
	}

	// ---- the breakdown ----

	public Breakdown breakdown(String itemId, int quantity) {
		int amount = Math.max(1, quantity);
		String name = nameOf(itemId);
		PriceLookup buy = priceOf(itemId);
		Double buyCoins = buy.hasPrice() ? buy.coins() * amount : null;
		List<Recipe> options = source.recipesFor(itemId);
		if (options.isEmpty()) {
			return new Breakdown(source.isLoaded() ? Status.NO_RECIPE : Status.NOT_LOADED, itemId, name, amount, null, 0,
					List.of(), List.of(), 0, 0, 0, buy, buyCoins, false, source.npcOffer(itemId).orElse(null));
		}

		Map<String, Plan> memo = new HashMap<>();
		Plan rootPlan = plan(itemId, new HashSet<>(), 0, memo);
		Map<String, Double> rawAmounts = new LinkedHashMap<>();
		List<Step> steps = new ArrayList<>();
		boolean[] truncated = new boolean[1];
		int[] nodes = new int[1];
		expand(itemId, amount, 0, new HashSet<>(), memo, rawAmounts, steps, nodes, truncated);

		List<Leaf> leaves = new ArrayList<>();
		double craftCoins = 0;
		int unpriced = 0;
		int stale = 0;
		for (Map.Entry<String, Double> raw : rawAmounts.entrySet()) {
			PriceLookup price = priceOf(raw.getKey());
			Double coins = price.hasPrice() ? price.coins() * raw.getValue() : null;
			if (coins == null) {
				unpriced++;
			} else {
				craftCoins += coins;
				if (price.state() == PriceState.STALE) {
					stale++;
				}
			}
			leaves.add(new Leaf(raw.getKey(), nameOf(raw.getKey()), raw.getValue(), price, coins));
		}
		return new Breakdown(Status.OK, itemId, name, amount, rootPlan.recipe(), options.size(), steps, leaves,
				craftCoins, unpriced, stale, buy, buyCoins, truncated[0], source.npcOffer(itemId).orElse(null));
	}

	/** Chooses the best recipe for one unit of an item, all the way down. Cuts loops and very deep trees. */
	private Plan plan(String id, Set<String> path, int depth, Map<String, Plan> memo) {
		Plan known = memo.get(id);
		if (known != null) {
			return known;
		}
		boolean cut = path.contains(id) || depth >= MAX_DEPTH;
		List<Recipe> options = cut ? List.of() : source.recipesFor(id);
		Plan result;
		if (options.isEmpty()) {
			PriceLookup price = priceOf(id);
			result = price.hasPrice() ? new Plan(null, price.coins(), 0) : new Plan(null, 0, 1);
		} else {
			path.add(id);
			Plan best = null;
			for (Recipe recipe : options) {
				double coins = 0;
				double unpriced = 0;
				for (Ingredient ingredient : recipe.ingredients()) {
					Plan sub = plan(ingredient.id(), path, depth + 1, memo);
					coins += ingredient.amount() * sub.coins() / recipe.outputCount();
					unpriced += ingredient.amount() * sub.unpriced() / recipe.outputCount();
				}
				Plan candidate = new Plan(recipe, coins, unpriced);
				if (best == null || cheaper(candidate, best)) {
					best = candidate;
				}
			}
			path.remove(id);
			result = best;
		}
		if (!cut) {
			memo.put(id, result);
		}
		return result;
	}

	private static boolean cheaper(Plan a, Plan b) {
		if (Math.abs(a.unpriced() - b.unpriced()) > 1e-9) {
			return a.unpriced() < b.unpriced();
		}
		return a.coins() < b.coins() - 1e-9;
	}

	private void expand(String id, double amount, int depth, Set<String> path, Map<String, Plan> memo,
			Map<String, Double> rawAmounts, List<Step> steps, int[] nodes, boolean[] truncated) {
		Plan plan = plan(id, path, depth, memo);
		PriceLookup buy = priceOf(id);
		Double buyCoins = buy.hasPrice() ? buy.coins() * amount : null;
		boolean overLimit = ++nodes[0] > MAX_NODES;
		if (overLimit || depth >= MAX_DEPTH) {
			truncated[0] = true;
		}
		boolean craftable = plan.recipe() != null && !path.contains(id) && !overLimit && depth < MAX_DEPTH;
		if (!craftable) {
			rawAmounts.merge(id, amount, Double::sum);
			steps.add(new Step(depth, id, nameOf(id), amount, null, 0, buy, buyCoins, null, false));
			return;
		}
		Recipe recipe = plan.recipe();
		int crafts = (int) Math.ceil(amount / recipe.outputCount() - 1e-9);
		steps.add(new Step(depth, id, nameOf(id), amount, recipe.type(), Math.max(1, crafts), buy, buyCoins,
				plan.coins() * amount, plan.unpriced() > 1e-9));
		path.add(id);
		for (Ingredient ingredient : recipe.ingredients()) {
			expand(ingredient.id(), amount * ingredient.amount() / recipe.outputCount(), depth + 1, path, memo,
					rawAmounts, steps, nodes, truncated);
		}
		path.remove(id);
	}
}
