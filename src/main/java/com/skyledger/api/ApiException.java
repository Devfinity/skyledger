package com.skyledger.api;

import java.io.IOException;

/**
 * A Hypixel request failed or the answer was not what we expected.
 * {@code status} is the HTTP status, or 0 when the problem was not an HTTP error.
 */
public final class ApiException extends IOException {

	private static final long serialVersionUID = 1L;

	private final int status;
	private final long retryAfterSeconds;

	public ApiException(String message, int status, long retryAfterSeconds) {
		super(message);
		this.status = status;
		this.retryAfterSeconds = retryAfterSeconds;
	}

	public ApiException(String message, int status) {
		this(message, status, 0);
	}

	public ApiException(String message) {
		this(message, 0);
	}

	public int status() {
		return status;
	}

	/** The server's Retry-After hint in seconds, or 0 if it gave none. */
	public long retryAfterSeconds() {
		return retryAfterSeconds;
	}
}
