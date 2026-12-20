package com.skyledger.lists;

/**
 * An entry handed to {@link ListService} to be added to a list in one go (used when a sidequest is promoted).
 *
 * @param itemId the linked SkyBlock item id, or {@code null} for a custom item that only has a typed name
 */
public record NewEntry(String name, String itemId, int quantity) {
}
