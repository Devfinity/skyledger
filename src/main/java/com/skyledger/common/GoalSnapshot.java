package com.skyledger.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Everything history needs to remember about a goal at the moment it was completed.
 *
 * <p>The prices are a snapshot taken at completion and are never recalculated from current market
 * prices. Dates are calendar dates in the user's time zone at the moment they were recorded.
 *
 * @param goalId      id of the priority list or sidequest
 * @param totalCoins  sum of the lines that had a price
 * @param unpricedItems how many lines had no price, so an incomplete total is visible as such
 */
public record GoalSnapshot(
		String goalId,
		GoalType type,
		String name,
		LocalDate createdOn,
		LocalDate completedOn,
		List<Item> items,
		double totalCoins,
		int unpricedItems) {

	public GoalSnapshot {
		items = List.copyOf(items);
	}

	/**
	 * One line of the goal.
	 *
	 * @param unitCoins    price of one unit, or {@code null} if no price was available
	 * @param priceMethod  name of the pricing method used, or {@code null} if no price
	 * @param priceState   FRESH, STALE or UNAVAILABLE at the moment of completion
	 * @param priceFetchedAt when the price was retrieved, or {@code null}
	 */
	public record Item(
			String name,
			String itemKey,
			int quantity,
			Double unitCoins,
			String priceMethod,
			String priceState,
			Instant priceFetchedAt) {
	}

	/** Whole calendar days between creation and completion; the same day is 0. */
	public long daysTaken() {
		return ChronoUnit.DAYS.between(createdOn, completedOn);
	}
}
