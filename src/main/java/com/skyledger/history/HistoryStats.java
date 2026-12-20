package com.skyledger.history;

/**
 * Totals over all recorded goals.
 *
 * @param goals          number of completed goals
 * @param totalCoins     sum of the goal totals (each total counts only the priced lines)
 * @param goalsWithUnpriced how many goals had at least one line without a price
 * @param averageDays    average days taken, 0 if there are no goals
 * @param fastestDays    fewest days any goal took, 0 if there are no goals
 * @param slowestDays    most days any goal took, 0 if there are no goals
 */
public record HistoryStats(int goals, double totalCoins, int goalsWithUnpriced, double averageDays, long fastestDays,
		long slowestDays) {

	public static final HistoryStats EMPTY = new HistoryStats(0, 0, 0, 0, 0, 0);
}
