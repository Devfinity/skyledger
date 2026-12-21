package com.skyledger.dashboard;

import com.skyledger.history.HistoryStats;
import com.skyledger.lists.CostSummary;
import com.skyledger.pricing.PriceStatus;

import java.util.List;
import java.util.Optional;

/**
 * Everything the dashboard shows, read at one moment. Nothing here is stored: it is built from the lists, the
 * sidequests, the history and the price service as they are now.
 *
 * @param openLists       number of open priority lists
 * @param openSidequests  number of open sidequests
 * @param listsCost       combined cost of the open lists (the part still to do)
 * @param sidequestsCost  combined cost of the open sidequests
 * @param doneEntries     items ticked off across open lists
 * @param totalEntries    all items across open lists
 * @param goals           open lists, furthest along first
 * @param nextMilestone   the list that is furthest along (first of {@code goals}) with what is still needed
 * @param sidequests      open sidequests
 * @param market          tracked items with their market prices, most expensive first
 * @param trackedItems    number of tracked items ({@code market} size)
 * @param staleItems      tracked items whose price is stale
 * @param unavailableItems tracked items without any price
 * @param recent          the most recently completed goals, newest first
 * @param history         totals over all completed goals
 * @param priceStatus     state of the price refresh
 */
public record Dashboard(
		int openLists,
		int openSidequests,
		CostSummary listsCost,
		CostSummary sidequestsCost,
		int doneEntries,
		int totalEntries,
		List<GoalProgress> goals,
		Optional<Milestone> nextMilestone,
		List<QuestProgress> sidequests,
		List<MarketRow> market,
		int trackedItems,
		int staleItems,
		int unavailableItems,
		List<RecentGoal> recent,
		HistoryStats history,
		PriceStatus priceStatus) {

	public double totalRemainingCoins() {
		return listsCost.remainingCoins() + sidequestsCost.remainingCoins();
	}

	public int totalUnpricedEntries() {
		return listsCost.unpricedEntries() + sidequestsCost.unpricedEntries();
	}

	/** Share of items done across all open lists, 0.0 to 1.0. */
	public double overallFraction() {
		return totalEntries == 0 ? 0 : (double) doneEntries / totalEntries;
	}
}
