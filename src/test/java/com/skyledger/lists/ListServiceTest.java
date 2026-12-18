package com.skyledger.lists;

import com.skyledger.common.GoalSnapshot;
import com.skyledger.pricing.PlaceholderPriceService;
import com.skyledger.pricing.PriceLookup;
import com.skyledger.pricing.PriceMethod;
import com.skyledger.pricing.PriceService;
import com.skyledger.pricing.UnavailableReason;
import com.skyledger.storage.AsyncSaver;
import com.skyledger.storage.JsonFileStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListServiceTest {

	/** A clock the tests can move. */
	private static final class TestClock extends Clock {
		private Instant now = Instant.parse("2026-12-17T10:00:00Z");

		void setDate(String isoDate) {
			now = Instant.parse(isoDate + "T10:00:00Z");
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return now;
		}
	}

	@TempDir
	Path dir;

	private TestClock clock;
	private List<GoalSnapshot> completed;
	private PriceService prices;
	private AsyncSaver<ListsData> saver;
	/** Every saver a test creates; all are closed after the test so no write is still running when the temp folder is deleted. */
	private final List<AsyncSaver<ListsData>> savers = new ArrayList<>();
	private ListService service;

	@BeforeEach
	void setUp() {
		clock = new TestClock();
		completed = new ArrayList<>();
		prices = new PlaceholderPriceService(clock);
		build(new ListsData());
	}

	@AfterEach
	void closeSavers() {
		for (AsyncSaver<ListsData> s : savers) {
			s.close();
		}
	}

	private AsyncSaver<ListsData> newSaver(JsonFileStore<ListsData> store) {
		AsyncSaver<ListsData> created = new AsyncSaver<>(store, "test-saver");
		savers.add(created);
		return created;
	}

	private void build(ListsData data) {
		JsonFileStore<ListsData> store = new JsonFileStore<>(dir.resolve("lists.json"), ListsData.class, ListsData::new);
		saver = newSaver(store);
		service = new ListService(data, saver, prices, completed::add, clock);
	}

	private ListService reload() {
		saver.close();
		JsonFileStore<ListsData> store = new JsonFileStore<>(dir.resolve("lists.json"), ListsData.class, ListsData::new);
		ListsData loaded = store.load();
		saver = newSaver(store);
		return new ListService(loaded, saver, prices, completed::add, clock);
	}

	@Test
	void listNameValidation() {
		service.createList("Dungeon gear");
		assertTrue(service.validateListName("   ", null).isPresent());
		assertTrue(service.validateListName("x".repeat(41), null).isPresent());
		assertTrue(service.validateListName("  dungeon   GEAR ", null).isPresent());
		assertFalse(service.validateListName("Mining", null).isPresent());
		assertThrows(ListException.class, () -> service.createList("dungeon gear"));
	}

	@Test
	void renameMayKeepOwnNameButNotTakeAnother() {
		PriorityList a = service.createList("A");
		service.createList("B");
		service.renameList(a.getId(), "a");
		assertEquals("a", a.getName());
		assertThrows(ListException.class, () -> service.renameList(a.getId(), "b"));
	}

	@Test
	void parseQuantity() {
		assertEquals(5, ListService.parseQuantity(" 5 "));
		assertThrows(ListException.class, () -> ListService.parseQuantity(""));
		assertThrows(ListException.class, () -> ListService.parseQuantity("0"));
		assertThrows(ListException.class, () -> ListService.parseQuantity("-3"));
		assertThrows(ListException.class, () -> ListService.parseQuantity("1.5"));
		assertThrows(ListException.class, () -> ListService.parseQuantity("1000001"));
		assertThrows(ListException.class, () -> ListService.parseQuantity("99999999999"));
	}

	@Test
	void emptyListNeverCompletes() {
		PriorityList list = service.createList("Empty");
		assertFalse(list.isCompleted());
		assertTrue(completed.isEmpty());
	}

	@Test
	void checkingEveryEntryCompletesListAndEmitsSnapshot() {
		PriorityList list = service.createList("Goal");
		ListEntry a = service.addEntry(list.getId(), "Hyperion", 1);
		ListEntry b = service.addEntry(list.getId(), "Enchanted Diamond", 3);
		clock.setDate("2026-12-20");

		assertFalse(service.setEntryCompleted(list.getId(), a.getId(), true));
		assertFalse(list.isCompleted());
		assertTrue(service.setEntryCompleted(list.getId(), b.getId(), true));

		assertTrue(list.isCompleted());
		assertEquals(LocalDate.parse("2026-12-20"), list.getCompletedOn());
		assertEquals(1, completed.size());
		GoalSnapshot snap = completed.get(0);
		assertEquals(3, snap.daysTaken());
		assertEquals(2, snap.items().size());
		assertEquals(0, snap.unpricedItems());
		double expected = prices.lookup("hyperion").coins() + 3 * prices.lookup("enchanted diamond").coins();
		assertEquals(expected, snap.totalCoins(), 0.0001);
	}

	@Test
	void sameDayCompletionIsZeroDays() {
		PriorityList list = service.createList("Quick");
		ListEntry a = service.addEntry(list.getId(), "Thing", 1);
		service.setEntryCompleted(list.getId(), a.getId(), true);
		assertEquals(0, completed.get(0).daysTaken());
	}

	@Test
	void removingLastUncheckedEntryCompletesWhenOthersRemain() {
		PriorityList list = service.createList("Goal");
		ListEntry a = service.addEntry(list.getId(), "A", 1);
		ListEntry b = service.addEntry(list.getId(), "B", 1);
		service.setEntryCompleted(list.getId(), a.getId(), true);
		assertTrue(service.wouldCompleteByRemoving(list.getId(), b.getId()));
		assertTrue(service.removeEntry(list.getId(), b.getId()));
		assertTrue(list.isCompleted());
		assertEquals(1, completed.size());
		assertEquals(1, completed.get(0).items().size());
	}

	@Test
	void removingOnlyEntryDoesNotComplete() {
		PriorityList list = service.createList("Goal");
		ListEntry a = service.addEntry(list.getId(), "A", 1);
		assertFalse(service.wouldCompleteByRemoving(list.getId(), a.getId()));
		assertFalse(service.removeEntry(list.getId(), a.getId()));
		assertFalse(list.isCompleted());
		assertTrue(list.getEntries().isEmpty());
		assertTrue(completed.isEmpty());
	}

	@Test
	void removingCheckedEntryWhileOthersUncheckedDoesNotComplete() {
		PriorityList list = service.createList("Goal");
		ListEntry a = service.addEntry(list.getId(), "A", 1);
		service.addEntry(list.getId(), "B", 1);
		service.setEntryCompleted(list.getId(), a.getId(), true);
		assertFalse(service.removeEntry(list.getId(), a.getId()));
		assertFalse(list.isCompleted());
	}

	@Test
	void wouldCompleteByChecking() {
		PriorityList list = service.createList("Goal");
		ListEntry a = service.addEntry(list.getId(), "A", 1);
		ListEntry b = service.addEntry(list.getId(), "B", 1);
		assertFalse(service.wouldCompleteByChecking(list.getId(), a.getId()));
		service.setEntryCompleted(list.getId(), a.getId(), true);
		assertTrue(service.wouldCompleteByChecking(list.getId(), b.getId()));
		assertFalse(service.wouldCompleteByChecking(list.getId(), a.getId()));
	}

	@Test
	void uncheckingNeverCompletes() {
		PriorityList list = service.createList("Goal");
		ListEntry a = service.addEntry(list.getId(), "A", 1);
		service.addEntry(list.getId(), "B", 1);
		service.setEntryCompleted(list.getId(), a.getId(), true);
		assertFalse(service.setEntryCompleted(list.getId(), a.getId(), false));
		assertFalse(a.isCompleted());
	}

	@Test
	void completedListIsLocked() {
		PriorityList list = service.createList("Goal");
		ListEntry a = service.addEntry(list.getId(), "A", 1);
		service.setEntryCompleted(list.getId(), a.getId(), true);
		String id = list.getId();
		assertThrows(ListException.class, () -> service.addEntry(id, "B", 1));
		assertThrows(ListException.class, () -> service.removeEntry(id, a.getId()));
		assertThrows(ListException.class, () -> service.editEntry(id, a.getId(), "Z", 2));
		assertThrows(ListException.class, () -> service.setEntryCompleted(id, a.getId(), false));
		assertThrows(ListException.class, () -> service.renameList(id, "New"));
		service.deleteList(id);
		assertTrue(service.lists().isEmpty());
	}

	@Test
	void deletingActiveListEmitsNoGoal() {
		PriorityList list = service.createList("Goal");
		ListEntry a = service.addEntry(list.getId(), "A", 1);
		service.setEntryCompleted(list.getId(), a.getId(), false);
		service.deleteList(list.getId());
		assertTrue(completed.isEmpty());
		assertTrue(service.lists().isEmpty());
	}

	@Test
	void listenerFailureLeavesListActive() {
		JsonFileStore<ListsData> store = new JsonFileStore<>(dir.resolve("x.json"), ListsData.class, ListsData::new);
		ListService failing = new ListService(new ListsData(), newSaver(store), prices,
				snapshot -> {
					throw new IllegalStateException("disk full");
				}, clock);
		PriorityList list = failing.createList("Goal");
		ListEntry a = failing.addEntry(list.getId(), "A", 1);
		assertThrows(ListException.class, () -> failing.setEntryCompleted(list.getId(), a.getId(), true));
		assertFalse(list.isCompleted());
		assertFalse(a.isCompleted());
	}

	@Test
	void remainingCostExcludesCompletedEntries() {
		PriorityList list = service.createList("Goal");
		ListEntry a = service.addEntry(list.getId(), "A", 2);
		ListEntry b = service.addEntry(list.getId(), "B", 1);
		service.setEntryCompleted(list.getId(), a.getId(), true);
		CostSummary s = service.summarize(list);
		assertEquals(prices.lookup("b").coins(), s.remainingCoins(), 0.0001);
		assertEquals(2 * prices.lookup("a").coins(), s.completedCoins(), 0.0001);
		assertEquals(1, s.remainingEntries());
		assertEquals(1, s.completedEntries());
		assertTrue(s.usesPlaceholderPrices());
		assertEquals(0, s.unpricedEntries());
	}

	@Test
	void unpricedEntriesAreCountedNotSummedAsZero() {
		PriceService partial = key -> key.equals("known")
				? PriceLookup.fresh(PriceMethod.PLACEHOLDER, 100, clock.instant())
				: key.equals("old")
				? PriceLookup.stale(PriceMethod.PLACEHOLDER, 50, clock.instant())
				: PriceLookup.unavailable(UnavailableReason.NOT_LISTED);
		JsonFileStore<ListsData> store = new JsonFileStore<>(dir.resolve("y.json"), ListsData.class, ListsData::new);
		ListService svc = new ListService(new ListsData(), newSaver(store), partial, completed::add, clock);
		PriorityList list = svc.createList("Goal");
		svc.addEntry(list.getId(), "Known", 2);
		svc.addEntry(list.getId(), "Old", 1);
		svc.addEntry(list.getId(), "Mystery", 5);
		CostSummary s = svc.summarize(list);
		assertEquals(250, s.remainingCoins(), 0.0001);
		assertEquals(1, s.unpricedEntries());
		assertEquals(1, s.staleEntries());
	}

	@Test
	void combinedSummaryCountsOnlyActiveLists() {
		PriorityList one = service.createList("One");
		PriorityList two = service.createList("Two");
		service.addEntry(one.getId(), "A", 1);
		ListEntry b = service.addEntry(two.getId(), "B", 1);
		service.setEntryCompleted(two.getId(), b.getId(), true);
		CostSummary all = service.summarizeAll();
		assertEquals(1, all.remainingEntries());
		assertEquals(0, all.completedEntries());
		assertEquals(prices.lookup("a").coins(), all.remainingCoins(), 0.0001);
	}

	@Test
	void changesSurviveRestart() throws Exception {
		PriorityList list = service.createList("Goal");
		ListEntry a = service.addEntry(list.getId(), "Hyperion", 2);
		service.addEntry(list.getId(), "Other", 1);
		service.setEntryCompleted(list.getId(), a.getId(), true);

		ListService again = reload();
		assertEquals(1, again.lists().size());
		PriorityList loaded = again.lists().get(0);
		assertEquals("Goal", loaded.getName());
		assertEquals(2, loaded.getEntries().size());
		assertEquals(2, loaded.getEntries().get(0).getQuantity());
		assertTrue(loaded.getEntries().get(0).isCompleted());
		assertFalse(loaded.getEntries().get(1).isCompleted());
		assertEquals(LocalDate.parse("2026-12-17"), loaded.getCreatedOn());
	}

	@Test
	void newerSchemaFileIsReadOnly() throws Exception {
		Path file = dir.resolve("lists.json");
		Files.writeString(file, "{\"schemaVersion\":99,\"lists\":[{\"id\":\"x\",\"name\":\"Future\"}]}");
		saver.close();
		JsonFileStore<ListsData> store = new JsonFileStore<>(file, ListsData.class, ListsData::new);
		ListService ro = new ListService(store.load(), newSaver(store), prices, completed::add, clock);
		assertTrue(ro.isReadOnly());
		assertEquals(1, ro.lists().size());
		assertThrows(ListException.class, () -> ro.createList("New"));
		assertThrows(ListException.class, () -> ro.deleteList("x"));
	}

	@Test
	void damagedEntriesAreRepairedOnLoad() throws Exception {
		Path file = dir.resolve("lists.json");
		Files.writeString(file, "{\"schemaVersion\":1,\"lists\":[null,{\"name\":\"Odd\",\"entries\":[null,{\"name\":\"X\",\"quantity\":0}]}]}");
		saver.close();
		JsonFileStore<ListsData> store = new JsonFileStore<>(file, ListsData.class, ListsData::new);
		ListService svc = new ListService(store.load(), newSaver(store), prices, completed::add, clock);
		assertEquals(1, svc.lists().size());
		PriorityList list = svc.lists().get(0);
		assertFalse(list.getId().isBlank());
		assertEquals(1, list.getEntries().size());
		assertEquals(1, list.getEntries().get(0).getQuantity());
		assertFalse(list.getEntries().get(0).getId().isBlank());
	}
}
