package com.skyledger.lists;

import java.util.ArrayList;
import java.util.List;

/** The content of {@code lists.json}. */
public final class ListsData {

	public static final int CURRENT_SCHEMA_VERSION = 1;

	private int schemaVersion = CURRENT_SCHEMA_VERSION;
	private List<PriorityList> lists = new ArrayList<>();

	public ListsData() {
	}

	public int getSchemaVersion() {
		return schemaVersion;
	}

	List<PriorityList> mutableLists() {
		return lists;
	}

	/** Fills in anything a hand-edited or older file left out. Never changes the schema version. */
	void repair() {
		if (lists == null) {
			lists = new ArrayList<>();
		}
		lists.removeIf(list -> list == null);
		for (PriorityList list : lists) {
			list.repair();
		}
	}
}
