package com.skyledger.pricing;

/** Why there is no price for an item. */
public enum UnavailableReason {
	/** The entry is not linked to a real SkyBlock item yet, so there is nothing to look up. */
	NOT_LINKED,
	/** Nothing has been fetched yet (or the answer for this item is still on its way) and nothing was saved. */
	NOT_LOADED,
	/** A successful fetch showed that the item is not for sale (not on the Bazaar, no BIN listing) or has no offers. */
	NOT_LISTED,
	/** The last known value is older than the retention limit and is no longer trusted. */
	EXPIRED
}
