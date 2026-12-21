package com.skyledger.dashboard;

import java.util.List;

/**
 * The open list that is furthest along, and what is left to finish it.
 *
 * @param goal       progress of that list
 * @param items      the most expensive items still needed (at most {@link DashboardService#MAX_MILESTONE_ITEMS})
 * @param moreItems  how many further items are needed that are not in {@code items}
 */
public record Milestone(GoalProgress goal, List<MilestoneItem> items, int moreItems) {
}
