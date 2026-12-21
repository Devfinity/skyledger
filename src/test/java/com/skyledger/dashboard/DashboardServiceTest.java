package com.skyledger.dashboard;

import com.google.gson.Gson;
import com.skyledger.common.GoalSnapshot;
import com.skyledger.common.GoalType;
import com.skyledger.lists.ListEntry;
import com.skyledger.lists.ListService;
import com.skyledger.lists.ListsData;
import com.skyledger.lists.PriorityList;
import com.skyledger.history.HistoryData;
import com.skyledger.history.HistoryService;
import com.skyledger.pricing.BazaarDetails;
import com.skyledger.pricing.BazaarMode;
import com.skyledger.pricing.PriceLookup;
import com.skyledger.pricing.PriceMethod;
import com.skyledger.pricing.PriceService;
import com.skyledger.pricing.PriceState;
import com.skyledger.pricing.PriceStatus;
import com.skyledger.pricing.RefreshResult;
import com.skyledger.pricing.UnavailableReason;
import com.skyledger.sidequests.Sidequest;
import com.skyledger.sidequests.SidequestEntry;
import com.skyledger.sidequests.SidequestService;
import com.skyledger.sidequests.SidequestsData;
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
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardServiceTest {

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

	/** Prices the test sets itself. Unknown items are unavailable. */
	private static final class FakePrices implements PriceService {
		final java.util.Map<String, PriceLookup> byId = new java.util.HashMap<>();
		final java.util.Map<String, BazaarDetails> bazaar = new java.util.HashMap<>();
		Set<String> lastWanted = Set.of();

		void bazaar(String id, double buy, double sell, PriceState state) {
			PriceLookup lookup = state == PriceState.STALE
					? PriceLookup.stale(PriceMethod.BAZAAR_INSTANT_BUY, buy, Instant.parse("2026-12-10T09:00:00Z"))
					: PriceLookup.fresh(PriceMethod.BAZAAR_INSTANT_BUY, buy, Instant.parse("2026-12-10T09:00:00Z"));
			byId.put(id, lookup);
			bazaar.put(id, new BazaarDetails(buy, sell, buy, 10, sell, 10, 5, 5, Instant.parse("2026-12-10T09:00:00Z"), state));
		}

		void auction(String id, double bin) {
			byId.put(id, PriceLookup.fresh(PriceMethod.AUCTION_LOWEST_BIN, bin, Instant.parse("2026-12-10T09:00:00Z")));
		}

		@Override
		public PriceLookup lookup(String itemId) {
			return byId.getOrDefault(itemId, PriceLookup.unavailable(UnavailableReason.NOT_LINKED));
		}

		@Override
		public RefreshResult requestRefresh(Set<String> wantedItemIds, boolean manual) {
			lastWanted = wantedItemIds;
			return RefreshResult.STARTED;
		}

		@Override
		public PriceStatus status() {
			return PriceStatus.IDLE;
		}

		@Override
		public Optional<BazaarDetails> bazaarDetails(String itemId) {
			return Optional.ofNullable(bazaar.get(itemId));
		}

		@Override
		public BazaarMode bazaarMode() {
			return BazaarMode.INSTANT_BUY;
		}

		@Override
		public void setBazaarMode(BazaarMode mode) {
		}
	}

	@TempDir
	Path dir;

	private TestClock clock;
	private FakePrices prices;
	private List<GoalSnapshot> completed;
	private final List<AsyncSaver<?>> savers = new ArrayList<>();
	private ListService lists;
	private SidequestService service;
	private AsyncSaver<SidequestsData> questSaver;

	@BeforeEach
	void setUp() {
		clock = new TestClock();
		prices = new FakePrices();
		completed = new ArrayList<>();
		JsonFileStore<ListsData> listStore = new JsonFileStore<>(dir.resolve("lists.json"), ListsData.class, ListsData::new);
		AsyncSaver<ListsData> listSaver = new AsyncSaver<>(listStore, "test-lists");
		savers.add(listSaver);
		lists = new ListService(new ListsData(), listSaver, prices, completed::add, clock);
		service = buildQuests(new SidequestsData());
		JsonFileStore<HistoryData> historyStore = new JsonFileStore<>(dir.resolve("history.json"), HistoryData.class, HistoryData::new);
		AsyncSaver<HistoryData> historySaver = new AsyncSaver<>(historyStore, "test-history");
		savers.add(historySaver);
		history = new HistoryService(new HistoryData(), historySaver, clock);
		dashboard = new DashboardService(lists, service, history, prices);
	}

	private HistoryService history;
	private DashboardService dashboard;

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

	private ListEntry addLinked(PriorityList list, String name, int quantity) {
		ListEntry entry = lists.addEntry(list.getId(), name, quantity);
		lists.linkEntry(list.getId(), entry.getId(), name.toUpperCase().replace(' ', '_'), name);
		return entry;
	}

	private SidequestEntry addQuestItem(Sidequest quest, String name, int quantity) {
		SidequestEntry entry = service.addEntry(quest.getId(), name, quantity);
		service.linkEntry(quest.getId(), entry.getId(), name.toUpperCase().replace(' ', '_'), name);
		return entry;
	}

	@Test
	void emptyDashboardIsAllZero() {
		Dashboard d = dashboard.snapshot();
		assertEquals(0, d.openLists());
		assertEquals(0, d.openSidequests());
		assertTrue(d.goals().isEmpty());
		assertTrue(d.nextMilestone().isEmpty());
		assertTrue(d.market().isEmpty());
		assertTrue(d.recent().isEmpty());
		assertEquals(0, d.history().goals());
		assertEquals(0, d.overallFraction(), 0.0001);
	}

	@Test
	void countsCostsAndOverallProgress() {
		prices.bazaar("DIAMOND", 100, 90, PriceState.FRESH);
		prices.bazaar("SPONGE", 50, 40, PriceState.FRESH);
		PriorityList a = lists.createList("A");
		ListEntry diamond = addLinked(a, "Diamond", 2);
		addLinked(a, "Sponge", 4);
		lists.setEntryCompleted(a.getId(), diamond.getId(), true);
		lists.createList("Empty");
		Sidequest quest = service.createSidequest("Quest");
		addQuestItem(quest, "Sponge", 2);

		Dashboard d = dashboard.snapshot();
		assertEquals(2, d.openLists());
		assertEquals(1, d.openSidequests());
		assertEquals(1, d.doneEntries());
		assertEquals(2, d.totalEntries());
		assertEquals(0.5, d.overallFraction(), 0.0001);
		assertEquals(200, d.listsCost().remainingCoins(), 0.0001);
		assertEquals(100, d.sidequestsCost().remainingCoins(), 0.0001);
		assertEquals(300, d.totalRemainingCoins(), 0.0001);
		assertEquals(0, d.totalUnpricedEntries());
	}

	@Test
	void goalsAreRankedByShareDoneThenCostAndEmptyListsAreSkipped() {
		for (String id : List.of("DIAMOND", "SPONGE", "HYPERION")) {
			prices.bazaar(id, 100, 90, PriceState.FRESH);
		}
		PriorityList half = lists.createList("Half");
		ListEntry h1 = addLinked(half, "Diamond", 1);
		addLinked(half, "Sponge", 1);
		lists.setEntryCompleted(half.getId(), h1.getId(), true);
		PriorityList none = lists.createList("None");
		addLinked(none, "Diamond", 1);
		PriorityList third = lists.createList("Third");
		ListEntry t1 = addLinked(third, "Diamond", 1);
		addLinked(third, "Sponge", 1);
		addLinked(third, "Hyperion", 1);
		lists.setEntryCompleted(third.getId(), t1.getId(), true);
		lists.createList("Empty");

		List<GoalProgress> goals = dashboard.snapshot().goals();
		assertEquals(3, goals.size());
		assertEquals("Half", goals.get(0).name());
		assertEquals(50, goals.get(0).percentDone());
		assertEquals(half.getId(), goals.get(0).id());
		assertEquals("Third", goals.get(1).name());
		assertEquals("None", goals.get(2).name());
	}

	@Test
	void milestoneIsTheFurthestListWithItsMostExpensiveItemsFirstAndUnpricedLast() {
		prices.bazaar("CHEAP", 10, 9, PriceState.FRESH);
		prices.bazaar("MID", 100, 90, PriceState.FRESH);
		prices.bazaar("BIG", 1000, 900, PriceState.STALE);
		prices.bazaar("DONE", 5, 4, PriceState.FRESH);
		PriorityList list = lists.createList("Goal");
		ListEntry done = addLinked(list, "Done", 1);
		addLinked(list, "Cheap", 1);
		addLinked(list, "Mid", 2);
		addLinked(list, "Big", 1);
		lists.addEntry(list.getId(), "Custom thing", 1);
		addLinked(list, "Unknown", 1);
		lists.setEntryCompleted(list.getId(), done.getId(), true);
		lists.createList("Other");

		Milestone milestone = dashboard.snapshot().nextMilestone().orElseThrow();
		assertEquals("Goal", milestone.goal().name());
		assertEquals(DashboardService.MAX_MILESTONE_ITEMS, milestone.items().size());
		assertEquals("Big", milestone.items().get(0).name());
		assertTrue(milestone.items().get(0).stale());
		assertEquals(1000.0, milestone.items().get(0).lineCoins().doubleValue(), 0.0001);
		assertEquals("Mid", milestone.items().get(1).name());
		assertEquals(200.0, milestone.items().get(1).lineCoins().doubleValue(), 0.0001);
		assertEquals("Cheap", milestone.items().get(2).name());
		// Unpriced items come last and have no number at all.
		assertEquals(null, milestone.items().get(3).lineCoins());
		assertEquals(1, milestone.moreItems());
		assertEquals(2, milestone.goal().unpricedEntries());
	}

	@Test
	void unlinkedItemsAreCountedAsUnpricedNotAsZeroCost() {
		PriorityList list = lists.createList("A");
		lists.addEntry(list.getId(), "Custom thing", 1);
		Dashboard d = dashboard.snapshot();
		assertEquals(1, d.goals().get(0).unpricedEntries());
		assertEquals(0, d.goals().get(0).remainingCoins(), 0.0001);
		assertEquals(1, d.totalUnpricedEntries());
		assertEquals(null, d.nextMilestone().orElseThrow().items().get(0).unitCoins());
	}

	@Test
	void sidequestsAreListedWithCostAndCompletedOnesAreGone() {
		prices.bazaar("SPONGE", 50, 40, PriceState.FRESH);
		Sidequest b = service.createSidequest("b quest");
		addQuestItem(b, "Sponge", 3);
		Sidequest a = service.createSidequest("A quest");
		addQuestItem(a, "Sponge", 1);
		addQuestItem(a, "Unknown", 1);
		Sidequest done = service.createSidequest("Done");
		addQuestItem(done, "Sponge", 1);
		service.complete(done.getId());

		List<QuestProgress> quests = dashboard.snapshot().sidequests();
		assertEquals(2, quests.size());
		assertEquals("A quest", quests.get(0).name());
		assertEquals(2, quests.get(0).itemCount());
		assertEquals(50, quests.get(0).remainingCoins(), 0.0001);
		assertEquals(1, quests.get(0).unpricedEntries());
		assertEquals(a.getId(), quests.get(0).id());
		assertEquals("b quest", quests.get(1).name());
	}

	@Test
	void marketMergesTrackedItemsAndShowsEachPriceKindOnlyWhereItExists() {
		prices.bazaar("DIAMOND", 100, 90, PriceState.FRESH);
		prices.auction("HYPERION", 900_000_000);
		prices.bazaar("OLD", 10, 8, PriceState.STALE);
		PriorityList list = lists.createList("A");
		addLinked(list, "Diamond", 2);
		ListEntry ticked = addLinked(list, "Old", 1);
		addLinked(list, "Hyperion", 1);
		addLinked(list, "Unknown", 1);
		lists.setEntryCompleted(list.getId(), ticked.getId(), true);
		Sidequest quest = service.createSidequest("Quest");
		addQuestItem(quest, "Diamond", 3);

		Dashboard d = dashboard.snapshot();
		// OLD is ticked off, so it is no longer tracked.
		assertEquals(3, d.trackedItems());
		assertEquals(0, d.staleItems());
		assertEquals(1, d.unavailableItems());
		MarketRow first = d.market().get(0);
		assertEquals("HYPERION", first.itemId());
		assertEquals(900_000_000.0, first.lowestBin().doubleValue(), 0.0001);
		assertEquals(null, first.instantBuy());
		assertEquals(null, first.instantSell());
		MarketRow diamond = d.market().get(1);
		assertEquals("DIAMOND", diamond.itemId());
		assertEquals(5, diamond.quantity());
		assertEquals(100.0, diamond.instantBuy().doubleValue(), 0.0001);
		assertEquals(90.0, diamond.instantSell().doubleValue(), 0.0001);
		assertEquals(null, diamond.lowestBin());
		assertEquals(500.0, diamond.lineCoins().doubleValue(), 0.0001);
		MarketRow last = d.market().get(2);
		assertEquals(PriceState.UNAVAILABLE, last.state());
		assertEquals(null, last.lineCoins());
	}

	@Test
	void staleTrackedItemsAreCounted() {
		prices.bazaar("OLD", 10, 8, PriceState.STALE);
		PriorityList list = lists.createList("A");
		addLinked(list, "Old", 1);
		assertEquals(1, dashboard.snapshot().staleItems());
	}

	@Test
	void recentGoalsAreNewestFirstLimitedAndCountItems() {
		for (int i = 1; i <= 6; i++) {
			String day = String.format("2026-12-%02d", 10 + i);
			history.onGoalCompleted(new GoalSnapshot("g" + i, GoalType.PRIORITY_LIST, "Goal " + i, LocalDate.parse("2026-12-10"),
					LocalDate.parse(day), List.of(new GoalSnapshot.Item("Diamond", "DIAMOND", 4, 10.0, "BAZAAR_INSTANT_BUY", "FRESH",
							Instant.parse("2026-12-10T09:00:00Z"))), 40, 0));
		}
		Dashboard d = dashboard.snapshot();
		assertEquals(DashboardService.MAX_RECENT, d.recent().size());
		assertEquals("Goal 6", d.recent().get(0).name());
		assertEquals(4, d.recent().get(0).itemCount());
		assertEquals(6, d.recent().get(0).daysTaken());
		assertEquals(6, d.history().goals());
	}

	@Test
	void completedListsLeaveTheOpenCounts() {
		prices.bazaar("DIAMOND", 100, 90, PriceState.FRESH);
		lists.createList("Other");
		PriorityList done = lists.createList("Done");
		ListEntry only = addLinked(done, "Diamond", 1);
		lists.setEntryCompleted(done.getId(), only.getId(), true);
		Dashboard d = dashboard.snapshot();
		assertEquals(1, d.openLists());
	}

	@Test
	void refreshAsksForTheItemsOfListsAndSidequestsTogether() {
		prices.bazaar("DIAMOND", 100, 90, PriceState.FRESH);
		prices.bazaar("SPONGE", 50, 40, PriceState.FRESH);
		addLinked(lists.createList("A"), "Diamond", 1);
		addQuestItem(service.createSidequest("Quest"), "Sponge", 1);
		assertEquals(RefreshResult.STARTED, dashboard.requestPriceRefresh(true));
		assertEquals(Set.of("DIAMOND", "SPONGE"), prices.lastWanted);
	}
}
