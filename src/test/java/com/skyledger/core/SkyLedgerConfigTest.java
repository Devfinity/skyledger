package com.skyledger.core;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyLedgerConfigTest {

	@Test
	void skyblockIconDataIsOnByDefault() {
		assertTrue(new SkyLedgerConfig().isSkyblockIconData());
	}

	@Test
	void anOlderConfigFileWithoutTheSettingKeepsTheDefault() {
		SkyLedgerConfig loaded = new Gson().fromJson("{\"schemaVersion\":1,\"debugLogging\":true}", SkyLedgerConfig.class);
		assertTrue(loaded.isSkyblockIconData());
		assertTrue(loaded.isDebugLogging());
	}

	@Test
	void theSettingCanBeTurnedOff() {
		SkyLedgerConfig loaded = new Gson().fromJson("{\"skyblockIconData\":false}", SkyLedgerConfig.class);
		assertFalse(loaded.isSkyblockIconData());
	}
}
