package com.skyledger.core;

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

	public SkyLedgerConfig() {
	}

	public int getSchemaVersion() {
		return schemaVersion;
	}

	public boolean isDebugLogging() {
		return debugLogging;
	}
}
