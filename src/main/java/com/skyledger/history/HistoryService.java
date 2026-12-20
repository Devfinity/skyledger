package com.skyledger.history;

import com.skyledger.common.CompletionListener;
import com.skyledger.common.GoalSnapshot;
import com.skyledger.storage.AsyncSaver;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * The goal history. It receives every completed goal through {@link CompletionListener} and keeps it for good.
 *
 * <ul>
 *   <li>Records are never edited. Deleting a list or sidequest does not touch history. The only removal is {@link #clear()},
 *       which the user starts from the Clear history button.</li>
 *   <li>Idempotent per goal id: recording the same goal twice keeps the first record only.</li>
 *   <li>A history file written by a newer version is read-only. Recording then throws, which keeps the goal active
 *       (the {@link CompletionListener} contract), so nothing is lost silently.</li>
 *   <li>Prices in a record are the snapshot taken at completion; they are never recalculated.</li>
 * </ul>
 * All methods run on the client thread; saving happens on a background thread.
 */
public final class HistoryService implements CompletionListener {

	private final HistoryData data;
	private final AsyncSaver<HistoryData> saver;
	private final Clock clock;
	private final boolean readOnly;

	public HistoryService(HistoryData data, AsyncSaver<HistoryData> saver, Clock clock) {
		this.data = data;
		this.saver = saver;
		this.clock = clock;
		this.readOnly = data.getSchemaVersion() > HistoryData.CURRENT_SCHEMA_VERSION;
		data.mutableRecords().removeIf(record -> record == null || !record.isUsable());
	}

	public boolean isReadOnly() {
		return readOnly;
	}

	public Optional<String> lastSaveError() {
		return saver.lastError();
	}

	@Override
	public void onGoalCompleted(GoalSnapshot snapshot) {
		if (readOnly) {
			throw new IllegalStateException("The goal history was written by a newer version of SkyLedger, so it cannot be changed. Update the mod.");
		}
		if (find(snapshot.goalId()).isPresent()) {
			return;
		}
		data.mutableRecords().add(GoalRecord.of(snapshot, clock.millis()));
		saver.save(data);
	}

	/**
	 * Deletes every record. This is the one way a record leaves the history, and only the user's own
	 * "Clear history" button calls it. Refused (throws) when the file is read-only.
	 */
	public void clear() {
		if (readOnly) {
			throw new IllegalStateException("The goal history was written by a newer version of SkyLedger, so it cannot be changed. Update the mod.");
		}
		data.mutableRecords().clear();
		saver.save(data);
	}

	/** All records, newest completion first (ties: most recently recorded first). */
	public List<GoalRecord> records() {
		List<GoalRecord> all = new ArrayList<>(data.mutableRecords());
		all.sort((a, b) -> {
			int byDate = b.getCompletedOn().compareTo(a.getCompletedOn());
			return byDate != 0 ? byDate : Long.compare(b.recordedAtMillis(), a.recordedAtMillis());
		});
		return Collections.unmodifiableList(all);
	}

	public Optional<GoalRecord> find(String goalId) {
		for (GoalRecord record : data.mutableRecords()) {
			if (record.getGoalId().equals(goalId)) {
				return Optional.of(record);
			}
		}
		return Optional.empty();
	}

	public HistoryStats stats() {
		List<GoalRecord> all = data.mutableRecords();
		if (all.isEmpty()) {
			return HistoryStats.EMPTY;
		}
		double coins = 0;
		int withUnpriced = 0;
		long days = 0;
		long fastest = Long.MAX_VALUE;
		long slowest = 0;
		for (GoalRecord record : all) {
			coins += record.getTotalCoins();
			if (record.getUnpricedItems() > 0) {
				withUnpriced++;
			}
			days += record.getDaysTaken();
			fastest = Math.min(fastest, record.getDaysTaken());
			slowest = Math.max(slowest, record.getDaysTaken());
		}
		return new HistoryStats(all.size(), coins, withUnpriced, (double) days / all.size(), fastest, slowest);
	}
}
