package com.skyledger.pricing;

import java.time.Instant;
import java.util.Objects;

/**
 * The answer to "what does one unit of this item cost?".
 *
 * @param method    how the price was obtained; {@code null} when unavailable
 * @param coins     price of one unit; only meaningful when {@link #hasPrice()} is true
 * @param fetchedAt when the price was retrieved; may be {@code null}
 * @param reason    why there is no price; {@code null} when there is one
 */
public record PriceLookup(PriceState state, PriceMethod method, double coins, Instant fetchedAt, UnavailableReason reason) {

	public PriceLookup {
		Objects.requireNonNull(state, "state");
	}

	public static PriceLookup fresh(PriceMethod method, double coins, Instant fetchedAt) {
		return new PriceLookup(PriceState.FRESH, Objects.requireNonNull(method), coins, fetchedAt, null);
	}

	public static PriceLookup stale(PriceMethod method, double coins, Instant fetchedAt) {
		return new PriceLookup(PriceState.STALE, Objects.requireNonNull(method), coins, fetchedAt, null);
	}

	public static PriceLookup unavailable(UnavailableReason reason) {
		return new PriceLookup(PriceState.UNAVAILABLE, null, 0, null, Objects.requireNonNull(reason));
	}

	/** True for FRESH and STALE: there is a number that can be shown and summed. */
	public boolean hasPrice() {
		return state != PriceState.UNAVAILABLE;
	}
}
