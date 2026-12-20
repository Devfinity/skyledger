package com.skyledger.sidequests;

import com.google.gson.Gson;
import com.skyledger.common.GoalSnapshot;
import com.skyledger.common.GoalType;
import com.skyledger.lists.ListEntry;
import com.skyledger.lists.ListService;
import com.skyledger.lists.ListsData;
import com.skyledger.lists.PriorityList;
import com.skyledger.pricing.TestPrices;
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
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SidequestServiceTest {

	private static final class TestClock extends Clock {
		private Instant now = Instant.parse("2026-12-10T10:00:00Z");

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
	private TestPrices prices;
	private List<GoalSnapshot> completed;
	private final List<AsyncSaver<?>> savers = new ArrayList<>();
	private ListService lists;
	private SidequestService service;
	private AsyncSaver<SidequestsData> questSaver;

	@BeforeEach
	void setUp() {
		clock = new TestClock();
		prices = TestPrices.deterministic(clock);
		completed = new ArrayList<>();
		JsonFileStore<ListsData> listStore = new JsonFileStore<>(dir.resolve("lists.json"), ListsData.class, ListsData::new);
		AsyncSaver<ListsData> listSaver = new AsyncSaver<>(listStore, "test-lists");
		savers.add(listSaver);
		lists = new ListService(new ListsData(), listSaver, prices, completed::add, clock);
		service = buildQuests(new SidequestsData());
	}

	private SidequestService buildQuests(SidequestsData data) {
		JsonFileStore<SidequestsData> store = new JsonFileStore<>(dir.resolve("sidequests.json"), SidequestsData.class, SidequestsData::new);
		questSaver = new AsyncSaver<>(store, "test-quests");
		savers.add(questSaver);
		return new SidequestService(data, questSaver, prices, lists, completed::add, clock);
	}

	@AfterEach
	void close() {
		for (AsyncSaver<?> saver : savers) {
			saver.close();
		}
	}

	private SidequestEntry addLinked(Sidequest quest, String name, int quantity) {
		SidequestEntry entry = service.addEntry(quest.getId(), name, quantity);
		service.linkEntry(quest.getId(), entry.getId(), name.toUpperCase().replace(' ', '_'), name);
		return entry;
	}

	@Test
	void nameValidationAndRename() {
		Sidequest a = service.createSidequest("  Get   Hyperion ");
		assertEquals("Get Hyperion", a.getName());
		assertThrows(SidequestException.class, () -> service.createSidequest("get hyperion"));
		assertThrows(SidequestException.class, () -> service.createSidequest("   "));
		assertThrows(SidequestException.class, () -> service.createSidequest("x".repeat(41)));
		service.renameSidequest(a.getId(), "get HYPERION");
		assertEquals("get HYPERION", a.getName());
		Sidequest b = service.createSidequest("Other");
		assertThrows(SidequestException.class, () -> service.renameSidequest(b.getId(), "Get Hyperion"));
	}

	@Test
	void entriesCanBeAddedEditedLinkedAndRemoved() {
		Sidequest quest = service.createSidequest("Quest");
		SidequestEntry entry = service.addEntry(quest.getId(), "Diamond", 3);
		assertFalse(entry.isLinked());
		service.linkEntry(quest.getId(), entry.getId(), "DIAMOND", "Diamond");
		assertTrue(entry.isLinked());
		service.editEntry(quest.getId(), entry.getId(), "Diamond", 5);
		assertTrue(entry.isLinked());
		assertEquals(5, entry.getQuantity());
		service.editEntry(quest.getId(), entry.getId(), "Sponge", 5);
		assertFalse(entry.isLinked());
		assertThrows(SidequestException.class, () -> service.addEntry(quest.getId(), "", 1));
		assertThrows(SidequestException.class, () -> service.addEntry(quest.getId(), "Diamond", 0));
		assertThrows(SidequestException.class, () -> service.addEntry(quest.getId(), "Diamond", 1_000_001));
		service.removeEntry(quest.getId(), entry.getId());
		assertTrue(quest.getEntries().isEmpty());
	}

	@Test
	void completeNeedsAnEntryThenRecordsAGoalAndLocks() {
		Sidequest quest = service.createSidequest("Quest");
		assertThrows(SidequestException.class, () -> service.complete(quest.getId()));
		assertTrue(completed.isEmpty());

		addLinked(quest, "Diamond", 2);
		service.addEntry(quest.getId(), "Custom thing", 1);
		clock.setDate("2026-12-14");
		service.complete(quest.getId());

		// A completed sidequest leaves the list of sidequests; only the history keeps it.
		assertTrue(service.find(quest.getId()).isEmpty());
		assertTrue(service.sidequests().isEmpty());
		assertEquals(1, completed.size());
		GoalSnapshot snapshot = completed.get(0);
		assertEquals(GoalType.SIDEQUEST, snapshot.type());
		assertEquals(4, snapshot.daysTaken());
		assertEquals(2, snapshot.items().size());
		assertEquals(1, snapshot.unpricedItems());
		assertEquals(prices.lookup("DIAMOND").coins() * 2, snapshot.totalCoins());

		assertThrows(SidequestException.class, () -> service.complete(quest.getId()));
		assertThrows(SidequestException.class, () -> service.addEntry(quest.getId(), "Sponge", 1));
		assertThrows(SidequestException.class, () -> service.renameSidequest(quest.getId(), "New"));
		assertEquals(1, completed.size());
	}

	@Test
	void aFailedRecordingLeavesTheSidequestActive() {
		JsonFileStore<SidequestsData> store = new JsonFileStore<>(dir.resolve("other.json"), SidequestsData.class, SidequestsData::new);
		AsyncSaver<SidequestsData> saver = new AsyncSaver<>(store, "test-other");
		savers.add(saver);
		SidequestService failing = new SidequestService(new SidequestsData(), saver, prices, lists, snapshot -> {
			throw new IllegalStateException("disk full");
		}, clock);
		Sidequest quest = failing.createSidequest("Quest");
		failing.addEntry(quest.getId(), "Diamond", 1);
		assertThrows(SidequestException.class, () -> failing.complete(quest.getId()));
		assertTrue(quest.isActive());
	}

	@Test
	void deletingRecordsNothing() {
		Sidequest quest = service.createSidequest("Quest");
		addLinked(quest, "Diamond", 1);
		service.deleteSidequest(quest.getId());
		assertTrue(service.sidequests().isEmpty());
		assertTrue(completed.isEmpty());
		assertThrows(SidequestException.class, () -> service.deleteSidequest(quest.getId()));
	}

	@Test
	void promotingToANewListKeepsTheOriginalDate() {
		Sidequest quest = service.createSidequest("Get Hyperion");
		addLinked(quest, "Diamond", 4);
		service.addEntry(quest.getId(), "Custom thing", 2);
		clock.setDate("2026-12-15");

		String listId = service.promoteToNewList(quest.getId(), "Hyperion list");

		PriorityList list = lists.find(listId).orElseThrow();
		assertEquals("Hyperion list", list.getName());
		assertEquals(LocalDate.parse("2026-12-10"), list.getCreatedOn());
		assertEquals(2, list.getEntries().size());
		assertEquals("DIAMOND", list.getEntries().get(0).getItemId());
		assertEquals(4, list.getEntries().get(0).getQuantity());
		assertFalse(list.getEntries().get(1).isLinked());
		assertFalse(list.isCompleted());

		// The sidequest disappears; its data lives on in the list.
		assertTrue(service.find(quest.getId()).isEmpty());
		assertTrue(service.sidequests().isEmpty());
		assertTrue(completed.isEmpty());
	}

	@Test
	void aPromotedSidequestIsGoneAndCannotBeUsedAgain() {
		Sidequest quest = service.createSidequest("Quest");
		addLinked(quest, "Diamond", 1);
		service.promoteToNewList(quest.getId(), "Quest list");
		assertThrows(SidequestException.class, () -> service.promoteToNewList(quest.getId(), "Again"));
		assertThrows(SidequestException.class, () -> service.complete(quest.getId()));
		assertThrows(SidequestException.class, () -> service.addEntry(quest.getId(), "Sponge", 1));
		assertThrows(SidequestException.class, () -> service.deleteSidequest(quest.getId()));
		assertEquals(1, lists.lists().size());
		// The name is free again.
		service.createSidequest("Quest");
	}

	@Test
	void aRefusedPromotionChangesNothing() {
		lists.createList("Taken");
		Sidequest quest = service.createSidequest("Quest");
		addLinked(quest, "Diamond", 1);
		assertThrows(SidequestException.class, () -> service.promoteToNewList(quest.getId(), "taken"));
		assertThrows(SidequestException.class, () -> service.promoteToNewList(quest.getId(), "  "));
		assertTrue(quest.isActive());
		assertEquals(1, lists.lists().size());
		assertThrows(SidequestException.class, () -> service.promoteIntoList(quest.getId(), "missing"));
		assertTrue(quest.isActive());
	}

	@Test
	void anEmptySidequestCannotBePromoted() {
		Sidequest quest = service.createSidequest("Quest");
		assertThrows(SidequestException.class, () -> service.promoteToNewList(quest.getId(), "List"));
		PriorityList list = lists.createList("Target");
		assertThrows(SidequestException.class, () -> service.promoteIntoList(quest.getId(), list.getId()));
		assertTrue(quest.isActive());
	}

	@Test
	void promotingIntoAnExistingListMergesAndKeepsTheListDate() {
		PriorityList target = lists.createList("Gear");
		ListEntry diamond = lists.addEntry(target.getId(), "Diamond", 2);
		lists.linkEntry(target.getId(), diamond.getId(), "DIAMOND", "Diamond");
		clock.setDate("2026-12-12");
		Sidequest quest = service.createSidequest("Quest");
		clock.setDate("2026-12-13");
		addLinked(quest, "Diamond", 3);
		addLinked(quest, "Sponge", 1);

		service.promoteIntoList(quest.getId(), target.getId());

		assertEquals(2, target.getEntries().size());
		assertEquals(5, target.getEntries().get(0).getQuantity());
		assertEquals("SPONGE", target.getEntries().get(1).getItemId());
		assertEquals(LocalDate.parse("2026-12-10"), target.getCreatedOn());
		assertTrue(service.find(quest.getId()).isEmpty());
		assertTrue(service.sidequests().isEmpty());
	}

	@Test
	void mergeTargetsAreOnlyOpenLists() {
		PriorityList open = lists.createList("Open");
		PriorityList done = lists.createList("Done");
		ListEntry only = lists.addEntry(done.getId(), "Diamond", 1);
		lists.setEntryCompleted(done.getId(), only.getId(), true);
		assertTrue(lists.find(done.getId()).isEmpty());
		List<PriorityList> targets = service.mergeTargets();
		assertEquals(1, targets.size());
		assertEquals(open.getId(), targets.get(0).getId());
		Sidequest quest = service.createSidequest("Quest");
		addLinked(quest, "Sponge", 1);
		assertThrows(SidequestException.class, () -> service.promoteIntoList(quest.getId(), done.getId()));
		assertTrue(quest.isActive());
	}

	@Test
	void sidequestsSurviveARestart() {
		Sidequest quest = service.createSidequest("Quest");
		addLinked(quest, "Diamond", 2);
		Sidequest other = service.createSidequest("Other");
		addLinked(other, "Sponge", 1);
		service.promoteToNewList(other.getId(), "Other list");
		questSaver.close();

		JsonFileStore<SidequestsData> store = new JsonFileStore<>(dir.resolve("sidequests.json"), SidequestsData.class, SidequestsData::new);
		SidequestService reloaded = buildQuests(store.load());
		assertEquals(1, reloaded.sidequests().size());
		assertTrue(reloaded.find(other.getId()).isEmpty());
		Sidequest back = reloaded.find(quest.getId()).orElseThrow();
		assertEquals(LocalDate.parse("2026-12-10"), back.getCreatedOn());
		assertEquals("DIAMOND", back.getEntries().get(0).getItemId());
		assertTrue(back.isActive());
	}

	@Test
	void promotedAndCompletedSidequestsLeftByAnEarlierVersionAreRemovedOnLoad() {
		SidequestsData old = new Gson().fromJson("{\"schemaVersion\":1,\"sidequests\":["
				+ "{\"id\":\"a\",\"name\":\"Old promoted\",\"status\":\"PROMOTED\",\"promotedToListName\":\"X\"},"
				+ "{\"id\":\"b\",\"name\":\"Open one\",\"status\":\"ACTIVE\"},"
				+ "{\"id\":\"c\",\"name\":\"Done one\",\"status\":\"COMPLETED\"}]}", SidequestsData.class);
		SidequestService loaded = buildQuests(old);
		assertEquals(1, loaded.sidequests().size());
		assertTrue(loaded.find("a").isEmpty());
		assertTrue(loaded.find("b").orElseThrow().isActive());
		assertTrue(loaded.find("c").isEmpty());
	}

	@Test
	void aNewerFileIsReadOnly() {
		SidequestsData newer = new Gson().fromJson("{\"schemaVersion\":2,\"sidequests\":[{\"id\":\"a\",\"name\":\"Quest\"}]}", SidequestsData.class);
		SidequestService readOnly = buildQuests(newer);
		assertTrue(readOnly.isReadOnly());
		assertEquals(1, readOnly.sidequests().size());
		assertThrows(SidequestException.class, () -> readOnly.createSidequest("New"));
		assertThrows(SidequestException.class, () -> readOnly.deleteSidequest("a"));
	}

	@Test
	void pricesAndWantedItems() {
		Sidequest quest = service.createSidequest("Quest");
		addLinked(quest, "Diamond", 2);
		service.addEntry(quest.getId(), "Custom thing", 1);
		Sidequest done = service.createSidequest("Done");
		addLinked(done, "Sponge", 1);
		service.complete(done.getId());

		assertEquals(java.util.Set.of("DIAMOND"), service.wantedItemIds());
		var summary = service.summarize(quest);
		assertEquals(prices.lookup("DIAMOND").coins() * 2, summary.remainingCoins());
		assertEquals(2, summary.remainingEntries());
		assertEquals(1, summary.unpricedEntries());
		assertEquals(1, summary.unlinkedEntries());
		assertFalse(service.priceOf(quest.getEntries().get(1)).hasPrice());
		service.requestPriceRefresh(true);
		assertEquals(java.util.Set.of("DIAMOND"), prices.lastWanted);
	}
}
