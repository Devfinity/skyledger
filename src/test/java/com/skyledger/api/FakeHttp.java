package com.skyledger.api;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Canned answers by URL part; a missing or failing answer throws like a real network error. */
public final class FakeHttp implements HttpSource {

	public final Map<String, String> answers = new HashMap<>();
	public final List<String> requested = new ArrayList<>();
	/** Answers that fail with a specific error (for example HTTP 429 with a Retry-After hint), by URL ending. */
	public final Map<String, IOException> errors = new HashMap<>();

	@Override
	public String get(String url) throws IOException {
		requested.add(url);
		for (Map.Entry<String, IOException> e : errors.entrySet()) {
			if (url.endsWith(e.getKey())) {
				throw e.getValue();
			}
		}
		for (Map.Entry<String, String> e : answers.entrySet()) {
			if (url.endsWith(e.getKey())) {
				if (e.getValue() == null) {
					throw new ApiException("HTTP 503 from " + url, 503);
				}
				return e.getValue();
			}
		}
		throw new IOException("no canned answer for " + url);
	}

	public long countContaining(String part) {
		return requested.stream().filter(u -> u.contains(part)).count();
	}
}
