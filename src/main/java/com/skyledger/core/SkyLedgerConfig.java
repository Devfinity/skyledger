package com.skyledger.core;

import com.skyledger.pricing.BazaarMode;

/**
 * User settings stored in {@code config/skyledger/config.json}.
 *
 * <p>Gson needs the public no-argument constructor so that settings missing from an older file
 * keep the defaults declared below. Increase {@link #CURRENT_SCHEMA_VERSION} and add a migration
 * whenever a field is renamed or changes meaning.
 */
public final class SkyLedgerConfig {

	public static final int CURRENT_SCHEMA_VERSION = 1;

	private int schemaVersion = CURRENT_SCHEMA_VERSION;
	private boolean debugLogging = false;
	private BazaarMode bazaarMode = BazaarMode.INSTANT_BUY;
	/** Attach the SkyBlock id to icon stacks so texture packs (Catharsis with FurfSky Reborn) can restyle them. */
	private boolean skyblockIconData = true;

	public SkyLedgerConfig() {
	}

	public int getSchemaVersion() {
		return schemaVersion;
	}

	public boolean isDebugLogging() {
		return debugLogging;
	}

	public boolean isSkyblockIconData() {
		return skyblockIconData;
	}

	/** The chosen Bazaar price. A missing or unknown value in the file falls back to instant buy. */
	public BazaarMode getBazaarMode() {
		return bazaarMode == null ? BazaarMode.INSTANT_BUY : bazaarMode;
	}

	public void setBazaarMode(BazaarMode mode) {
		this.bazaarMode = mode;
	}
}
