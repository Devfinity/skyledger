package com.skyledger.history;

import com.skyledger.common.GoalSnapshot;
import com.skyledger.common.GoalType;
import com.skyledger.storage.AsyncSaver;
import com.skyledger.storage.JsonFileStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HistoryServiceTest {

	@TempDir
	Path dir;

	private AsyncSaver<HistoryData> saver;
	private JsonFileStore<HistoryData> store;
	private final Clock clock = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC);

	@BeforeEach
	void setUp() {
		store = new JsonFileStore<>(dir.resolve("history.json"), HistoryData.class, HistoryData::new);
		saver = new AsyncSaver<>(store, "test-history");
	}

	@AfterEach
	void close() {
		saver.close();
	}

	private static GoalSnapshot goal(String id, String name, String created, String completed, double coins, int unpriced) {
		return new GoalSnapshot(id, GoalType.PRIORITY_LIST, name, LocalDate.parse(created), LocalDate.parse(completed),
				List.of(new GoalSnapshot.Item("Diamond", "DIAMOND", 4, 10.0, "BAZAAR_INSTANT_BUY", "FRESH", Instant.parse("2026-12-19T09:00:00Z")),
						new GoalSnapshot.Item("Custom thing", null, 1, null, null, "UNAVAILABLE", null)),
				coins, unpriced);
	}

	private HistoryService service() {
		return new HistoryService(store.load(), saver, clock);
	}

	@Test
	void aCompletedGoalIsRecordedWithItsSnapshot() {
		HistoryService history = service();
		history.onGoalCompleted(goal("g1", "Armor", "2026-12-10", "2026-12-15", 40, 1));
		GoalRecord record = history.find("g1").orElseThrow();
		assertEquals("Armor", record.getName());
		assertEquals(GoalType.PRIORITY_LIST, record.getType());
		assertEquals(LocalDate.parse("2026-12-10"), record.getCreatedOn());
		assertEquals(LocalDate.parse("2026-12-15"), record.getCompletedOn());
		assertEquals(5, record.getDaysTaken());
		assertEquals(40.0, record.getTotalCoins());
		assertEquals(1, record.getUnpricedItems());
		assertEquals(2, record.getItems().size());
		GoalRecord.Line diamond = record.getItems().get(0);
		assertEquals(10.0, diamond.getUnitCoins().doubleValue());
		assertEquals(40.0, diamond.getLineCoins().doubleValue());
		assertEquals("BAZAAR_INSTANT_BUY", diamond.getPriceMethod());
		assertEquals(Instant.parse("2026-12-19T09:00:00Z"), diamond.getPriceFetchedAt());
		// A line with no price stays "no price", never 0.
		GoalRecord.Line custom = record.getItems().get(1);
		assertNull(custom.getUnitCoins());
		assertNull(custom.getLineCoins());
	}

	@Test
	void recordingTheSameGoalTwiceKeepsTheFirstRecord() {
		HistoryService history = service();
		history.onGoalCompleted(goal("g1", "Armor", "2026-12-10", "2026-12-15", 40, 0));
		history.onGoalCompleted(goal("g1", "Changed name", "2026-12-10", "2026-12-16", 99, 0));
		assertEquals(1, history.records().size());
		assertEquals("Armor", history.records().get(0).getName());
	}

	@Test
	void recordsAreListedNewestFirst() {
		HistoryService history = service();
		history.onGoalCompleted(goal("a", "Old", "2026-12-01", "2026-12-02", 1, 0));
		history.onGoalCompleted(goal("b", "New", "2026-12-01", "2026-12-18", 1, 0));
		history.onGoalCompleted(goal("c", "Middle", "2026-12-01", "2026-12-10", 1, 0));
		assertEquals(List.of("New", "Middle", "Old"), history.records().stream().map(GoalRecord::getName).toList());
	}

	@Test
	void historySurvivesARestart() {
		HistoryService history = service();
		history.onGoalCompleted(goal("g1", "Armor", "2026-12-10", "2026-12-15", 40, 0));
		saver.close();
		saver = new AsyncSaver<>(store, "test-history-2");
		HistoryService again = service();
		assertEquals(1, again.records().size());
		assertEquals(5, again.find("g1").orElseThrow().getDaysTaken());
		assertEquals(2, again.find("g1").orElseThrow().getItems().size());
	}

	@Test
	void statsCoverAllRecords() {
		HistoryService history = service();
		assertEquals(HistoryStats.EMPTY, history.stats());
		history.onGoalCompleted(goal("a", "A", "2026-12-01", "2026-12-01", 100, 0));
		history.onGoalCompleted(goal("b", "B", "2026-12-01", "2026-12-05", 50, 2));
		history.onGoalCompleted(goal("c", "C", "2026-12-01", "2026-12-07", 25, 0));
		HistoryStats stats = history.stats();
		assertEquals(3, stats.goals());
		assertEquals(175.0, stats.totalCoins());
		assertEquals(1, stats.goalsWithUnpriced());
		assertEquals(10.0 / 3, stats.averageDays(), 1e-9);
		assertEquals(0, stats.fastestDays());
		assertEquals(6, stats.slowestDays());
	}

	@Test
	void aHistoryFromANewerVersionIsReadOnlyAndRefusesNewRecords() throws Exception {
		java.nio.file.Files.writeString(dir.resolve("history.json"), "{\"schemaVersion\":99,\"records\":[]}");
		HistoryService history = service();
		assertTrue(history.isReadOnly());
		assertThrows(IllegalStateException.class,
				() -> history.onGoalCompleted(goal("g1", "Armor", "2026-12-10", "2026-12-15", 40, 0)));
		assertTrue(history.records().isEmpty());
	}

	@Test
	void damagedRecordsAreSkippedOnLoad() throws Exception {
		java.nio.file.Files.writeString(dir.resolve("history.json"),
				"{\"schemaVersion\":1,\"records\":[{\"name\":\"no id\"},null,{\"goalId\":\"ok\",\"name\":\"Fine\",\"createdOn\":\"2026-12-01\",\"completedOn\":\"2026-12-03\",\"daysTaken\":2}]}");
		HistoryService history = service();
		assertEquals(1, history.records().size());
		assertEquals("Fine", history.records().get(0).getName());
		assertFalse(history.isReadOnly());
	}

	@Test
	void sidequestsAreKeptApartFromLists() {
		HistoryService history = service();
		history.onGoalCompleted(new GoalSnapshot("q1", GoalType.SIDEQUEST, "Quest", LocalDate.parse("2026-12-01"),
				LocalDate.parse("2026-12-02"), List.of(), 0, 0));
		assertEquals(GoalType.SIDEQUEST, history.find("q1").orElseThrow().getType());
	}

	@Test
	void clearRemovesEveryRecordAndPersists() {
		HistoryService history = service();
		history.onGoalCompleted(goal("g1", "A", "2026-12-10", "2026-12-15", 40, 0));
		history.onGoalCompleted(goal("g2", "B", "2026-12-11", "2026-12-16", 50, 0));
		history.clear();
		assertTrue(history.records().isEmpty());
		assertEquals(0, history.stats().goals());
		saver.close();
		saver = new AsyncSaver<>(store, "test-history-2");
		assertTrue(service().records().isEmpty());
	}

	@Test
	void afterClearTheSameGoalCanBeRecordedAgain() {
		HistoryService history = service();
		history.onGoalCompleted(goal("g1", "A", "2026-12-10", "2026-12-15", 40, 0));
		history.clear();
		history.onGoalCompleted(goal("g1", "A", "2026-12-10", "2026-12-15", 40, 0));
		assertEquals(1, history.records().size());
	}

	@Test
	void clearIsRefusedOnAReadOnlyHistory() throws Exception {
		java.nio.file.Files.writeString(dir.resolve("history.json"), "{\"schemaVersion\":99,\"records\":[]}");
		HistoryService history = service();
		assertThrows(IllegalStateException.class, history::clear);
	}
}
