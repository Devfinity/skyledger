package com.skyledger.dashboard;

/**
 * How far one open priority list is.
 *
 * @param id               list id, so the screen can open the list
 * @param name             list name
 * @param doneEntries      entries ticked off
 * @param totalEntries     all entries
 * @param remainingCoins   cost of the entries not done yet (entries without a price are left out, not counted as 0)
 * @param unpricedEntries  entries without a price, so the cost may be higher than shown
 */
public record GoalProgress(String id, String name, int doneEntries, int totalEntries, double remainingCoins, int unpricedEntries) {

	/** Share of entries done, 0.0 to 1.0. A list without entries counts as 0. */
	public double fractionDone() {
		return totalEntries == 0 ? 0 : (double) doneEntries / totalEntries;
	}

	public int percentDone() {
		return (int) Math.floor(fractionDone() * 100);
	}
}
