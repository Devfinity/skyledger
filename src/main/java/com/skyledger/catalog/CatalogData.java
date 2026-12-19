package com.skyledger.catalog;

import com.skyledger.common.ItemInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * The content of {@code items.json}: Hypixel's item list and when it was downloaded, plus the items found
 * later in Bazaar and auction answers (enchantment books, pets, runes, ...) that the item list does not have.
 * Fields added after the first version default to empty when an older file is read.
 */
public final class CatalogData {

	public static final int CURRENT_SCHEMA_VERSION = 1;

	/** One stored item. */
	public static final class Entry {
		private String id;
		private String name;
		private String material;

		private Entry() {
		}

		Entry(String id, String name, String material) {
			this.id = id;
			this.name = name;
			this.material = material;
		}
	}

	private int schemaVersion = CURRENT_SCHEMA_VERSION;
	private long fetchedAtMillis;
	private List<Entry> items = new ArrayList<>();
	private List<Entry> discovered = new ArrayList<>();

	public CatalogData() {
	}

	public int getSchemaVersion() {
		return schemaVersion;
	}

	public long getFetchedAtMillis() {
		return fetchedAtMillis;
	}

	/** Items with a usable id and name; damaged entries are skipped. */
	List<ItemInfo> toItems() {
		return convert(items);
	}

	List<ItemInfo> toDiscovered() {
		return convert(discovered);
	}

	private static List<ItemInfo> convert(List<Entry> entries) {
		List<ItemInfo> result = new ArrayList<>();
		if (entries != null) {
			for (Entry e : entries) {
				if (e != null && e.id != null && !e.id.isBlank() && e.name != null && !e.name.isBlank()) {
					result.add(new ItemInfo(e.id, e.name, e.material));
				}
			}
		}
		return result;
	}

	static CatalogData of(List<ItemInfo> official, List<ItemInfo> discovered, long fetchedAtMillis) {
		CatalogData data = new CatalogData();
		data.fetchedAtMillis = fetchedAtMillis;
		for (ItemInfo item : official) {
			data.items.add(new Entry(item.id(), item.name(), item.material()));
		}
		for (ItemInfo item : discovered) {
			data.discovered.add(new Entry(item.id(), item.name(), item.material()));
		}
		return data;
	}
}
