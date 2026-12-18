package com.skyledger.lists;

/**
 * Cost totals for one list or for all lists.
 *
 * <p>Entries without a price are not counted as 0 coins: they are counted in {@code unpricedEntries}
 * so the screen can say that the total is incomplete.
 *
 * @param remainingCoins   cost of the entries that are not done yet
 * @param completedCoins   cost of the entries that are done
 * @param remainingEntries entries not done yet
 * @param completedEntries entries done
 * @param unpricedEntries  entries (done or not) that have no price and are left out of the sums
 * @param staleEntries     entries whose price is older than its fresh window
 * @param usesPlaceholderPrices true if any price is a placeholder rather than a market price
 */
public record CostSummary(
		double remainingCoins,
		double completedCoins,
		int remainingEntries,
		int completedEntries,
		int unpricedEntries,
		int staleEntries,
		boolean usesPlaceholderPrices) {

	public static final CostSummary EMPTY = new CostSummary(0, 0, 0, 0, 0, 0, false);

	public int totalEntries() {
		return remainingEntries + completedEntries;
	}

	public CostSummary plus(CostSummary other) {
		return new CostSummary(
				remainingCoins + other.remainingCoins,
				completedCoins + other.completedCoins,
				remainingEntries + other.remainingEntries,
				completedEntries + other.completedEntries,
				unpricedEntries + other.unpricedEntries,
				staleEntries + other.staleEntries,
				usesPlaceholderPrices || other.usesPlaceholderPrices);
	}
}
