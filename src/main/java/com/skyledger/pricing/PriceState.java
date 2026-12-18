package com.skyledger.pricing;

/**
 * How trustworthy a price is.
 *
 * <ul>
 *   <li>{@link #FRESH}: retrieved recently.</li>
 *   <li>{@link #STALE}: we have a number, but it is older than its fresh window or the latest refresh
 *       failed. The old value is kept and still shown, together with its age.</li>
 *   <li>{@link #UNAVAILABLE}: we have no number at all. This is never shown or summed as 0.</li>
 * </ul>
 */
public enum PriceState {
	FRESH,
	STALE,
	UNAVAILABLE
}
