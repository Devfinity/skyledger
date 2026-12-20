package com.skyledger.sidequests;

import com.skyledger.common.ItemKeys;

import java.util.UUID;

/**
 * One line of a sidequest: an item and how many. A sidequest has no check boxes: it is a small goal that the
 * player completes (or promotes) as a whole. Read access is public; changes go through {@link SidequestService}.
 */
public final class SidequestEntry {

	private String id;
	private String name;
	/** Real SkyBlock item id once the entry is linked; null while only a typed name exists. */
	private String itemId;
	private int quantity = 1;

	/** For Gson. Missing values are repaired by {@link #repair()}. */
	private SidequestEntry() {
	}

	SidequestEntry(String name, int quantity) {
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

	public String getItemId() {
		return itemId;
	}

	public int getQuantity() {
		return quantity;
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
