package com.skyledger.api;

import java.io.IOException;

/** Fetches the text of a URL. An interface so that tests can supply canned answers. */
public interface HttpSource {

	/**
	 * Blocks until the answer arrives. Must only be called from a background thread.
	 *
	 * @throws ApiException for a non-200 answer
	 * @throws IOException  for a network problem
	 */
	String get(String url) throws IOException;
}
