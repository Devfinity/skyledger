package com.skyledger.recipes;

import java.io.IOException;
import java.io.InputStream;

/** Opens a download as a stream. A small seam so tests can hand in a zip without any network. */
public interface ArchiveFetcher {

	/** Opens the URL (following redirects). The caller closes the stream. */
	InputStream open(String url) throws IOException;
}
