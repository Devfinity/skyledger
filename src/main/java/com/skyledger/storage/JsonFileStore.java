package com.skyledger.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Persists one object as a JSON file with protection against corruption.
 *
 * <p>Saving writes a temporary file first and then moves it over the real file, so a crash
 * never leaves a half-written file. Before replacing, the previous file is copied to
 * {@code <name>.bak} if (and only if) it is itself valid, so a corrupt file can never
 * overwrite a good backup.
 *
 * <p>Loading tries the main file, then the backup, then falls back to defaults. A corrupt main
 * file is renamed to {@code <name>.corrupt-<millis>} instead of being deleted.
 *
 * <p>Limitation (Phase 1): data is mapped onto the Java class with Gson, so JSON fields the
 * class does not know about are dropped on the next save. Schema migration and
 * unknown-field preservation are added in the first phase that needs them.
 *
 * <p>This class has no Minecraft dependencies and is safe to call from any thread
 * (methods are synchronized per store). It does blocking disk I/O, so callers on the client
 * thread should use it only for tiny files at startup.
 *
 * @param <T> the stored type; it needs a no-argument constructor so missing JSON fields keep
 *            their default values
 */
public final class JsonFileStore<T> {

	private static final Logger LOGGER = LoggerFactory.getLogger("skyledger/storage");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final Path file;
	private final Path backupFile;
	private final Class<T> type;
	private final Supplier<T> defaults;

	public JsonFileStore(Path file, Class<T> type, Supplier<T> defaults) {
		this.file = Objects.requireNonNull(file, "file");
		this.type = Objects.requireNonNull(type, "type");
		this.defaults = Objects.requireNonNull(defaults, "defaults");
		this.backupFile = file.resolveSibling(file.getFileName() + ".bak");
	}

	public Path file() {
		return file;
	}

	public Path backupFile() {
		return backupFile;
	}

	/** Returns the stored value, the backup if the main file is unusable, or new defaults. Never returns null. */
	public synchronized T load() {
		T value = tryRead(file);
		if (value != null) {
			return value;
		}

		if (Files.exists(file)) {
			quarantineCorruptFile();
		}

		T fromBackup = tryRead(backupFile);
		if (fromBackup != null) {
			LOGGER.warn("Using backup {} because {} was missing or unreadable", backupFile, file);
			return fromBackup;
		}

		return defaults.get();
	}

	/**
	 * Writes the value to disk.
	 *
	 * @throws IOException if the file could not be written; the previous file is left untouched
	 */
	public void save(T value) throws IOException {
		saveJson(toJson(value));
	}

	/** Converts a value to the JSON text that {@link #saveJson(String)} writes. Does no disk I/O. */
	public String toJson(T value) {
		return GSON.toJson(Objects.requireNonNull(value, "value"));
	}

	/**
	 * Writes already-serialised JSON to disk using the same crash-safe steps as {@link #save(Object)}.
	 * This lets a caller serialise on one thread and write on another.
	 *
	 * @throws IOException if the file could not be written; the previous file is left untouched
	 */
	public synchronized void saveJson(String json) throws IOException {
		Objects.requireNonNull(json, "json");

		Path directory = file.toAbsolutePath().getParent();
		Files.createDirectories(directory);

		Path temp = Files.createTempFile(directory, file.getFileName().toString(), ".tmp");
		try {
			Files.writeString(temp, json, StandardCharsets.UTF_8);

			if (tryRead(file) != null) {
				Files.copy(file, backupFile, StandardCopyOption.REPLACE_EXISTING);
			}

			moveIntoPlace(temp, file);
		} finally {
			Files.deleteIfExists(temp);
		}
	}

	private T tryRead(Path path) {
		if (!Files.isRegularFile(path)) {
			return null;
		}

		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			return GSON.fromJson(reader, type);
		} catch (IOException | JsonParseException e) {
			LOGGER.warn("Could not read {}: {}", path, e.toString());
			return null;
		}
	}

	private void quarantineCorruptFile() {
		Path target = file.resolveSibling(file.getFileName() + ".corrupt-" + System.currentTimeMillis());
		try {
			Files.move(file, target);
			LOGGER.warn("Moved unreadable file {} to {}", file, target);
		} catch (IOException e) {
			LOGGER.error("Could not move unreadable file {} aside", file, e);
		}
	}

	private static void moveIntoPlace(Path source, Path target) throws IOException {
		try {
			Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
