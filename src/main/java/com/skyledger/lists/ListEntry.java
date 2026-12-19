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
	/** Real SkyBlock item id once the player linked the entry to an item; null while only a typed name exists. */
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

	public boolean isLinked() {
		return itemId != null && !itemId.isBlank();
	}

	/** What goal snapshots record as the item's identity: the item id, or the normalized typed name if unlinked. */
	public String snapshotKey() {
		return isLinked() ? itemId : ItemKeys.normalize(name);
	}

	void setName(String name) {
		this.name = name;
	}

	void setQuantity(int quantity) {
		this.quantity = quantity;
	}

	void link(String itemId, String canonicalName) {
		this.itemId = itemId;
		this.name = canonicalName;
	}

	void unlink() {
		this.itemId = null;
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
