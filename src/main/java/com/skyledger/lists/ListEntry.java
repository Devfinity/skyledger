package com.skyledger.lists;

import com.skyledger.common.ItemKeys;

import java.util.UUID;

/**
 * One line of a priority list: an item, how many, and whether it is done.
 *
 * <p>Read access is public. Changes go through {@link ListService}, which is why the setters are
 * package-private.
 */
public final class ListEntry {

	private String id;
	private String name;
	/** Real SkyBlock item id once the entry is linked to an item (added in Phase 3); null until then. */
	private String itemId;
	private int quantity = 1;
	private boolean completed;

	/** For Gson. Missing values are repaired by {@link #repair()}. */
	private ListEntry() {
	}

	ListEntry(String name, int quantity) {
		this.id = UUID.randomUUID().toString();
		this.name = name;
		this.quantity = quantity;
	}

	public String getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	/** The linked SkyBlock item id, or null if the entry only has a typed name. */
	public String getItemId() {
		return itemId;
	}

	public int getQuantity() {
		return quantity;
	}

	public boolean isCompleted() {
		return completed;
	}

	/** What the pricing layer should look up: the linked item id if there is one, else the typed name. */
	public String priceKey() {
		if (itemId != null && !itemId.isBlank()) {
			return itemId;
		}
		return ItemKeys.normalize(name);
	}

	void setName(String name) {
		this.name = name;
	}

	void setQuantity(int quantity) {
		this.quantity = quantity;
	}

	void setCompleted(boolean completed) {
		this.completed = completed;
	}

	/** Fills in anything a hand-edited or older file left out. */
	void repair() {
		if (id == null || id.isBlank()) {
			id = UUID.randomUUID().toString();
		}
		if (name == null) {
			name = "";
		}
		if (quantity < 1) {
			quantity = 1;
		}
	}
}
