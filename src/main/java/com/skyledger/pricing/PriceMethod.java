package com.skyledger.pricing;

/**
 * How a price was obtained. Phase 2 only has placeholders. Bazaar and lowest-BIN methods are added
 * in Phase 3 (adding values to an enum does not break saved data).
 */
public enum PriceMethod {
	/** A made-up, repeatable number used until real market data exists. Never a real price. */
	PLACEHOLDER
}
