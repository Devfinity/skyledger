package com.skyledger.dashboard;

import com.skyledger.common.GoalType;

import java.time.LocalDate;

/** One completed goal from the history, in the form the dashboard shows it. */
public record RecentGoal(String name, GoalType type, LocalDate completedOn, long daysTaken, int itemCount,
		double totalCoins, int unpricedItems) {
}
