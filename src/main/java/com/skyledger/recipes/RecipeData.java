package com.skyledger.recipes;

import java.util.ArrayList;
import java.util.List;

/**
 * The content of {@code recipes.json}: a compact copy of the crafting and forge recipes, and when it was downloaded.
 * Only items that have a recipe are stored (a few thousand), not the whole recipe repository.
 */
public final class RecipeData {

	public static final int CURRENT_SCHEMA_VERSION = 2;

	/** One stored recipe: type name, output count, forge seconds and "ID:amount" ingredients. */
	public static final class StoredRecipe {
		String type;
		int count = 1;
		int duration;
		List<String> in = new ArrayList<>();

		private StoredRecipe() {
		}

		StoredRecipe(String type, int count, int duration, List<String> in) {
			this.type = type;
			this.count = count;
			this.duration = duration;
			this.in = in;
		}
	}

	/** One stored item with its recipes. */
	public static final class StoredItem {
		String id;
		String name;
		List<StoredRecipe> recipes = new ArrayList<>();

		private StoredItem() {
		}

		StoredItem(String id, String name, List<StoredRecipe> recipes) {
			this.id = id;
			this.name = name;
			this.recipes = recipes;
		}

		public String id() {
			return id;
		}
	}

	/** One NPC shop line: what is sold, how many come per purchase, the price in coins, and the NPC. */
	public static final class StoredOffer {
		String item;
		int count = 1;
		double coins;
		String npc;

		private StoredOffer() {
		}

		StoredOffer(String item, int count, double coins, String npc) {
			this.item = item;
			this.count = count;
			this.coins = coins;
			this.npc = npc;
		}
	}

	private int schemaVersion = CURRENT_SCHEMA_VERSION;
	/** Where the content comes from, written into the file so it is clear to anyone who opens it. */
	private String source = "NotEnoughUpdates-REPO (https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO), MIT licence, Copyright (c) 2020 Moulberry. "
			+ "Only crafting recipes, forge recipes, item display names and coin prices of NPC shops are kept.";
	private List<StoredOffer> npcOffers = new ArrayList<>();
	private long fetchedAtMillis;
	private List<StoredItem> items = new ArrayList<>();

	public RecipeData() {
	}

	static RecipeData of(List<StoredItem> items, List<StoredOffer> offers, long fetchedAtMillis) {
		RecipeData data = new RecipeData();
		data.npcOffers = new ArrayList<>(offers);
		data.items = new ArrayList<>(items);
		data.fetchedAtMillis = fetchedAtMillis;
		return data;
	}

	public int getSchemaVersion() {
		return schemaVersion;
	}

	public long getFetchedAtMillis() {
		return fetchedAtMillis;
	}

	List<StoredOffer> npcOffers() {
		return npcOffers == null ? List.of() : npcOffers;
	}

	List<StoredItem> items() {
		return items == null ? List.of() : items;
	}
}
