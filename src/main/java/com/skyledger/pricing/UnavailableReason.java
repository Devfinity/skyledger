package com.skyledger.pricing;

/** Why there is no price for an item. */
public enum UnavailableReason {
	/** Nothing has been fetched yet and nothing was saved from an earlier run. */
	NOT_LOADED,
	/** A successful fetch showed that the item is not sold on this market, or the item is unknown. */
	NOT_LISTED,
	/** The last known value is older than the retention limit and was discarded. */
	EXPIRED
}
