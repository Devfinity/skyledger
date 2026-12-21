package com.skyledger.dashboard;

/**
 * One item still needed for the next milestone.
 *
 * @param name      item name as on the list
 * @param quantity  how many
 * @param unitCoins price of one, or null when there is no price (never 0)
 * @param lineCoins unit price times quantity, or null when there is no price
 * @param stale     true when the price is older than its fresh window
 */
public record MilestoneItem(String name, int quantity, Double unitCoins, Double lineCoins, boolean stale) {
}
