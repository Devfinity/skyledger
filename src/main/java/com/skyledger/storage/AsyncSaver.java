package com.skyledger.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Saves a {@link JsonFileStore} on a background thread so that the Minecraft client thread never
 * waits for the disk.
 *
 * <p>{@link #save(Object)} converts the value to JSON on the calling thread (so later changes to the
 * object cannot corrupt a write that is still queued) and queues only the file write. Writes run one
 * at a time in the order they were queued, so the newest data always ends up on disk. A failure is
 * logged and remembered in {@link #lastError()}; it never throws into the caller.
 *
 * <p>Call {@link #close()} when the game exits to wait for queued writes (the app registers a JVM
 * shutdown hook for this).
 */
public final class AsyncSaver<T> implements AutoCloseable {

	private static final Logger LOGGER = LoggerFactory.getLogger("skyledger/storage");
	private static final long CLOSE_TIMEOUT_SECONDS = 5;

	private final JsonFileStore<T> store;
	private final ExecutorService executor;
	private final AtomicReference<String> lastError = new AtomicReference<>();

	public AsyncSaver(JsonFileStore<T> store, String threadName) {
		this.store = store;
		this.executor = Executors.newSingleThreadExecutor(runnable -> {
			Thread thread = new Thread(runnable, threadName);
			thread.setDaemon(true);
			return thread;
		});
	}

	/** Queues a save. After {@link #close()} the write happens immediately on the calling thread. */
	public void save(T value) {
		String json = store.toJson(value);
		try {
			executor.execute(() -> write(json));
		} catch (RejectedExecutionException e) {
			write(json);
		}
	}

	/** The message of the most recent failed save, or empty if the last save worked. */
	public Optional<String> lastError() {
		return Optional.ofNullable(lastError.get());
	}

	/** Stops accepting queued work and waits (up to 5 seconds) for pending writes to finish. */
	@Override
	public void close() {
		executor.shutdown();
		try {
			if (!executor.awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
				LOGGER.warn("Timed out waiting for pending writes of {}", store.file());
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void write(String json) {
		try {
			store.saveJson(json);
			lastError.set(null);
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Could not save {}", store.file(), e);
			lastError.set("Could not save " + store.file().getFileName() + ": " + e.getMessage());
		}
	}
}
