package com.skyledger.pricing;

/** Which Bazaar price counts as an item's cost. The player can switch at any time. */
public enum BazaarMode {
	/** Buy right now from existing sell offers (quick_status.buyPrice). The realistic cost of finishing a list. */
	INSTANT_BUY,
	/**
	 * Place a buy order and wait: the highest existing buy order plus 0.1 coins, which is what it takes to
	 * be first in line. Usually cheaper, but slower and less certain.
	 */
	BUY_ORDER;

	public BazaarMode other() {
		return this == INSTANT_BUY ? BUY_ORDER : INSTANT_BUY;
	}
}
