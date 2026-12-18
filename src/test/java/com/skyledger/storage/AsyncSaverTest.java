package com.skyledger.storage;

import com.skyledger.core.SkyLedgerConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AsyncSaverTest {

	@TempDir
	Path dir;

	@Test
	void saveThenCloseWritesTheFile() throws Exception {
		Path file = dir.resolve("config.json");
		JsonFileStore<SkyLedgerConfig> store = new JsonFileStore<>(file, SkyLedgerConfig.class, SkyLedgerConfig::new);
		AsyncSaver<SkyLedgerConfig> saver = new AsyncSaver<>(store, "test");
		saver.save(new SkyLedgerConfig());
		saver.close();
		assertTrue(Files.exists(file));
		assertTrue(Files.readString(file).contains("schemaVersion"));
		assertFalse(saver.lastError().isPresent());
	}

	@Test
	void failedWriteIsReported() throws Exception {
		Path blocker = dir.resolve("not-a-folder");
		Files.writeString(blocker, "x");
		JsonFileStore<SkyLedgerConfig> store =
				new JsonFileStore<>(blocker.resolve("config.json"), SkyLedgerConfig.class, SkyLedgerConfig::new);
		AsyncSaver<SkyLedgerConfig> saver = new AsyncSaver<>(store, "test");
		saver.save(new SkyLedgerConfig());
		saver.close();
		assertTrue(saver.lastError().isPresent());
	}
}
