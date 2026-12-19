package com.skyledger.pricing;

/** What happened when a price refresh was requested. */
public enum RefreshResult {
	/** A background refresh was started. */
	STARTED,
	/** A refresh is already running. */
	BUSY,
	/** The refresh gate refused: the last attempt was too recent (this protects Hypixel's servers). */
	TOO_SOON,
	/** Nothing to do: no linked items, or the prices are recent enough. */
	NOTHING_TO_DO
}
