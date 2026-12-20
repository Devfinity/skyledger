package com.skyledger.history;

import java.util.ArrayList;
import java.util.List;

/** The content of {@code history.json}. */
public final class HistoryData {

	public static final int CURRENT_SCHEMA_VERSION = 1;

	private int schemaVersion = CURRENT_SCHEMA_VERSION;
	private List<GoalRecord> records = new ArrayList<>();

	public HistoryData() {
	}

	public int getSchemaVersion() {
		return schemaVersion;
	}

	List<GoalRecord> mutableRecords() {
		if (records == null) {
			records = new ArrayList<>();
		}
		return records;
	}
}
