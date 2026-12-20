package com.skyledger.lists;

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
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The two list operations that promoting a sidequest needs: create a list with entries, and merge entries into a list. */
class ListBulkAddTest {

	@TempDir
	Path dir;

	private AsyncSaver<ListsData> saver;
	private ListService service;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(Instant.parse("2026-12-19T10:00:00Z"), ZoneOffset.UTC);
		JsonFileStore<ListsData> store = new JsonFileStore<>(dir.resolve("lists.json"), ListsData.class, ListsData::new);
		saver = new AsyncSaver<>(store, "test-saver");
		service = new ListService(new ListsData(), saver, TestPrices.deterministic(clock), snapshot -> {
		}, clock);
	}

	@AfterEach
	void close() {
		saver.close();
	}

	@Test
	void createListFromKeepsGivenDateAndLinks() {
		PriorityList list = service.createListFrom("Farm", LocalDate.parse("2026-12-10"),
				List.of(new NewEntry("Diamond", "DIAMOND", 3), new NewEntry("My custom thing", null, 2)));
		assertEquals(LocalDate.parse("2026-12-10"), list.getCreatedOn());
		assertEquals(2, list.getEntries().size());
		assertTrue(list.getEntries().get(0).isLinked());
		assertEquals("DIAMOND", list.getEntries().get(0).getItemId());
		assertFalse(list.getEntries().get(1).isLinked());
		assertFalse(list.isCompleted());
	}

	@Test
	void createListFromRefusesBadInputAndChangesNothing() {
		service.createList("Farm");
		assertThrows(ListException.class, () -> service.createListFrom("farm", LocalDate.parse("2026-12-10"),
				List.of(new NewEntry("Diamond", "DIAMOND", 1))));
		assertThrows(ListException.class, () -> service.createListFrom("Other", LocalDate.parse("2026-12-10"), List.of()));
		assertThrows(ListException.class, () -> service.createListFrom("Other", LocalDate.parse("2026-12-10"),
				List.of(new NewEntry("Diamond", "DIAMOND", 0))));
		assertEquals(1, service.lists().size());
	}

	@Test
	void mergeRaisesAnOpenEntryAndAppendsNewItems() {
		PriorityList list = service.createList("Gear");
		ListEntry diamond = service.addEntry(list.getId(), "Diamond", 2);
		service.linkEntry(list.getId(), diamond.getId(), "DIAMOND", "Diamond");
		service.addEntry(list.getId(), "Custom", 1);

		service.mergeEntries(list.getId(), List.of(
				new NewEntry("Diamond", "DIAMOND", 5),
				new NewEntry("Sponge", "SPONGE", 1),
				new NewEntry("custom", null, 4),
				new NewEntry("Sponge", "SPONGE", 2)));

		assertEquals(3, list.getEntries().size());
		assertEquals(7, list.getEntries().get(0).getQuantity());
		assertEquals(5, list.getEntries().get(1).getQuantity());
		assertEquals("SPONGE", list.getEntries().get(2).getItemId());
		assertEquals(3, list.getEntries().get(2).getQuantity());
		assertEquals(LocalDate.parse("2026-12-19"), list.getCreatedOn());
	}

	@Test
	void mergeDoesNotRaiseAnEntryThatIsAlreadyDone() {
		PriorityList list = service.createList("Gear");
		ListEntry done = service.addEntry(list.getId(), "Diamond", 2);
		service.linkEntry(list.getId(), done.getId(), "DIAMOND", "Diamond");
		ListEntry open = service.addEntry(list.getId(), "Sponge", 1);
		service.setEntryCompleted(list.getId(), done.getId(), true);

		service.mergeEntries(list.getId(), List.of(new NewEntry("Diamond", "DIAMOND", 5)));

		assertEquals(3, list.getEntries().size());
		assertEquals(2, list.getEntries().get(0).getQuantity());
		assertTrue(list.getEntries().get(0).isCompleted());
		assertEquals(5, list.getEntries().get(2).getQuantity());
		assertFalse(list.isCompleted());
		assertEquals("Sponge", open.getName());
	}

	@Test
	void mergeTooManyChangesNothing() {
		PriorityList list = service.createList("Gear");
		ListEntry diamond = service.addEntry(list.getId(), "Diamond", ListService.MAX_QUANTITY - 1);
		service.linkEntry(list.getId(), diamond.getId(), "DIAMOND", "Diamond");
		assertThrows(ListException.class, () -> service.mergeEntries(list.getId(),
				List.of(new NewEntry("Sponge", "SPONGE", 1), new NewEntry("Diamond", "DIAMOND", 2))));
		assertEquals(1, list.getEntries().size());
		assertEquals(ListService.MAX_QUANTITY - 1, list.getEntries().get(0).getQuantity());
	}

	@Test
	void mergeIntoCompletedOrMissingListIsRefused() {
		PriorityList list = service.createList("Gear");
		ListEntry only = service.addEntry(list.getId(), "Diamond", 1);
		service.setEntryCompleted(list.getId(), only.getId(), true);
		assertTrue(service.find(list.getId()).isEmpty());
		assertThrows(ListException.class, () -> service.mergeEntries(list.getId(), List.of(new NewEntry("Sponge", "SPONGE", 1))));
		assertThrows(ListException.class, () -> service.mergeEntries("nope", List.of(new NewEntry("Sponge", "SPONGE", 1))));
	}
}
