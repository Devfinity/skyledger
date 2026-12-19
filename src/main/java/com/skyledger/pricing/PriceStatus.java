package com.skyledger.pricing;

import java.time.Instant;

/**
 * A snapshot of the refresh machinery for display.
 *
 * @param bazaarUpdated    when the Bazaar was last fetched successfully, or null if never
 * @param auctionsUpdated  when a full auction scan last succeeded, or null if never
 * @param refreshing       true while a background refresh is running
 * @param progress         e.g. "Auctions 12/58" while a scan runs, otherwise null
 * @param bazaarError      message of the latest failed Bazaar refresh, or null
 * @param auctionError     message of the latest failed auction scan, or null
 * @param warning          a problem with the data itself (for example fields that look reversed), or null
 * @param rateLimitedUntil when Hypixel asked us to wait (HTTP 429), or null
 */
public record PriceStatus(
		Instant bazaarUpdated,
		Instant auctionsUpdated,
		boolean refreshing,
		String progress,
		String bazaarError,
		String auctionError,
		String warning,
		Instant rateLimitedUntil) {

	public static final PriceStatus IDLE = new PriceStatus(null, null, false, null, null, null, null, null);
}
