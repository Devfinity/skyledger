package com.skyledger.sidequests;

import java.util.ArrayList;
import java.util.List;

/** The content of {@code sidequests.json}. */
public final class SidequestsData {

	public static final int CURRENT_SCHEMA_VERSION = 1;

	private int schemaVersion = CURRENT_SCHEMA_VERSION;
	private List<Sidequest> sidequests = new ArrayList<>();

	public SidequestsData() {
	}

	public int getSchemaVersion() {
		return schemaVersion;
	}

	List<Sidequest> mutableSidequests() {
		return sidequests;
	}

	/** Fills in anything a hand-edited file left out. Never changes the schema version. */
	void repair() {
		if (sidequests == null) {
			sidequests = new ArrayList<>();
		}
		sidequests.removeIf(quest -> quest == null);
		for (Sidequest quest : sidequests) {
			quest.repair();
		}
	}
}
