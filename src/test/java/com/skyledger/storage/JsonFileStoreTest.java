package com.skyledger.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonFileStoreTest {

	/** Plain data class with a no-argument constructor, like the real stored types. */
	static final class Sample {
		int version = 1;
		String name = "default";
	}

	@TempDir
	Path dir;

	private JsonFileStore<Sample> store() {
		return new JsonFileStore<>(dir.resolve("sample.json"), Sample.class, Sample::new);
	}

	private static Sample sample(String name) {
		Sample s = new Sample();
		s.name = name;
		return s;
	}

	private List<String> fileNames() throws IOException {
		try (Stream<Path> files = Files.list(dir)) {
			return files.map(p -> p.getFileName().toString()).sorted().toList();
		}
	}

	@Test
	void missingFileLoadsDefaults() {
		assertEquals("default", store().load().name);
	}

	@Test
	void saveThenLoadRoundTrips() throws IOException {
		JsonFileStore<Sample> store = store();
		store.save(sample("first"));

		assertEquals("first", store().load().name);
	}

	@Test
	void missingFieldsKeepTheirDefaults() throws IOException {
		Files.writeString(dir.resolve("sample.json"), "{}", StandardCharsets.UTF_8);

		Sample loaded = store().load();

		assertEquals(1, loaded.version);
		assertEquals("default", loaded.name);
	}

	@Test
	void secondSaveKeepsPreviousValueAsBackup() throws IOException {
		JsonFileStore<Sample> store = store();
		store.save(sample("first"));
		store.save(sample("second"));

		assertEquals("second", store.load().name);
		assertTrue(Files.readString(store.backupFile()).contains("first"));
	}

	@Test
	void corruptFileFallsBackToBackupAndIsKeptAsideNotDeleted() throws IOException {
		JsonFileStore<Sample> store = store();
		store.save(sample("first"));
		store.save(sample("second"));
		Files.writeString(store.file(), "{ this is not json", StandardCharsets.UTF_8);

		assertEquals("first", store.load().name);
		assertTrue(fileNames().stream().anyMatch(n -> n.startsWith("sample.json.corrupt-")));
	}

	@Test
	void corruptFileWithoutBackupLoadsDefaults() throws IOException {
		Files.writeString(dir.resolve("sample.json"), "garbage", StandardCharsets.UTF_8);

		assertEquals("default", store().load().name);
	}

	@Test
	void emptyFileCountsAsCorrupt() throws IOException {
		Files.writeString(dir.resolve("sample.json"), "", StandardCharsets.UTF_8);

		assertEquals("default", store().load().name);
	}

	@Test
	void savingOverACorruptFileDoesNotDestroyTheGoodBackup() throws IOException {
		JsonFileStore<Sample> store = store();
		store.save(sample("first"));
		store.save(sample("second"));
		Files.writeString(store.file(), "{ broken", StandardCharsets.UTF_8);

		store.save(sample("third"));

		assertEquals("third", store.load().name);
		assertTrue(Files.readString(store.backupFile()).contains("first"));
	}

	@Test
	void saveLeavesNoTemporaryFilesBehind() throws IOException {
		JsonFileStore<Sample> store = store();
		store.save(sample("first"));
		store.save(sample("second"));

		assertFalse(fileNames().stream().anyMatch(n -> n.endsWith(".tmp")));
	}

	@Test
	void saveCreatesMissingDirectories() throws IOException {
		Path nested = dir.resolve("a").resolve("b").resolve("sample.json");
		JsonFileStore<Sample> store = new JsonFileStore<>(nested, Sample.class, Sample::new);

		store.save(sample("nested"));

		assertTrue(Files.exists(nested));
	}
}
