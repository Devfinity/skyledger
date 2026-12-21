package com.skyledger.dashboard;

/**
 * One open sidequest. A sidequest has no ticked items (it is completed as a whole), so only its size and cost show.
 *
 * @param id              sidequest id, so the screen can open it
 * @param name            sidequest name
 * @param itemCount       number of items
 * @param remainingCoins  cost of the priced items
 * @param unpricedEntries items without a price (the cost may be higher than shown)
 */
public record QuestProgress(String id, String name, int itemCount, double remainingCoins, int unpricedEntries) {
}
