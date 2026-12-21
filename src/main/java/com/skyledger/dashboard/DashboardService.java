package com.skyledger.dashboard;

import com.skyledger.history.GoalRecord;
import com.skyledger.history.HistoryService;
import com.skyledger.lists.CostSummary;
import com.skyledger.lists.ListEntry;
import com.skyledger.lists.ListService;
import com.skyledger.lists.PriorityList;
import com.skyledger.pricing.BazaarDetails;
import com.skyledger.pricing.PriceLookup;
import com.skyledger.pricing.PriceMethod;
import com.skyledger.pricing.PriceService;
import com.skyledger.pricing.PriceState;
import com.skyledger.pricing.RefreshResult;
import com.skyledger.sidequests.Sidequest;
import com.skyledger.sidequests.SidequestEntry;
import com.skyledger.sidequests.SidequestService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Builds the {@link Dashboard}. It reads from the other services and never changes goals, lists or history.
 * The one action it offers is a price refresh, which goes through the price service like every other refresh.
 *
 * <p>Ranking of open lists ("furthest along"): share of items done (highest first); ties go to the lower remaining
 * cost, then to the name. Lists without items are not ranked. Sidequests are not ranked: they have no ticked items.
 */
public final class DashboardService {

	public static final int MAX_MILESTONE_ITEMS = 4;
	public static final int MAX_RECENT = 5;

	private final ListService lists;
	private final SidequestService sidequests;
	private final HistoryService history;
	private final PriceService prices;

	public DashboardService(ListService lists, SidequestService sidequests, HistoryService history, PriceService prices) {
		this.lists = lists;
		this.sidequests = sidequests;
		this.history = history;
		this.prices = prices;
	}

	/** Refreshes prices for everything open lists and sidequests need. Returns at once; the answer shows on the next draw. */
	public RefreshResult requestPriceRefresh(boolean manual) {
		Set<String> wanted = new LinkedHashSet<>(lists.wantedItemIds());
		wanted.addAll(sidequests.wantedItemIds());
		return prices.requestRefresh(wanted, manual);
	}

	public Dashboard snapshot() {
		List<GoalProgress> goals = new ArrayList<>();
		Map<String, Tracked> tracked = new LinkedHashMap<>();
		int openLists = 0;
		int done = 0;
		int total = 0;
		for (PriorityList list : lists.lists()) {
			if (list.isCompleted()) {
				continue;
			}
			openLists++;
			for (ListEntry entry : list.getEntries()) {
				if (entry.isLinked() && !entry.isCompleted()) {
					tracked.computeIfAbsent(entry.getItemId(), id -> new Tracked(entry.getName())).quantity += entry.getQuantity();
				}
			}
			if (list.getEntries().isEmpty()) {
				continue;
			}
			CostSummary cost = lists.summarize(list);
			done += cost.completedEntries();
			total += cost.totalEntries();
			goals.add(new GoalProgress(list.getId(), list.getName(), cost.completedEntries(), cost.totalEntries(),
					cost.remainingCoins(), cost.unpricedEntries()));
		}
		goals.sort(Comparator.comparingDouble(GoalProgress::fractionDone).reversed()
				.thenComparingDouble(GoalProgress::remainingCoins)
				.thenComparing(GoalProgress::name, String.CASE_INSENSITIVE_ORDER));

		CostSummary questCost = CostSummary.EMPTY;
		List<QuestProgress> quests = new ArrayList<>();
		for (Sidequest quest : sidequests.sidequests()) {
			if (!quest.isActive()) {
				continue;
			}
			CostSummary cost = sidequests.summarize(quest);
			questCost = questCost.plus(cost);
			quests.add(new QuestProgress(quest.getId(), quest.getName(), quest.getEntries().size(), cost.remainingCoins(), cost.unpricedEntries()));
			for (SidequestEntry entry : quest.getEntries()) {
				if (entry.isLinked()) {
					tracked.computeIfAbsent(entry.getItemId(), id -> new Tracked(entry.getName())).quantity += entry.getQuantity();
				}
			}
		}
		quests.sort(Comparator.comparing(QuestProgress::name, String.CASE_INSENSITIVE_ORDER));

		List<MarketRow> market = marketRows(tracked);
		int stale = 0;
		int unavailable = 0;
		for (MarketRow row : market) {
			if (row.state() == PriceState.STALE) {
				stale++;
			} else if (row.state() == PriceState.UNAVAILABLE) {
				unavailable++;
			}
		}

		Optional<Milestone> milestone = goals.isEmpty() ? Optional.empty() : Optional.of(milestone(goals.get(0)));
		return new Dashboard(openLists, quests.size(), lists.summarizeAll(), questCost, done, total, List.copyOf(goals), milestone,
				List.copyOf(quests), market, market.size(), stale, unavailable, recent(), history.stats(), lists.priceStatus());
	}

	private Milestone milestone(GoalProgress goal) {
		PriorityList list = lists.find(goal.id()).orElseThrow();
		List<MilestoneItem> items = new ArrayList<>();
		for (ListEntry entry : list.getEntries()) {
			if (entry.isCompleted()) {
				continue;
			}
			PriceLookup price = lists.priceOf(entry);
			Double unit = price.hasPrice() ? price.coins() : null;
			Double line = unit == null ? null : unit * entry.getQuantity();
			items.add(new MilestoneItem(entry.getName(), entry.getQuantity(), unit, line, price.state() == PriceState.STALE));
		}
		// Most expensive first; items without a price go last (their cost is unknown, not zero).
		items.sort(Comparator.comparing((MilestoneItem item) -> item.lineCoins() == null)
				.thenComparing(item -> item.lineCoins() == null ? 0.0 : -item.lineCoins())
				.thenComparing(MilestoneItem::name, String.CASE_INSENSITIVE_ORDER));
		int shown = Math.min(MAX_MILESTONE_ITEMS, items.size());
		return new Milestone(goal, List.copyOf(items.subList(0, shown)), items.size() - shown);
	}

	private List<MarketRow> marketRows(Map<String, Tracked> tracked) {
		List<MarketRow> rows = new ArrayList<>();
		for (Map.Entry<String, Tracked> e : tracked.entrySet()) {
			String id = e.getKey();
			Tracked item = e.getValue();
			PriceLookup price = prices.lookup(id);
			Optional<BazaarDetails> bazaar = prices.bazaarDetails(id);
			Double buy = bazaar.map(BazaarDetails::instantBuy).orElse(null);
			Double sell = bazaar.map(BazaarDetails::instantSell).orElse(null);
			Double bin = price.hasPrice() && price.method() == PriceMethod.AUCTION_LOWEST_BIN ? price.coins() : null;
			Double line = price.hasPrice() ? price.coins() * item.quantity : null;
			rows.add(new MarketRow(item.name, id, item.quantity, buy, sell, bin, price.state(), line));
		}
		rows.sort(Comparator.comparing((MarketRow row) -> row.lineCoins() == null)
				.thenComparing(row -> row.lineCoins() == null ? 0.0 : -row.lineCoins())
				.thenComparing(MarketRow::name, String.CASE_INSENSITIVE_ORDER));
		return List.copyOf(rows);
	}

	private List<RecentGoal> recent() {
		List<RecentGoal> out = new ArrayList<>();
		for (GoalRecord record : history.records()) {
			if (out.size() >= MAX_RECENT) {
				break;
			}
			int items = 0;
			for (GoalRecord.Line line : record.getItems()) {
				items += line.getQuantity();
			}
			out.add(new RecentGoal(record.getName(), record.getType(), record.getCompletedOn(), record.getDaysTaken(), items,
					record.getTotalCoins(), record.getUnpricedItems()));
		}
		return List.copyOf(out);
	}

	private static final class Tracked {
		final String name;
		int quantity;

		Tracked(String name) {
			this.name = name;
		}
	}
}
